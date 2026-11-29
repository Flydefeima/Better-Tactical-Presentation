package com.feima.btp.client.animation;

import com.feima.btp.client.TiltStateManager;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * BTP 上半身据枪姿态修正。
 *
 * <p>POSITION：仅步枪左手绕右手枢轴旋转，旋转量 clamp 到
 * [-maxUp, +maxDown]，超限后位置冻结在边界。
 *
 * <p>ROTATION 左手：
 * <ul>
 *   <li><b>步枪</b>：未超限时按方向乘系数；超限后保持到达限制时的旋转量，
 *       再叠加超限部分的原始 pitch 增量（边界连续、单调）。</li>
 *   <li><b>手枪</b>：直接 {@code composeParentPitch(pitch)}，不应用系数
 *       和超限分段——保持手枪动画的原样表现。</li>
 * </ul>
 *
 * <p><b>判定基准是输入 pitch 的绝对角度</b>（不含动画关键帧的绝对角度）。
 */
public class TiltAdjust extends AdjustmentModifier {
    private static final float GIMBAL_EPSILON = 1.0e-5f;

    /** 右手握把 init offset，左手绕此点做 pitch 旋转。 */
    private static final Vec3f RIFLE_LEFT_ARM_PIVOT_FALLBACK = new Vec3f(-5, 2, 0);

    /** 左手 ROTATION pitch 系数（仅步枪）。 */
    private static final float UP_PITCH_MULTIPLIER = 1.5f;
    private static final float DOWN_PITCH_MULTIPLIER = 1.0f;

    /** 左手旋转角度硬编码上限（仅步枪）。 */
    private static final float MAX_UP_RAD = 30.0f * Mth.DEG_TO_RAD;
    private static final float MAX_DOWN_RAD = 30.0f * Mth.DEG_TO_RAD;

    private static boolean applying = false;
    private static boolean useComplexCorrection = false;

    private static float weight = 0.0f;
    private static float weightStart = 0.0f;
    private static float weightTarget = 0.0f;
    private static long fadeStartNs = 0L;
    private static long fadeDurationMs = 1L;
    private static boolean fading = false;

    public static void setApplying(boolean v) {
        applying = v;
        if (!v) {
            fading = false;
            weight = 0.0f;
            weightStart = 0.0f;
            weightTarget = 0.0f;
        }
    }

    public static boolean isApplying() {
        return applying;
    }

    public static void setUseComplexCorrection(boolean v) {
        useComplexCorrection = v;
    }

    public static void startFadeIn(long durationMs) {
        weightStart = weight;
        weightTarget = 1.0f;
        fadeStartNs = System.nanoTime();
        float delta = Math.abs(weightTarget - weightStart);
        fadeDurationMs = Math.max(1L, (long) (durationMs * delta));
        fading = true;
    }

    public static void startFadeOut(long durationMs) {
        weightStart = weight;
        weightTarget = 0.0f;
        fadeStartNs = System.nanoTime();
        float delta = Math.abs(weightTarget - weightStart);
        fadeDurationMs = Math.max(1L, (long) (durationMs * delta));
        fading = true;
    }

    private static float currentWeight() {
        if (fading) {
            long elapsedMs = (System.nanoTime() - fadeStartNs) / 1_000_000L;
            if (elapsedMs >= fadeDurationMs) {
                weight = weightTarget;
                fading = false;
            } else {
                float t = (float) elapsedMs / fadeDurationMs;
                weight = weightStart + (weightTarget - weightStart) * t;
            }
        }
        return weight;
    }

    private final AbstractClientPlayer player;
    private final boolean isLocal;

    private TiltAdjust(AbstractClientPlayer player) {
        super(partName -> Optional.empty());
        this.player = player;
        this.isLocal = player instanceof LocalPlayer;
    }

    public static AdjustmentModifier getModifier(AbstractClientPlayer player) {
        return new TiltAdjust(player);
    }

    @Override
    public @NotNull Vec3f get3DTransform(@NotNull String partName,
                                         @NotNull TransformType type,
                                         float tickDelta,
                                         @NotNull Vec3f value0) {
        Vec3f animated = super.get3DTransform(partName, type, tickDelta, value0);

        if (!isActive() || shouldPauseViewAdjustment()) {
            return animated;
        }

        float w;
        if (isLocal) {
            if (!applying) return animated;
            w = currentWeight();
        } else {
            if (!TiltStateManager.isTilting(player)) return animated;
            w = 1.0f;
        }

        if (w <= 0.0f) return animated;

        float pitch = Mth.wrapDegrees(Mth.lerp(tickDelta, player.xRotO, player.getXRot()));
        float pitchRadians = pitch * Mth.DEG_TO_RAD * w;

        boolean isRifle = !TiltAnimNames.isPistol(player.getMainHandItem());

        // ============================================================
        // POSITION：仅步枪左手 → 绕右手枢轴旋转（贴合护木）
        // ============================================================
        // 手枪不进入此分支，POSITION 原样返回。
        if (type == TransformType.POSITION && "leftArm".equals(partName) && isRifle) {
            float limitedPitch = Mth.clamp(pitchRadians, -MAX_UP_RAD, MAX_DOWN_RAD);
            Vec3f gunPivot = super.get3DTransform("rightArm", type, tickDelta, RIFLE_LEFT_ARM_PIVOT_FALLBACK);
            return rotateAroundPivot(animated, gunPivot, limitedPitch);
        }

        if (type != TransformType.ROTATION) return animated;

        // ============================================================
        // ROTATION
        // ============================================================

        if ("rightArm".equals(partName)) {
            return composeParentPitch(animated, pitchRadians);
        }

        if ("leftArm".equals(partName)) {
            if (!isRifle) {
                // 手枪：原始行为，无系数、无超限分段。
                return composeParentPitch(animated, pitchRadians);
            }

            // 步枪：系数 + 超限分段。
            float baseMultiplier = pitch < 0.0f ? UP_PITCH_MULTIPLIER : DOWN_PITCH_MULTIPLIER;
            float sign = pitch < 0.0f ? -1.0f : 1.0f;
            float limitRad = pitch < 0.0f ? MAX_UP_RAD : MAX_DOWN_RAD;
            float absPitch = Math.abs(pitchRadians);

            float rotationPitch;
            if (absPitch <= limitRad) {
                rotationPitch = pitchRadians * baseMultiplier;
            } else {
                // 超限：保持到达限制时的旋转量，再叠加超限部分的原始增量。
                float heldRotation = sign * limitRad * baseMultiplier;
                float extraPitch = pitchRadians - sign * limitRad;
                rotationPitch = heldRotation + extraPitch;
            }
            return composeParentPitch(animated, rotationPitch);
        }

        if ("head".equals(partName)) {
            if (isVisuallyCrawling()) {
                return applyCrawlingHeadYaw(animated, tickDelta, w);
            }
            return animated.add(new Vec3f(pitchRadians, 0, 0));
        }

        return animated;
    }

    /** 把 position 相对 pivot 的 (y, z) 偏移绕 X 轴旋转 pitch 弧度。 */
    static Vec3f rotateAroundPivot(Vec3f position, Vec3f pivot, float pitch) {
        float y = position.getY() - pivot.getY();
        float z = position.getZ() - pivot.getZ();
        float sin = (float) Math.sin(pitch);
        float cos = (float) Math.cos(pitch);
        return new Vec3f(position.getX(), pivot.getY() + cos * y - sin * z,
                pivot.getZ() + sin * y + cos * z);
    }

    private boolean shouldPauseViewAdjustment() {
        Minecraft minecraft = Minecraft.getInstance();
        return player.equals(minecraft.player) && minecraft.screen != null;
    }

    private boolean isVisuallyCrawling() {
        return !player.isSwimming() && player.getPose() == Pose.SWIMMING;
    }

    private Vec3f applyCrawlingHeadYaw(Vec3f animated, float tickDelta, float w) {
        float bodyYaw = Mth.rotLerp(tickDelta, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(tickDelta, player.yHeadRotO, player.yHeadRot);
        float relativeYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -85.0f, 85.0f);
        return animated.add(new Vec3f(0.0f, 0.0f, -relativeYaw * Mth.DEG_TO_RAD * w));
    }

    /** Rx(pitch) 左乘到骨骼的 ZYX 欧拉旋转，再分解回 ZYX 欧拉角。 */
    static Vec3f composeParentPitch(Vec3f rotation, float pitch) {
        float armPitch = rotation.getX();
        float yaw = rotation.getY();
        float roll = rotation.getZ();

        float sinX = Mth.sin(armPitch);
        float cosX = Mth.cos(armPitch);
        float sinY = Mth.sin(yaw);
        float cosY = Mth.cos(yaw);
        float sinZ = Mth.sin(roll);
        float cosZ = Mth.cos(roll);
        float sinPitch = Mth.sin(pitch);
        float cosPitch = Mth.cos(pitch);

        float r00 = cosZ * cosY;
        float r01 = cosZ * sinY * sinX - sinZ * cosX;
        float r10 = cosPitch * sinZ * cosY + sinPitch * sinY;
        float r11 = cosPitch * (sinZ * sinY * sinX + cosZ * cosX)
                - sinPitch * cosY * sinX;
        float r20 = sinPitch * sinZ * cosY - cosPitch * sinY;
        float r21 = sinPitch * (sinZ * sinY * sinX + cosZ * cosX)
                + cosPitch * cosY * sinX;
        float r22 = sinPitch * (sinZ * sinY * cosX - cosZ * sinX)
                + cosPitch * cosY * cosX;

        float composedYaw = (float) Math.asin(Mth.clamp(-r20, -1.0f, 1.0f));
        float horizontalScale = (float) Math.sqrt(Math.max(0.0f, 1.0f - r20 * r20));

        float composedArmPitch;
        float composedRoll;
        if (horizontalScale > GIMBAL_EPSILON) {
            composedArmPitch = (float) Math.atan2(r21, r22);
            composedRoll = (float) Math.atan2(r10, r00);
        } else {
            composedArmPitch = 0.0f;
            composedRoll = (float) Math.atan2(-r01, r11);
        }

        return new Vec3f(composedArmPitch, composedYaw, composedRoll);
    }
}