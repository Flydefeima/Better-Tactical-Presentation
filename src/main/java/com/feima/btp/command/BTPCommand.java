package com.feima.btp.command;

import com.feima.btp.BTPMod;
import com.feima.btp.network.GunTiltDisabledStorage;
import com.feima.btp.network.NetworkHandler;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tacz.guns.api.item.IGun;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * {@code /btp} 开发者指令。
 */
@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BTPCommand {
    private static final ResourceLocation UNKNOWN_GUN_ID = new ResourceLocation("btp", "unknown");

    private BTPCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("btp")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("list")
                        .executes(BTPCommand::executeList))
                .then(Commands.literal("uuid")
                        .executes(BTPCommand::executeUuid))
                .then(Commands.literal("disable")
                        .executes(ctx -> executeDisableHand(ctx, getSelf(ctx)))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> executeDisableHand(ctx, EntityArgument.getPlayers(ctx, "targets")))
                                .then(Commands.argument("gunIdOrShortId", StringArgumentType.string())
                                        .executes(ctx -> executeDisableIdOrShortId(ctx, EntityArgument.getPlayers(ctx, "targets"))))))
                .then(Commands.literal("enable")
                        .executes(ctx -> executeEnableHand(ctx, getSelf(ctx)))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> executeEnableHand(ctx, EntityArgument.getPlayers(ctx, "targets")))
                                .then(Commands.argument("gunIdOrShortId", StringArgumentType.string())
                                        .executes(ctx -> executeEnableIdOrShortId(ctx, EntityArgument.getPlayers(ctx, "targets"))))))
                .then(Commands.literal("clear")
                        // 省略目标，默认自己
                        .executes(ctx -> executeClear(ctx, getSelf(ctx)))
                        // 使用 greedyString 吃下 * 或原版选择器，并通过 suggests 提供纯实体补全
                        .then(Commands.argument("targets", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> EntityArgument.players().listSuggestions(ctx, builder))
                                .executes(BTPCommand::executeClearTargets)))
        );
    }

    private static Collection<ServerPlayer> getSelf(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        return player != null ? Collections.singletonList(player) : Collections.emptyList();
    }

    // ============================================================
    // uuid
    // ============================================================

    private static int executeUuid(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("[BTP] Only players can execute this command."));
            return 0;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof IGun)) {
            ctx.getSource().sendFailure(Component.literal("[BTP] You must hold a TaCZ gun in your main hand."));
            return 0;
        }
        
        String shortId = GunTiltDisabledStorage.getOrCreateGunId(stack);
        ResourceLocation gunId = GunTiltDisabledStorage.getGunId(stack);
        
        if (shortId == null) {
            ctx.getSource().sendFailure(Component.literal("[BTP] Unable to get the UUID of this gun."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(
                "[BTP] The UUID of this gun is: " + shortId + " (GunID: " + gunId + ")"), false);
        return 1;
    }

    // ============================================================
    // list
    // ============================================================

    private static int executeList(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        int playerCount = 0;
        for (ServerPlayer player : src.getServer().getPlayerList().getPlayers()) {
            Map<String, ResourceLocation> ids = GunTiltDisabledStorage.getDisabledIds(player.getUUID());
            Set<ResourceLocation> kinds = GunTiltDisabledStorage.getDisabledKinds(player.getUUID());
            
            if (ids.isEmpty() && kinds.isEmpty()) continue;

            playerCount++;
            String name = player.getName().getString();
            src.sendSuccess(() -> Component.literal("[BTP] " + name), false);
            if (!kinds.isEmpty()) {
                src.sendSuccess(() -> Component.literal("  kinds: " + kinds), false);
            }
            for (Map.Entry<String, ResourceLocation> e : ids.entrySet()) {
                Component idLine = Component.literal("  id " + e.getKey())
                        .withStyle(style -> style.withHoverEvent(new HoverEvent(
                                HoverEvent.Action.SHOW_TEXT,
                                Component.literal("kind: " + e.getValue())
                        )));
                src.sendSuccess(() -> idLine, false);
            }
        }
        return playerCount;
    }

    // ============================================================
    // disable
    // ============================================================

    private static ResourceLocation parseGunId(String raw) {
        if (raw == null || raw.isBlank()) return null;
        if (raw.indexOf(':') < 0) {
            ResourceLocation id = ResourceLocation.tryParse(raw);
            return id == null ? null : new ResourceLocation("tacz", raw);
        }
        return ResourceLocation.tryParse(raw);
    }

    private static String tryParseShortId(String raw) {
        if (raw == null || raw.length() != 8) return null;
        for (int i = 0; i < 8; i++) {
            char c = raw.charAt(i);
            if ((c < '0' || c > '9') && (c < 'a' || c > 'f') && (c < 'A' || c > 'F')) {
                return null;
            }
        }
        return raw.toLowerCase();
    }

    private static int executeDisableHand(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        int affected = 0;
        for (ServerPlayer target : targets) {
            ItemStack stack = target.getMainHandItem();
            if (stack.isEmpty() || !(stack.getItem() instanceof IGun)) continue;
            String shortId = GunTiltDisabledStorage.getOrCreateGunId(stack);
            ResourceLocation gunId = GunTiltDisabledStorage.getGunId(stack);
            if (shortId == null || gunId == null) continue;

            GunTiltDisabledStorage.disableId(target.getUUID(), shortId, gunId);
            NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
            affected++;
            ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Disabled tilt for UUID of " + target.getName().getString()), false);
        }
        return affected;
    }

    private static int executeDisableIdOrShortId(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets)
            throws CommandSyntaxException {
        String raw = StringArgumentType.getString(ctx, "gunIdOrShortId");
        String shortId = tryParseShortId(raw);

        if (shortId != null) {
            return executeDisableShortId(ctx, targets, shortId);
        }

        ResourceLocation gunId = parseGunId(raw);
        if (gunId == null) return 0;

        int affected = 0;
        for (ServerPlayer target : targets) {
            GunTiltDisabledStorage.disableKind(target.getUUID(), gunId);
            NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
            affected++;
            ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Disabled tilt for Kind: " + gunId), false);
        }
        return affected;
    }

    private static int executeDisableShortId(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, String shortId) {
        int affected = 0;
        for (ServerPlayer target : targets) {
            ResourceLocation gunId = UNKNOWN_GUN_ID;
            ItemStack stack = target.getMainHandItem();
            if (!stack.isEmpty() && stack.getItem() instanceof IGun) {
                String heldId = GunTiltDisabledStorage.getGunIdIfPresent(stack);
                if (shortId.equals(heldId)) {
                    ResourceLocation heldGunId = GunTiltDisabledStorage.getGunId(stack);
                    if (heldGunId != null) {
                        gunId = heldGunId;
                    }
                }
            }

            GunTiltDisabledStorage.disableId(target.getUUID(), shortId, gunId);
            NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
            affected++;
            ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Disabled tilt for UUID: " + shortId), false);
        }
        return affected;
    }

    // ============================================================
    // enable
    // ============================================================

    private static int executeEnableHand(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        int affected = 0;
        for (ServerPlayer target : targets) {
            ItemStack stack = target.getMainHandItem();
            if (stack.isEmpty() || !(stack.getItem() instanceof IGun)) continue;
            String shortId = GunTiltDisabledStorage.getOrCreateGunId(stack);
            if (shortId == null) continue;

            GunTiltDisabledStorage.removeId(target.getUUID(), shortId);
            NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
            affected++;
            ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Enabled tilt for UUID of " + target.getName().getString()), false);
        }
        return affected;
    }

    private static int executeEnableIdOrShortId(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets)
            throws CommandSyntaxException {
        String raw = StringArgumentType.getString(ctx, "gunIdOrShortId");
        String shortId = tryParseShortId(raw);

        if (shortId != null) {
            int affected = 0;
            for (ServerPlayer target : targets) {
                GunTiltDisabledStorage.removeId(target.getUUID(), shortId);
                NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
                affected++;
                ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Enabled tilt for UUID: " + shortId), false);
            }
            return affected;
        }

        ResourceLocation gunId = parseGunId(raw);
        if (gunId == null) return 0;

        int affected = 0;
        for (ServerPlayer target : targets) {
            GunTiltDisabledStorage.removeKind(target.getUUID(), gunId);
            NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
            affected++;
            ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Enabled tilt for Kind: " + gunId), false);
        }
        return affected;
    }

    // ============================================================
    // clear
    // ============================================================

    private static int executeClearTargets(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String targetStr = StringArgumentType.getString(ctx, "targets");
        if ("*".equals(targetStr)) {
            return executeClearAll(ctx);
        }
        
        try {
            EntitySelector selector = EntityArgument.players().parse(new StringReader(targetStr));
            Collection<ServerPlayer> targets = selector.findPlayers(ctx.getSource());
            return executeClear(ctx, targets);
        } catch (CommandSyntaxException e) {
            ctx.getSource().sendFailure(Component.literal(e.getMessage()));
            return 0;
        }
    }

    private static int executeClear(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        int affected = 0;
        for (ServerPlayer target : targets) {
            GunTiltDisabledStorage.clearPlayer(target.getUUID());
            NetworkHandler.broadcastGunTiltDisabledSnapshot(target);
            affected++;
            ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Cleared all tilt disable entries for " + target.getName().getString()), false);
        }
        return affected;
    }

    private static int executeClearAll(CommandContext<CommandSourceStack> ctx) {
        GunTiltDisabledStorage.clearAll();
        for (ServerPlayer player : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            NetworkHandler.broadcastGunTiltDisabledSnapshot(player);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("[BTP] Cleared all tilt disable entries for all players (including offline)."), true);
        return 1;
    }
}