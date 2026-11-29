package com.feima.btp.client.tilt;

import com.feima.btp.BTPMod;
import com.feima.btp.client.compat.ClientNetworkHelper;
import com.feima.btp.client.compat.TaCZLabsCompat;
import com.feima.btp.config.BTPConfig;
import com.feima.btp.config.TiltTriggerMode;
import com.feima.btp.network.NetworkHandler;
import com.feima.btp.network.ServerboundTiltPacket;
import com.feima.btp.network.TiltStateStorage;
import com.feima.btp.util.InputHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;

/**
 * 据枪状态机的中央控制器。
 *
 * <p><b>职责边界</b>：
 * <ul>
 *   <li>持有唯一的"是否据枪"状态 {@code tilting}</li>
 *   <li>负责网络广播（ServerboundTiltPacket）</li>
 *   <li>负责 TaCZ:Labs 准星抑制 / 恢复</li>
 *   <li>负责进入据枪时的瞄准取消、疾跑打断</li>
 *   <li>处理 Hold 键（按住据枪键），它是跨模式的基础能力</li>
 *   <li>分发其他输入事件到当前激活的 {@link TiltMode}</li>
 * </ul>
 *
 * <p><b>NONE 模式契约</b>：{@link TiltTriggerMode#NONE} 下 {@code activeMode == null}，
 * 但 Hold 键仍是跨模式基础能力。因此本类的 tick 逻辑<b>不能</b>因
 * {@code activeMode == null} 整体 early return——必须在无 mode 时仍清空按键
 * 队列、仍执行 {@link #suppressAimIfTilting} 与 {@link #forceReset}。
 * 否则 HOLD_TO_AIM=true 时 TaCZ 每 tick 重新 aim 会抵消据枪，
 * 且 TOGGLE/HOLD 键的 click 队列会无限累积。
 *
 * <p><b>Hold 键绑鼠标时的 cancel 契约</b>：{@link #onMouseInput} 在
 * {@link #handleHoldKey} 返回 true 时会 cancel 鼠标事件。因此
 * {@code handleHoldKey} 的返回值被严格定义为「<b>本次事件是否真正改变了
 * hold 状态且应被 BTP 接管</b>」——GUI 打开时的 RELEASE 虽然会改变 hold 状态，
 * 但不应 cancel（让 GUI 正常处理鼠标事件），因此返回 false。
 *
 * <p><b>事件优先级契约（{@code onClientTick}）</b>：
 * TaCZ 的 {@code AimKey.onAimHoldingPreInput} 在 {@code TickEvent.ClientTickEvent.END}
 * 每 tick 执行 {@code onAimInput(false)}，当 {@code HOLD_TO_AIM=true} 时会
 * 重新 aim(true)。{@link #suppressAimIfTilting} 必须<b>在 TaCZ 之后执行</b>
 * 才能压制成功——否则 TaCZ 会重新开镜，据枪失效。
 *
 * <p>当前 {@code onClientTick} 显式声明 {@code EventPriority.LOWEST}，
 * 保证本类在 TaCZ 之后执行。这是<b>对抗未来变化</b>的防御——如果依赖
 * Forge 默认注册顺序（TaCZ 先加载 → 先执行），一旦 TaCZ 调整优先级或
 * Forge 改变调度策略，压制就会静默失效（据枪时仍能开镜）。
 */
@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TiltController {

    public static final ScheduledExecutorService SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "BTP-TiltTimer");
                t.setDaemon(true);
                return t;
            });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (SCHEDULER.isShutdown()) return;
            SCHEDULER.shutdown();
            try {
                if (!SCHEDULER.awaitTermination(100, TimeUnit.MILLISECONDS)) {
                    SCHEDULER.shutdownNow();
                }
            } catch (InterruptedException e) {
                SCHEDULER.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }, "BTP-TiltTimer-Shutdown"));
    }

    // ============================================================
    // 全局状态
    // ============================================================

    private static boolean tilting = false;
    private static boolean wasAimingBeforeTilt = false;
    private static TiltMode activeMode = null;
    private static boolean holdActive = false;

    private TiltController() {}

    // ============================================================
    // 查询 API
    // ============================================================

    public static boolean isTilting() {
        if (!tilting) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        return IGun.mainHandHoldGun(player);
    }

    public static boolean getWasAimingBeforeTilt() {
        return wasAimingBeforeTilt;
    }

    public static boolean isHoldActive() {
        return holdActive;
    }

    public static boolean isHoldingTiltAndAiming() {
        if (!holdActive) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        return operator.isAim() || AimKey.AIM_KEY.isDown();
    }

    public static boolean isZoomStageMode() {
        return ensureMode() == ZoomStageTiltMode.INSTANCE;
    }

    // ============================================================
    // 状态转换 API（供 Mode 调用）
    // ============================================================

    public static void enterTilt(boolean recordAim) {
        if (tilting) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (recordAim) {
            wasAimingBeforeTilt = IClientPlayerGunOperator.fromLocalPlayer(player).isAim();
        }

        if (BTPConfig.breakSprint) {
            player.setSprinting(false);
        }
        IClientPlayerGunOperator.fromLocalPlayer(player).aim(false);
        AimKey.AIM_KEY.setDown(false);
        tilting = true;
        TiltStateStorage.setTiltState(player.getUUID(), true);
        TaCZLabsCompat.suppressCrosshair();
        sendTiltStateToServer(true);
    }

    public static void exitTilt() {
        if (!tilting) return;
        tilting = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            TiltStateStorage.setTiltState(player.getUUID(), false);
        }
        TaCZLabsCompat.restoreCrosshair();
        sendTiltStateToServer(false);
    }

    /**
     * 强制重置据枪状态。
     *
     * <p><b>必须一并清 {@code holdActive}</b>：调用点
     * {@code onClientTick} 的 {@code if (tilting && !isHoldingGun(player)) forceReset();}
     * 覆盖「按住 HOLD 键期间切到非枪物品」的场景。如果只清 {@code tilting}
     * 不清 {@code holdActive}，玩家重新持枪后按 HOLD 键时，
     * {@code handleHoldKey} 的 {@code if (!holdActive)} 会因 holdActive 仍为
     * true 而跳过 {@code enterTilt}，反而在松开 HOLD 键时才进入据枪——
     * 按键语义完全颠倒。
     */
    public static void forceReset() {
        boolean wasTilting = tilting;
        tilting = false;
        holdActive = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            TiltStateStorage.setTiltState(player.getUUID(), false);
        }
        if (wasTilting) {
            sendTiltStateToServer(false);
        }
        wasAimingBeforeTilt = false;
        TaCZLabsCompat.restoreCrosshair();
    }

    // ============================================================
    // 辅助方法（供 Mode 复用）
    // ============================================================

    public static void restoreAim(LocalPlayer player) {
        if (player == null) return;
        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (!op.isAim()) {
            op.aim(true);
            AimKey.AIM_KEY.setDown(true);
        }
    }

    public static void cancelAim(LocalPlayer player) {
        if (player == null) return;
        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (op.isAim()) {
            op.aim(false);
            AimKey.AIM_KEY.setDown(false);
        }
    }

    public static boolean isHoldingGun(LocalPlayer player) {
        if (player == null) return false;
        return IGun.mainHandHoldGun(player);
    }

    public static void releaseUseInput() {
        Minecraft.getInstance().options.keyUse.setDown(false);
    }

    private static void suppressAimIfTilting(LocalPlayer player) {
        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (op.isAim()) {
            op.aim(false);
        }
        if (AimKey.AIM_KEY.isDown()) {
            AimKey.AIM_KEY.setDown(false);
        }
    }

    private static void sendTiltStateToServer(boolean state) {
        if (Minecraft.getInstance().player == null) return;
        if (!ClientNetworkHelper.isServerPresent()) return;
        NetworkHandler.CHANNEL.sendToServer(
                new ServerboundTiltPacket(state, (float) BTPConfig.tiltSpreadMultiplier)
        );
    }

    // ============================================================
    // 模式映射与分发
    // ============================================================

    private static TiltMode modeFor(TiltTriggerMode trigger) {
        return switch (trigger) {
            case DEFAULT -> DefaultTiltMode.INSTANCE;
            case LONG_PRESS -> LongPressTiltMode.INSTANCE;
            case ZOOM_STAGE -> ZoomStageTiltMode.INSTANCE;
            case NONE -> null;
        };
    }

    private static TiltMode determineMode() {
        return modeFor(BTPConfig.tiltTriggerMode);
    }

    private static TiltMode ensureMode() {
        if (activeMode == null) {
            activeMode = determineMode();
        }
        return activeMode;
    }

    public static boolean tryHandleZoomAsTilt() {
        if (ensureMode() != ZoomStageTiltMode.INSTANCE) return false;
        return ZoomStageTiltMode.INSTANCE.tryHandleZoomAsTilt();
    }

    // ============================================================
    // Hold 键处理（跨模式基础能力）
    // ============================================================

    /**
     * 处理 Hold 键输入。
     *
     * <p><b>返回值语义</b>：<b>只有「改变 hold 状态且应被 BTP 接管」时返回 true</b>。
     * 特别地：
     * <ul>
     *   <li>PRESS 在 GUI 打开时<b>不</b>进入 hold，也不消费——让 GUI 正常点击</li>
     *   <li>RELEASE 在 GUI 打开时<b>会</b>退出 hold（状态更新），但<b>不</b>消费
     *       ——避免 cancel 鼠标事件导致 GUI 拖拽卡住</li>
     *   <li>NONE 模式下的 RELEASE 在右键仍按着时需显式 {@link #restoreAim}：
     *       {@link #enterTilt} 清了 TaCZ 的 {@code AimKey}，而无 mode 时没人
     *       调 {@code onHoldKeyReleased}，需要在此补上</li>
     * </ul>
     */
    private static boolean handleHoldKey(Minecraft mc, LocalPlayer player,
                                         int keyOrButton, int action, boolean isMouseEvent) {
        if (!BTPConfig.enableHoldTilt) return false;

        InputConstants.Key bound = HOLD_TILT_KEY.getKey();
        boolean boundIsMouse = bound.getType() == InputConstants.Type.MOUSE;
        if (boundIsMouse != isMouseEvent) return false;

        if (keyOrButton != bound.getValue()) return false;

        if (action != GLFW.GLFW_PRESS && action != GLFW.GLFW_RELEASE) return false;

        while (HOLD_TILT_KEY.consumeClick()) {}

        if (!isHoldingGun(player)) {
            if (holdActive) {
                holdActive = false;
                exitTilt();
                return true;
            }
            return false;
        }

        if (action == GLFW.GLFW_PRESS) {
            if (mc.screen != null) return false;
            if (!holdActive) {
                holdActive = true;
                enterTilt(true);
                return true;
            }
            return false;
        }

        // RELEASE
        if (holdActive) {
            holdActive = false;
            exitTilt();
            TiltMode mode = ensureMode();
            if (mode != null) {
                mode.onHoldKeyReleased(player);
            } else if (InputHelper.isPhysicalRightPressed()) {
                // NONE 模式：enterTilt 清了 AimKey，无 mode 可回调，显式恢复瞄准。
                // 这是 BTP 的「退出据枪后自动开镜」设计在 NONE 模式下的对齐行为。
                restoreAim(player);
            }
            // GUI 打开时不 cancel 事件——状态已更新，但让 GUI 正常处理鼠标
            return mc.screen == null;
        }
        return false;
    }

    // ============================================================
    // 事件订阅
    // ============================================================

    @SubscribeEvent
    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TiltMode mode = ensureMode();
        if (mode != null) {
            mode.reset();
        }
        holdActive = false;
        forceReset();
        activeMode = null;
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (handleHoldKey(mc, player, event.getKey(), event.getAction(), false)) return;

        if (mc.screen != null) return;

        TiltMode mode = ensureMode();
        if (mode == null) return;
        mode.onKeyInput(mc, player, event.getKey(), event.getAction());
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (handleHoldKey(mc, player, event.getButton(), event.getAction(), true)) {
            event.setCanceled(true);
            return;
        }

        if (mc.screen != null) return;

        TiltMode mode = ensureMode();
        if (mode == null) return;
        if (mode.onMouseInput(mc, player, event.getButton(), event.getAction())) {
            event.setCanceled(true);
        }
    }

    /**
     * 每 tick 的状态维护。
     *
     * <p><b>显式 {@code EventPriority.LOWEST} 的原因</b>：
     * TaCZ 的 {@code AimKey.onAimHoldingPreInput} 在 {@code ClientTickEvent.END}
     * 每 tick 重设 aim。{@link #suppressAimIfTilting} 必须在 TaCZ 之后执行才能压制成功。
     * 依赖 Forge 默认注册顺序（TaCZ 先加载 → 先执行）是脆弱的：
     * 一旦 TaCZ 调整优先级或 Forge 改变调度策略，压制就会静默失效。
     * 显式声明 LOWEST 让「BTP 在 TaCZ 之后」成为契约而非巧合。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (!BTPConfig.enableHoldTilt && holdActive) {
            holdActive = false;
            exitTilt();
            TiltMode mode = ensureMode();
            if (mode != null) {
                mode.onHoldKeyReleased(player);
            }
        }

        TiltMode desiredMode = determineMode();

        if (activeMode != desiredMode) {
            if (activeMode != null) {
                activeMode.reset();
            }
            holdActive = false;
            forceReset();
            activeMode = desiredMode;
        }

        // 无 mode（NONE 模式）时也要清按键队列，否则 TOGGLE/HOLD 键的 click 累积
        if (activeMode != null) {
            activeMode.onClientTick(mc, player);
        } else {
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
        }

        // 以下逻辑<b>不</b>依赖 activeMode——NONE 模式下 Hold 键据枪同样需要：
        // - suppressAimIfTilting：HOLD_TO_AIM=true 时 TaCZ 每 tick 重新 aim 会抵消据枪
        // - forceReset：持枪切空手时状态需要清理
        if (tilting) {
            suppressAimIfTilting(player);
        }

        if (tilting && !isHoldingGun(player)) {
            forceReset();
        }
    }
}