package com.feima.btp.mixin;

import com.feima.btp.BTPMod;
import com.feima.btp.client.TiltStateManager;
import com.tacz.guns.api.client.other.ThirdPersonManager;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.animation.third.InnerThirdPersonManager;
import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 未安装 PlayerAnimator 时的据枪第三人称回退。
 *
 * <p>TaCZ 的 {@link InnerThirdPersonManager#playVanillaAnimation} 仅根据
 * {@code aimingProgress} 在「持枪」与「瞄准」两套简单姿势间切换。
 * BTP 的据枪（tilt）在未 ADS 时 aimingProgress 仍为 0，只会播 hold 姿势。
 *
 * <p>本 Mixin 在 <b>未安装 playeranimator</b> 且玩家处于据枪状态时，
 * 强制走 {@code animateGunAim}（进度取 max(真实瞄准进度, 1.0)），
 * 使第三人称能看到 TaCZ 自带的简单瞄准姿势。
 *
 * <p>已安装 PlayerAnimator 时本注入直接返回，完全交给 BTP 的 PA 动画层。
 */
@Mixin(value = InnerThirdPersonManager.class, remap = false)
public class InnerThirdPersonManagerMixin {

    @Inject(
            method = "playVanillaAnimation",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void btp$forceAimPoseWhenTiltingWithoutPA(
            LivingEntity entityIn,
            ModelPart rightArm,
            ModelPart leftArm,
            ModelPart body,
            ModelPart head,
            IGunOperator operator,
            GunDisplayInstance display,
            CallbackInfo ci
    ) {
        // 有 PlayerAnimator 时不介入，交给 BTP 自己的 PA 动画
        if (BTPMod.isPlayerAnimatorLoaded) {
            return;
        }
        if (!(entityIn instanceof Player player)) {
            return;
        }
        if (!TiltStateManager.isTilting(player)) {
            return;
        }

        String animation = display.getThirdPersonAnimation();
        float aimingProgress = operator.getSynAimingProgress();
        // 据枪但未 ADS 时 aimingProgress 为 0，强制用满瞄准姿势；
        // 已在 ADS 时保留真实进度（通常接近 1）
        if (aimingProgress <= 0f) {
            aimingProgress = 1.0f;
        }
        ThirdPersonManager.getAnimation(animation)
                .animateGunAim(entityIn, rightArm, leftArm, body, head, aimingProgress);
        ci.cancel();
    }
}