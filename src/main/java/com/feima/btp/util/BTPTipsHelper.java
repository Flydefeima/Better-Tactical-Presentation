package com.feima.btp.util;

import com.feima.btp.client.hud.ZoomHintOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 统一管理 BTP 模组的聊天栏反馈信息。
 * - Default/LongPress 模式的状态提示：原版 ActionBar
 * - ZoomStage 模式及倍率切换：自定义 HUD
 * - 错误/警告信息：带前缀显示在聊天栏
 */
public final class BTPTipsHelper {

    public static final String MSG_MODE_AIM = "message.btp.mode.aim";
    public static final String MSG_MODE_TILT = "message.btp.mode.tilt";
    public static final String MSG_TILT_ON = "message.btp.tilt_on";
    public static final String MSG_AIM_ON = "message.btp.aim_on";
    public static final String MSG_ZOOM_HINT = "message.btp.zoom_hint";

    public static final String MSG_ANIM_LOAD_FAILED = "message.btp.independent_anim_load_failed";
    public static final String MSG_TACZLABS_REFLECTION_FAILED = "message.btp.taczlabs_reflection_failed";
    public static final String MSG_MISSING_TILT_ANIMATION = "message.btp.missing_tilt_animation";
    public static final String MSG_TACZ_VERSION_MISMATCH = "message.btp.tacz_version_mismatch";

    private static final String ERROR_PREFIX = "§6[BTP] §r";

    private static final List<String> pendingErrors = new ArrayList<>();
    private static final Set<String> reportedErrors = new HashSet<>();
    private static final Object LOCK = new Object();

    private BTPTipsHelper() {}

    // ============================================================
    // Default / LongPress 模式的消息（原版 ActionBar）
    // ============================================================

    public static void sendModeSwitchMessage(Player player, boolean isTiltMode) {
        if (player == null) return;
        String key = isTiltMode ? MSG_MODE_TILT : MSG_MODE_AIM;
        player.displayClientMessage(Component.translatable(key), true);
    }

    public static void sendTiltOnMessage(Player player) {
        if (player == null) return;
        player.displayClientMessage(Component.translatable(MSG_TILT_ON), true);
    }

    public static void sendAimOnMessage(Player player) {
        if (player == null) return;
        player.displayClientMessage(Component.translatable(MSG_AIM_ON), true);
    }

    // ============================================================
    // ZoomStage 模式 & 倍率切换的消息（自定义 HUD）
    // ============================================================

    /**
     * 专门用于 ZOOM_STAGE 模式进入据枪档时的提示。
     * 因为它属于倍率循环的一环，所以显示在自定义 HUD 中。
     */
    public static void sendZoomStageEnterMessage(Player player) {
        if (player == null) return;
        ZoomHintOverlay.show(Component.translatable(MSG_TILT_ON).getString());
    }

    public static void sendZoomHintMessage(Player player, float zoomValue) {
        if (player == null) return;
        String text = formatZoomValue(zoomValue);
        ZoomHintOverlay.show(Component.translatable(MSG_ZOOM_HINT, text).getString());
    }

    private static String formatZoomValue(float zoom) {
        if (Math.abs(zoom - Math.round(zoom)) < 0.01f) {
            return String.valueOf(Math.round(zoom));
        }
        return String.format(Locale.US, "%.1f", zoom);
    }

    // ============================================================
    // 错误消息（带前缀，聊天栏，保持不变）
    // ============================================================

    private static void reportErrorOnce(String messageKey) {
        if (messageKey == null || messageKey.isEmpty()) return;

        synchronized (LOCK) {
            if (!reportedErrors.add(messageKey)) return;
            pendingErrors.add(messageKey);
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        mc.execute(() -> {
            Player player = mc.player;
            if (player == null) return;
            synchronized (LOCK) {
                if (!pendingErrors.remove(messageKey)) return;
            }
            player.displayClientMessage(
                    Component.literal(ERROR_PREFIX).append(Component.translatable(messageKey)),
                    false
            );
        });
    }

    public static void sendAnimLoadFailedMessage() {
        reportErrorOnce(MSG_ANIM_LOAD_FAILED);
    }

    public static void sendTaczLabsReflectionFailedMessage() {
        reportErrorOnce(MSG_TACZLABS_REFLECTION_FAILED);
    }

    public static void sendMissingTiltAnimationMessage() {
        reportErrorOnce(MSG_MISSING_TILT_ANIMATION);
    }

    public static void sendTaczVersionMismatchMessage() {
        reportErrorOnce(MSG_TACZ_VERSION_MISMATCH);
    }

    public static void sendPendingErrors(Player player) {
        if (player == null) return;
        synchronized (LOCK) {
            if (pendingErrors.isEmpty()) return;
            for (String key : pendingErrors) {
                player.displayClientMessage(
                        Component.literal(ERROR_PREFIX).append(Component.translatable(key)),
                        false
                );
            }
            pendingErrors.clear();
        }
    }

    public static void clearPendingErrors() {
        synchronized (LOCK) {
            pendingErrors.clear();
            reportedErrors.clear();
        }
    }

    public static boolean hasPendingErrors() {
        synchronized (LOCK) {
            return !pendingErrors.isEmpty();
        }
    }
}