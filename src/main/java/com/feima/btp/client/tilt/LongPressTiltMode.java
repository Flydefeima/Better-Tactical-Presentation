package com.feima.btp.client.tilt;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.util.BTPTipsHelper;
import com.feima.btp.util.InputHelper;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;

public final class LongPressTiltMode implements TiltMode {

    public static final LongPressTiltMode INSTANCE = new LongPressTiltMode();

    private boolean rightPressed = false;
    private boolean rightLongPressTiltTriggered = false;
    private boolean wasAimBeforePress = false;
    private boolean ignoreRightUntilRelease = false;
    private boolean wasScreenOpen = false;

    private volatile long tiltTimerGeneration = 0;
    private volatile ScheduledFuture<?> tiltTimerTask = null;

    private LongPressTiltMode() {}

    @Override
    public String id() {
        return "long_press";
    }

    @Override
    public void onKeyInput(Minecraft mc, LocalPlayer player, int keyCode, int action) {
    }

    @Override
    public boolean onMouseInput(Minecraft mc, LocalPlayer player, int button, int action) {
        if (TiltController.isHoldActive()) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;

        if (ignoreRightUntilRelease) {
            if (action == GLFW.GLFW_RELEASE) {
                ignoreRightUntilRelease = false;
                rightPressed = false;
                rightLongPressTiltTriggered = false;
                wasAimBeforePress = false;
                cancelTiltTimer();
                TiltController.releaseUseInput();
                return true;
            }
            if (action == GLFW.GLFW_PRESS) {
                ignoreRightUntilRelease = false;
            }
        }

        if (!TiltController.isHoldingGun(player)) {
            if (rightPressed) {
                forceStopAllActions(player);
            }
            rightPressed = false;
            cancelTiltTimer();
            rightLongPressTiltTriggered = false;
            return false;
        }

        if (action == GLFW.GLFW_PRESS) {
            wasAimBeforePress = IClientPlayerGunOperator.fromLocalPlayer(player).isAim();
            rightPressed = true;
            rightLongPressTiltTriggered = false;
            TiltController.exitTilt();

            cancelTiltTimer();
            scheduleTiltTimer();

            return true;
        }

        if (action == GLFW.GLFW_RELEASE) {
            rightPressed = false;
            cancelTiltTimer();

            if (rightLongPressTiltTriggered) {
                TiltController.exitTilt();
                rightLongPressTiltTriggered = false;
            } else {
                handleShortPressRelease(player);
            }

            TiltController.releaseUseInput();
            return true;
        }

        return false;
    }

    @Override
    public void onClientTick(Minecraft mc, LocalPlayer player) {
        if (TiltController.isHoldActive()) {
            cancelTiltTimer();
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
            return;
        }

        if (mc.screen != null) {
            wasScreenOpen = true;
            if (rightPressed || TiltController.isTilting()) {
                cancelTiltTimer();
                rightPressed = false;
                rightLongPressTiltTriggered = false;
                TiltController.exitTilt();
                TiltController.releaseUseInput();
            }
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
            return;
        }

        // 仅在 GUI 刚关闭的第一帧检测恢复
        if (wasScreenOpen) {
            wasScreenOpen = false;
            if (!rightPressed && !ignoreRightUntilRelease && InputHelper.isPhysicalRightPressed()) {
                if (TiltController.isHoldingGun(player)) {
                    rightPressed = true;
                    rightLongPressTiltTriggered = false;
                    wasAimBeforePress = IClientPlayerGunOperator.fromLocalPlayer(player).isAim();
                    TiltController.exitTilt();
                    cancelTiltTimer();
                    scheduleTiltTimer();
                }
            }
        }

        if (rightPressed && !InputHelper.isPhysicalRightPressed()) {
            rightPressed = false;
            cancelTiltTimer();
            if (rightLongPressTiltTriggered) {
                TiltController.exitTilt();
                rightLongPressTiltTriggered = false;
            } else {
                handleShortPressRelease(player);
            }
        }

        if (!TiltController.isHoldingGun(player) && rightPressed) {
            forceStopAllActions(player);
        }

        while (TOGGLE_TILT_KEY.consumeClick()) {}
        while (HOLD_TILT_KEY.consumeClick()) {}
    }

    @Override
    public void onGunChanged(Minecraft mc, LocalPlayer player, boolean rightButtonDown) {
        cancelTiltTimer();

        boolean physicalRightDown = rightButtonDown || InputHelper.isPhysicalRightPressed();
        rightPressed = false;
        rightLongPressTiltTriggered = false;
        wasAimBeforePress = false;
        ignoreRightUntilRelease = physicalRightDown;

        if (physicalRightDown) {
            TiltController.exitTilt();
            TiltController.cancelAim(player);
            TiltController.releaseUseInput();
        }
    }

    @Override
    public void reset() {
        cancelTiltTimer();
        rightPressed = false;
        rightLongPressTiltTriggered = false;
        wasAimBeforePress = false;
        ignoreRightUntilRelease = false;
        wasScreenOpen = false;
    }

    @Override
    public void onHoldKeyReleased(LocalPlayer player) {
        cancelTiltTimer();
        if (ignoreRightUntilRelease) {
            rightPressed = false;
            rightLongPressTiltTriggered = false;
            return;
        }
        rightPressed = InputHelper.isPhysicalRightPressed();
        if (rightPressed) {
            rightLongPressTiltTriggered = true;
            if (TiltController.isHoldingGun(player)) {
                TiltController.enterTilt(false);
            }
        } else {
            rightLongPressTiltTriggered = false;
        }
    }

    private void handleShortPressRelease(LocalPlayer player) {
        boolean targetAim = !wasAimBeforePress;
        if (targetAim) {
            TiltController.restoreAim(player);
        } else {
            TiltController.cancelAim(player);
        }
        if (BTPConfig.showLongPressTiltMessages && targetAim) {
            BTPTipsHelper.sendAimOnMessage(player);
        }
    }

    private void cancelTiltTimer() {
        tiltTimerGeneration++;
        ScheduledFuture<?> task = tiltTimerTask;
        if (task != null && !task.isDone()) {
            task.cancel(false);
            tiltTimerTask = null;
        }
    }

    private void scheduleTiltTimer() {
        int threshold = BTPConfig.longPressThreshold;
        final long gen = ++tiltTimerGeneration;
        tiltTimerTask = TiltController.SCHEDULER.schedule(() -> {
            Minecraft.getInstance().execute(() -> {
                if (gen != tiltTimerGeneration) return;
                if (!rightPressed || rightLongPressTiltTriggered) return;

                LocalPlayer currentPlayer = Minecraft.getInstance().player;
                if (currentPlayer == null) return;

                if (TiltController.isHoldingGun(currentPlayer)
                        && TiltController.canTiltOnGun(currentPlayer.getMainHandItem())) {
                    TiltController.cancelAim(currentPlayer);
                    TiltController.enterTilt(true);
                    rightLongPressTiltTriggered = true;

                    if (BTPConfig.showLongPressTiltMessages) {
                        BTPTipsHelper.sendTiltOnMessage(currentPlayer);
                    }
                }
            });
        }, threshold, TimeUnit.MILLISECONDS);
    }

    private void forceStopAllActions(LocalPlayer player) {
        if (player == null) return;
        TiltController.cancelAim(player);
        rightPressed = false;
        cancelTiltTimer();
        rightLongPressTiltTriggered = false;
        wasAimBeforePress = false;
        TiltController.releaseUseInput();
        TiltController.forceReset();
    }
}