package com.feima.btp.client;

import com.feima.btp.BTPLog;
import com.feima.btp.BTPMod;
import com.feima.btp.network.TiltStateStorage;
import com.feima.btp.util.BTPTipsHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import org.lwjgl.glfw.GLFW;

/**
 * BTP 客户端生命周期事件入口。
 *
 * <p><b>临时移除的可选兼容</b>：PlayerAnimator 与 Cloth Config 相关代码已剥离，
 * 玩家离开世界时不再调用 {@code BTPAnimator} 清理动画层缓存，启动检查也不再
 * 校验动画资源完整性。
 */
@EventBusSubscriber(modid = BTPMod.MOD_ID, value = Dist.CLIENT)
public final class BTPEventHandler {

    public static final KeyMapping TOGGLE_TILT_KEY = new KeyMapping(
            "key.btp.toggle_tilt",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.btp"
    );

    public static final KeyMapping HOLD_TILT_KEY = new KeyMapping(
            "key.btp.hold_tilt",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.btp"
    );

    @EventBusSubscriber(modid = BTPMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_TILT_KEY);
            event.register(HOLD_TILT_KEY);
        }
    }

    private static boolean hasChecked = false;
    private static int loginDelayTicks = 0;

    private BTPEventHandler() {}

    @SubscribeEvent
    public static void onPlayerLoggedIn(ClientPlayerNetworkEvent.LoggingIn event) {
        hasChecked = false;
        loginDelayTicks = 20;
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Player player)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == player) return;

        TiltStateStorage.clearPlayer(player.getUUID());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (hasChecked) return;
        if (loginDelayTicks > 0) {
            loginDelayTicks--;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (BTPTipsHelper.hasPendingErrors()) {
            BTPTipsHelper.sendPendingErrors(player);
        }

        checkTaczSignatureCompat();
        hasChecked = true;
    }

    @SubscribeEvent
    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BTPTipsHelper.clearPendingErrors();
        TiltStateManager.clear();
        hasChecked = false;
        loginDelayTicks = 0;
    }

    private static void checkTaczSignatureCompat() {
        try {
            Class<?> zoomKey = Class.forName("com.tacz.guns.client.input.ZoomKey");
            try {
                zoomKey.getDeclaredMethod("onZoomPress");
                BTPLog.LOGGER.info("[BTP] TaCZ ZoomKey.onZoomPress found — zoom mixin active.");
            } catch (NoSuchMethodException e) {
                BTPLog.LOGGER.warn("[BTP] TaCZ ZoomKey.onZoomPress NOT found. " +
                        "BTP was built for TaCZ 1.2.0; current version may differ. " +
                        "V-key features will be disabled.");
                BTPTipsHelper.sendTaczVersionMismatchMessage();
            }
        } catch (ClassNotFoundException e) {
            BTPLog.LOGGER.error("[BTP] TaCZ ZoomKey class entirely missing — cannot verify compatibility.");
            BTPTipsHelper.sendTaczVersionMismatchMessage();
        }
    }
}