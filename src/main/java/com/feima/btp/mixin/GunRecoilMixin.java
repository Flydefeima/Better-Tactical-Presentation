package com.feima.btp.mixin;

import com.feima.btp.client.tilt.TiltController;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.resource.pojo.data.gun.GunRecoil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = GunRecoil.class, remap = false)
public class GunRecoilMixin {

    @ModifyVariable(method = "genPitchSplineFunction", at = @At("HEAD"),
            argsOnly = true, remap = false)
    private float btp$scalePitchRecoil(float modifier) {
        return btp$applyMultiplier(modifier);
    }

    @ModifyVariable(method = "genYawSplineFunction", at = @At("HEAD"),
            argsOnly = true, remap = false)
    private float btp$scaleYawRecoil(float modifier) {
        return btp$applyMultiplier(modifier);
    }

    private static float btp$applyMultiplier(float modifier) {
        if (!TiltController.isTilting()) {
            return modifier;
        }
        double mult = BTPConfig.tiltRecoilMultiplier;
        if (Math.abs(mult - 1.0) < 0.0001) {
            return modifier;
        }
        return (float) (modifier * mult);
    }
}