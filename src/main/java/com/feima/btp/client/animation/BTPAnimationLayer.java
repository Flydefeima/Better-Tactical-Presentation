package com.feima.btp.client.animation;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

/**
 * BTP 专用动画层。
 * 修复 #10：加入 suppressTransforms 双保险，避免第一人称渲染时干扰 vanilla。
 */
public class BTPAnimationLayer extends ModifierLayer<IAnimation> {
    private static final int MAX_FADES = 8;

    private final AdjustmentModifier[] adjustmentModifiers;
    private final BooleanSupplier suppressTransforms;

    public BTPAnimationLayer(@Nullable IAnimation initialAnimation,
                             AdjustmentModifier... adjustmentModifiers) {
        super();
        this.adjustmentModifiers = adjustmentModifiers == null
                ? new AdjustmentModifier[0]
                : adjustmentModifiers.clone();
        for (AdjustmentModifier modifier : this.adjustmentModifiers) {
            modifier.setAnim(IdentityAnimation.INSTANCE);
        }
        this.suppressTransforms = () -> Minecraft.getInstance().options.getCameraType().isFirstPerson();
        super.setAnimation(initialAnimation);
    }

    @Override
    public @NotNull Vec3f get3DTransform(@NotNull String partName,
                                         @NotNull TransformType type,
                                         float tickDelta,
                                         @NotNull Vec3f value0) {
        if (suppressTransforms.getAsBoolean()) {
            return value0;
        }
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