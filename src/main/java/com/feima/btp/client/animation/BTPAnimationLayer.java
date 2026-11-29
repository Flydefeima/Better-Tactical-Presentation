package com.feima.btp.client.animation;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.util.Vec3f;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BTP 专用动画层。
 *
 * <p>Player Animator 1.0.2-rc1+1.20 没有 IModifier 类型，也不支持通过
 * ModifierLayer 的构造函数传入这类 modifier。AdjustmentModifier 本身是
 * 一个动画变换包装器，因此这里在基础动画层完成变换后，显式串联这些调整器。
 * 这样 getAnimation() 仍然返回真正的基础动画，不会破坏 BTP 对动画实例的判断。
 *
 * <p>另外保留两处保护：
 * <ul>
 *   <li><b>MAX_FADES 限制</b>：避免 replaceAnimationWithFade 累积过多淡入淡出层。</li>
 *   <li><b>FirstPersonMode.DISABLED</b>：BTP 据枪动画只应在第三人称生效。</li>
 * </ul>
 */
public class BTPAnimationLayer extends ModifierLayer<IAnimation> {
    private static final int MAX_FADES = 8;

    private final AdjustmentModifier[] adjustmentModifiers;

    public BTPAnimationLayer(@Nullable IAnimation initialAnimation,
                             AdjustmentModifier... adjustmentModifiers) {
        super();
        this.adjustmentModifiers = adjustmentModifiers == null
                ? new AdjustmentModifier[0]
                : adjustmentModifiers.clone();
        for (AdjustmentModifier modifier : this.adjustmentModifiers) {
            // AdjustmentModifier 是 AnimationContainer；给它一个恒等子动画，
            // 让其在接收上游 value0 后只叠加自身调整，不依赖空动画状态。
            modifier.setAnim(IdentityAnimation.INSTANCE);
        }
        super.setAnimation(initialAnimation);
    }

    @Override
    public @NotNull Vec3f get3DTransform(@NotNull String partName,
                                         @NotNull TransformType type,
                                         float tickDelta,
                                         @NotNull Vec3f value0) {
        Vec3f result = super.get3DTransform(partName, type, tickDelta, value0);
        for (AdjustmentModifier modifier : adjustmentModifiers) {
            result = modifier.get3DTransform(partName, type, tickDelta, result);
        }
        return result;
    }

    @Override
    public void replaceAnimationWithFade(@NotNull AbstractFadeModifier fade,
                                         @Nullable IAnimation animation,
                                         boolean fadeFromNothing) {
        if (getAnimation() == animation) {
            return;
        }
        while (size() >= MAX_FADES) {
            removeModifier(0);
        }
        super.replaceAnimationWithFade(fade, animation, fadeFromNothing);
    }

    @Override
    public @NotNull FirstPersonMode getFirstPersonMode(float tickDelta) {
        return FirstPersonMode.DISABLED;
    }
}
