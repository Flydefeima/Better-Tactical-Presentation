package com.feima.btp.client;

import com.feima.btp.BTPLog;
import com.feima.btp.BTPMod;
import com.feima.btp.client.animation.AnimationRegistry;
import com.feima.btp.client.animation.BTPAnimator;
import com.feima.btp.client.animation.TiltAnimNames;
import com.feima.btp.client.compat.TaCZLabsCompat;
import com.feima.btp.network.TiltStateStorage;
import com.feima.btp.util.BTPTipsHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * BTP 客户端生命周期事件入口。
 *
 * <p><b>远程玩家缓存清理</b>：客户端进程独立于服务端，{@code PlayerLoggedOutEvent}
 * 只在逻辑服务端触发。远程玩家离线时客户端需要自己的清理路径——
 * {@link #onEntityLeaveLevel(EntityLeaveLevelEvent)} 覆盖：
 * <ul>
 *   <li>远程玩家真正离线（服务端移除 entity，客户端收到 remove packet）</li>
 *   <li>远程玩家离开客户端视野（chunk unload，entity 被移除）</li>
 * </ul>
 * 清理 {@link TiltStateStorage} 与 {@link BTPAnimator#clearRemoteKind}，
 * 避免长时间在线客户端的两个 Map 累积。玩家重新进入视野时：
 * <ul>
 *   <li>{@code TiltStateStorage} 依赖服务端 {@code PlayerEvent.StartTracking} 补发</li>
 *   <li>{@code REMOTE_KINDS} 由 {@code BTPAnimator.tickRemote} 自然重建</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BTPEventHandler {

    public static final KeyMapping TOGGLE_TILT_KEY = new KeyMapping(
            "key.btp.toggle_tilt",
            GLFW.GLFW_KEY_B,
            "key.categories.btp"
    );

    public static final KeyMapping TOGGLE_GUN_TILT_DISABLE_KEY = new KeyMapping(
            "key.btp.toggle_gun_tilt_disable",
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.btp"
    );

    public static final KeyMapping HOLD_TILT_KEY = new KeyMapping(
            "key.btp.hold_tilt",
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.btp"
    );

    @Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_TILT_KEY);
            event.register(HOLD_TILT_KEY);
            event.register(TOGGLE_GUN_TILT_DISABLE_KEY);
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

    /**
     * 远程玩家离开客户端 Level 时清理其缓存条目。
     *
     * <p>触发场景：
     * <ul>
     *   <li>远程玩家真正离线（服务端 PlayerLoggedOutEvent 后，客户端收到
     *       remove packets）</li>
     *   <li>远程玩家离开客户端视野（chunk unload）</li>
     * </ul>
     * 两种情况清理都是安全的：如果玩家重新进入视野，{@code TiltStateStorage}
     * 会依赖服务端 {@code StartTracking} 补发（见 {@code ServerEventHandler}），
     * {@code REMOTE_KINDS} 由 {@code BTPAnimator.tickRemote} 自然重建。
     *
     * <p>本地玩家跳过——本地玩家的状态由 {@link #onPlayerLogout} 统一清理。
     */
    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Player player)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == player) return;

        TiltStateStorage.clearPlayer(player.getUUID());
        if (BTPMod.isPlayerAnimatorLoaded) {
            BTPAnimator.clearRemoteKind(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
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

        performStartupChecks(player);
        hasChecked = true;
    }

    @SubscribeEvent
    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BTPTipsHelper.clearPendingErrors();
        TiltStateManager.clear();
        if (BTPMod.isPlayerAnimatorLoaded) {
            BTPAnimator.resetState();
        }
        hasChecked = false;
        loginDelayTicks = 0;
    }

    private static void performStartupChecks(Player player) {
        if (player == null) return;

        if (BTPMod.isPlayerAnimatorLoaded) {
            try {
                boolean rifleMissing = AnimationRegistry.player(
                        TiltAnimNames.RIFLE_FILE, TiltAnimNames.RIFLE_LOOP) == null;
                boolean pistolMissing = AnimationRegistry.player(
                        TiltAnimNames.PISTOL_FILE, TiltAnimNames.PISTOL_LOOP) == null;
                if (rifleMissing || pistolMissing) {
                    BTPTipsHelper.sendMissingTiltAnimationMessage();
                }
            } catch (Exception e) {
                BTPLog.LOGGER.warn("Failed to check tilt animations during startup", e);
            }
        }

        if (BTPMod.isTaczLabsLoaded) {
            try {
                TaCZLabsCompat.reset();
            } catch (Exception e) {
                BTPLog.LOGGER.warn("Failed to check TaczLabs compatibility during startup", e);
            }
        }

        checkTaczSignatureCompat();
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