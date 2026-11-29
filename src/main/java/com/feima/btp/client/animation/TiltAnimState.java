package com.feima.btp.client.animation;

/**
 * 内聚的状态机：IDLE / TILTING / FIRE / EXITING。
 *
 * <p>FIRE 与 TILTING 的唯一区别是"层里的 IAnimation 是 fire 还是 loop"——
 * 对 TiltAdjust 而言两者等价（都应用修正），对 BTPAnimator 而言需要区分以决定
 * fire 结束后切回 loop 的时机。
 *
 * <p><b>时钟选择</b>：使用 {@link System#nanoTime()}（单调时钟）而非
 * {@code System.currentTimeMillis()}。后者在 NTP 校时、系统休眠唤醒、
 * 用户手动改时间时可能跳变，导致 exit 过渡瞬间提前结束或永不结束。
 *
 * <p><b>proneTransitionFrames 的生命周期</b>：{@code reset()} 只清 phase 与
 * exit 时间戳，<b>不清</b> {@code proneTransitionFrames}——爬起后的 8 帧
 * hardClear 依赖它持续返回 true。完整清理（如登出）使用 {@link #resetAll()}。
 * 这个区分修复了原实现中 {@code reset()} 清零帧数导致 recovery 实际只生效
 * 1 帧的问题。
 */
public final class TiltAnimState {
    public enum Phase { IDLE, TILTING, FIRE, EXITING }

    private static final int PRONE_RECOVERY_FRAMES = 8;

    private Phase phase = Phase.IDLE;
    private long exitStartNs = 0L;
    private boolean proneRecovery = false;
    private int proneTransitionFrames = 0;

    public Phase phase() { return phase; }
    public boolean isTilting() { return phase == Phase.TILTING; }
    public boolean isFiring() { return phase == Phase.FIRE; }
    public boolean isExiting() { return phase == Phase.EXITING; }
    public boolean inProneRecovery() { return proneRecovery; }

    /** 倾斜动画是否处于活跃状态（含 FIRE）——TiltAdjust 应用条件。 */
    public boolean isAnimActive() {
        return phase == Phase.TILTING || phase == Phase.FIRE;
    }

    public void markTilting() {
        phase = Phase.TILTING;
        proneRecovery = false;
    }

    public void markFiring() {
        phase = Phase.FIRE;
    }

    public void beginExit() {
        phase = Phase.EXITING;
        exitStartNs = System.nanoTime();
    }

    public boolean exitElapsed(long transitionMs) {
        if (phase != Phase.EXITING) return false;
        long elapsedMs = (System.nanoTime() - exitStartNs) / 1_000_000L;
        return elapsedMs > transitionMs + 50;
    }

    /**
     * 轻量重置：清 phase 与 exit 时间戳，但保留 {@code proneTransitionFrames}。
     *
     * <p>用于动画层的 {@code hardClear}——爬起 recovery 期间 {@code hardClear}
     * 每帧都会调用本方法，如果这里清零帧数，recovery 会退化成 1 帧。完整
     * 清理（登出、跨世界）请用 {@link #resetAll()}。
     */
    public void reset() {
        phase = Phase.IDLE;
        exitStartNs = 0L;
        proneRecovery = false;
    }

    /**
     * 完整重置：包含 {@code proneTransitionFrames}。
     *
     * <p>仅用于「整局状态需要完全清零」的场景（玩家登出、切模式等）。
     */
    public void resetAll() {
        reset();
        proneTransitionFrames = 0;
    }

    public void onProneChanged(boolean wasProne, boolean isProne) {
        if (wasProne && !isProne) {
            proneTransitionFrames = PRONE_RECOVERY_FRAMES;
            proneRecovery = true;
        }
    }

    public boolean tickProneTransition() {
        if (proneTransitionFrames > 0) {
            proneTransitionFrames--;
            return true;
        }
        return false;
    }
}