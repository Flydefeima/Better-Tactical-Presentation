package com.feima.btp.mixin;

import com.feima.btp.client.tilt.TiltController;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 接管 TaCZ 的蹲姿斜握（shouldSlide）。
 * 修复 #4：加入旁观者保护。
 */
@Mixin(value = GunAnimationStateContext.class, remap = false)
public class GunStateMixin {

    @Shadow
    private GunData gunData;

    @Inject(
            method = "shouldSlide",
            at = @At("RETURN"),
            cancellable = true,
            remap = false
    )
    private void btp$shouldSlide(CallbackInfoReturnable<Boolean> cir) {
        // 如果当前相机实体不是本地玩家，说明在旁观，直接放弃接管
        if (Minecraft.getInstance().cameraEntity != Minecraft.getInstance().player) {
            return;
        }

        boolean tilting = TiltController.isTilting();
        boolean effectiveCanSlide = BTPConfig.forceTiltOnAllGuns
                || (gunData != null && gunData.canSlide());

        if (BTPConfig.disableVanillaCrouchTilt) {
            cir.setReturnValue(tilting && effectiveCanSlide);
        } else if (!cir.getReturnValue() && tilting && effectiveCanSlide) {
            cir.setReturnValue(true);
        }
    }
}