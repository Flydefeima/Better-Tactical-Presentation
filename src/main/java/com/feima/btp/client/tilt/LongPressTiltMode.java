package com.feima.btp.client.tilt;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.util.BTPTipsHelper;
import com.feima.btp.util.InputHelper;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;

/**
 * 右键长按触发模式。
 *
 * <p>语义：
 * <ul>
 *   <li>右键短按 → 切换瞄准开关</li>
 *   <li>右键长按超过 {@code longPressThreshold} 毫秒 → 进入据枪；松开退出</li>
 *   <li>B 键禁用</li>
 * </ul>
 *
 * <p><b>短按释放的 aim toggle 契约</b>：{@code onMouseInput} 的 RELEASE 分支
 * 和 {@code onClientTick} 的物理松开兜底分支都会执行"短按 toggle aim"。
 * 两者调用同一个 {@link #handleShortPressRelease(LocalPlayer)}，确保在
 * RELEASE 事件被其他模组 cancel 时行为一致——否则会出现"点一下右键，
 * 有时能切瞄准，有时不能"的偶发 bug。
 *
 * <p><b>定时器代际契约</b>：{@code tiltTimerGeneration} 是单调递增的计数器。
 * 每次 press 都会递增并捕获当前值；lambda 在 {@code Minecraft.execute} 中
 * 先校验 {@code gen == tiltTimerGeneration} 再执行。这防止了
 * 「A 的定时器已进入主线程队列但未执行，玩家释放并重新按下 B」时，
 * A 的 lambda 读到 {@code tiltTimerTask = B} 而误判自己就是 B 的场景。
 */
public final class LongPressTiltMode implements TiltMode {

    public static final LongPressTiltMode INSTANCE = new LongPressTiltMode();

    private boolean rightPressed = false;
    private boolean rightLongPressTiltTriggered = false;
    private boolean wasAimBeforePress = false;

    private ItemStack lastMainHand = ItemStack.EMPTY;
    private int lastSelectedSlot = -1;
    private boolean initialized = false;

    private volatile long tiltTimerGeneration = 0;
    private volatile ScheduledFuture<?> tiltTimerTask = null;

    private LongPressTiltMode() {}

    @Override
    public String id() {
        return "long_press";
    }

    @Override
    public void onKeyInput(Minecraft mc, LocalPlayer player, int keyCode, int action) {
        // B 键在长按模式下禁用
    }

    @Override
    public boolean onMouseInput(Minecraft mc, LocalPlayer player, int button, int action) {
        if (TiltController.isHoldActive()) return false;

        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;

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

            int threshold = BTPConfig.longPressThreshold;
            final long gen = ++tiltTimerGeneration;
            tiltTimerTask = TiltController.SCHEDULER.schedule(() -> {
                Minecraft.getInstance().execute(() -> {
                    if (gen != tiltTimerGeneration) {
                        return;
                    }
                    if (!rightPressed || rightLongPressTiltTriggered) {
                        return;
                    }
                    LocalPlayer currentPlayer = Minecraft.getInstance().player;
                    if (currentPlayer == null) return;
                    if (TiltController.isHoldingGun(currentPlayer)) {
                        TiltController.cancelAim(currentPlayer);
                        TiltController.enterTilt(true);
                        rightLongPressTiltTriggered = true;

                        if (BTPConfig.showLongPressTiltMessages) {
                            BTPTipsHelper.sendTiltOnMessage(currentPlayer);
                        }
                    }
                });
            }, threshold, TimeUnit.MILLISECONDS);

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

        if (!initialized) {
            lastMainHand = player.getMainHandItem().copy();
            lastSelectedSlot = player.getInventory().selected;
            initialized = true;
        }

        if (mc.screen != null) {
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

        // 物理松开兜底：RELEASE 事件可能被其他模组 cancel，靠物理状态兜底
        if (rightPressed && !InputHelper.isPhysicalRightPressed()) {
            rightPressed = false;
            cancelTiltTimer();
            if (rightLongPressTiltTriggered) {
                TiltController.exitTilt();
                rightLongPressTiltTriggered = false;
            } else {
                // 短按：与 onMouseInput 的 RELEASE 分支行为一致——toggle aim
                handleShortPressRelease(player);
            }
        }

        ItemStack currentMainHand = player.getMainHandItem();
        if (!ItemStack.matches(currentMainHand, lastMainHand)) {
            if (BTPConfig.resetToAimOnItemSwitch) {
                if (isRealItemSwitch(player, currentMainHand)) {
                    forceStopAllActions(player);
                }
            } else if (!TiltController.isHoldingGun(player) && rightPressed) {
                forceStopAllActions(player);
            }
            lastMainHand = currentMainHand.copy();
        }

        while (TOGGLE_TILT_KEY.consumeClick()) {}
        while (HOLD_TILT_KEY.consumeClick()) {}
    }

    @Override
    public void reset() {
        cancelTiltTimer();
        rightPressed = false;
        rightLongPressTiltTriggered = false;
        wasAimBeforePress = false;
        lastMainHand = ItemStack.EMPTY;
        lastSelectedSlot = -1;
        initialized = false;
    }

    @Override
    public void onHoldKeyReleased(LocalPlayer player) {
        rightPressed = InputHelper.isPhysicalRightPressed();
        cancelTiltTimer();
        if (rightPressed) {
            rightLongPressTiltTriggered = true;
            if (TiltController.isHoldingGun(player)) {
                TiltController.enterTilt(false);
            }
        } else {
            rightLongPressTiltTriggered = false;
        }
    }

    /**
     * 短按释放：切换瞄准开关。
     *
     * <p>由 {@code onMouseInput} 的 RELEASE 分支和 {@code onClientTick} 的
     * 物理松开兜底分支共用，确保两种触发路径行为一致。
     */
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

    private boolean isRealItemSwitch(LocalPlayer player, ItemStack currentMainHand) {
        int selected = player.getInventory().selected;
        if (selected != lastSelectedSlot) {
            lastSelectedSlot = selected;
            return true;
        }
        return currentMainHand.getItem() != lastMainHand.getItem();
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