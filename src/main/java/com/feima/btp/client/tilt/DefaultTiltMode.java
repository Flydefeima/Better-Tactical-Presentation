package com.feima.btp.client.tilt;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.util.BTPTipsHelper;
import com.feima.btp.util.InputHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;

public final class DefaultTiltMode implements TiltMode {

    public static final DefaultTiltMode INSTANCE = new DefaultTiltMode();

    private int mode = 0;
    private boolean rightPressed = false;
    private boolean suppressRightClick = false;
    private boolean wasScreenOpen = false;

    private DefaultTiltMode() {}

    @Override
    public String id() {
        return "default";
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    @Override
    public void onKeyInput(Minecraft mc, LocalPlayer player, int keyCode, int action) {
        if (keyCode != TOGGLE_TILT_KEY.getKey().getValue()) return;
        if (action != GLFW.GLFW_RELEASE) return;
        handleToggleKey(player);
    }

    @Override
    public boolean onMouseInput(Minecraft mc, LocalPlayer player, int button, int action) {
        if (TiltController.isHoldActive()) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;

        if (suppressRightClick) {
            if (action == GLFW.GLFW_RELEASE) {
                suppressRightClick = false;
                return false;
            }
            TiltController.releaseUseInput();
            return true;
        }

        if (!TiltController.isHoldingGun(player)) {
            if (rightPressed) {
                forceStopAllActions(player);
                return true;
            }
            rightPressed = false;
            return false;
        }

        if (mode == 0) {
            rightPressed = action == GLFW.GLFW_PRESS;
            return false;
        }

        rightPressed = action == GLFW.GLFW_PRESS;
        if (rightPressed) {
            TiltController.enterTilt(true);
        } else {
            TiltController.exitTilt();
        }
        return true;
    }

    @Override
    public void onClientTick(Minecraft mc, LocalPlayer player) {
        if (TiltController.isHoldActive()) {
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
            return;
        }

        if (mc.screen != null) {
            wasScreenOpen = true;
            if (rightPressed || TiltController.isTilting()) {
                rightPressed = false;
                TiltController.exitTilt();
                suppressRightClick = false;
                TiltController.releaseUseInput();
            }
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
            return;
        }

        // 仅在 GUI 刚关闭的第一帧检测恢复
        if (wasScreenOpen) {
            wasScreenOpen = false;
            if (InputHelper.isPhysicalRightPressed() && TiltController.isHoldingGun(player)) {
                rightPressed = true;
                if (mode == 1) {
                    TiltController.enterTilt(false);
                } else {
                    TiltController.restoreAim(player);
                }
            }
        }

        if (suppressRightClick) {
            TiltController.releaseUseInput();
            if (!InputHelper.isPhysicalRightPressed()) {
                suppressRightClick = false;
            }
        }

        if (!TiltController.isHoldingGun(player) && rightPressed) {
            forceStopAllActions(player);
        }

        while (TOGGLE_TILT_KEY.consumeClick()) {}
        while (HOLD_TILT_KEY.consumeClick()) {}

        if (rightPressed && !InputHelper.isPhysicalRightPressed()) {
            TiltController.exitTilt();
            rightPressed = false;
            TiltController.releaseUseInput();
            suppressRightClick = false;
        }
    }

    @Override
    public void onGunChanged(Minecraft mc, LocalPlayer player, boolean rightButtonDown) {
        rightPressed = rightButtonDown;
        if (rightButtonDown) {
            if (mode == 1 && !TiltController.isTilting()) {
                TiltController.enterTilt(false);
            } else if (mode == 0) {
                TiltController.restoreAim(player);
            }
        }
    }

    @Override
    public void reset() {
        mode = 0;
        rightPressed = false;
        suppressRightClick = false;
        wasScreenOpen = false;
    }

    @Override
    public void onHoldKeyReleased(LocalPlayer player) {
        rightPressed = InputHelper.isPhysicalRightPressed();
        if (!rightPressed) return;
        if (!TiltController.isHoldingGun(player)) return;

        if (mode == 1) {
            TiltController.enterTilt(false);
        } else {
            TiltController.restoreAim(player);
        }
    }

    private void handleToggleKey(LocalPlayer player) {
        if (!TiltController.isHoldingGun(player)) return;

        int newMode = 1 - mode;

        if (BTPConfig.interruptOnToggle) {
            forceStopAllActions(player);
            mode = newMode;
            BTPTipsHelper.sendModeSwitchMessage(player, newMode == 1);
            return;
        }

        if (rightPressed) {
            if (mode == 0 && newMode == 1) {
                TiltController.enterTilt(true);
                suppressRightClick = true;
            } else if (mode == 1 && newMode == 0) {
                TiltController.exitTilt();
                TiltController.restoreAim(player);
            }
        }

        mode = newMode;
        TiltController.releaseUseInput();
        BTPTipsHelper.sendModeSwitchMessage(player, newMode == 1);
    }

    private void forceStopAllActions(LocalPlayer player) {
        if (player == null) return;
        TiltController.cancelAim(player);
        rightPressed = false;
        TiltController.releaseUseInput();
        suppressRightClick = true;
        TiltController.forceReset();
    }
}