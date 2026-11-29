package com.feima.btp.mixin;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.network.TiltStateStorage;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class SprintBlockMixin {

    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void btp$blockSprintWhileTilting(boolean sprinting, CallbackInfo ci) {
        if (!sprinting) return;
        if (!FMLEnvironment.dist.isClient()) return;
        if (!BTPConfig.breakSprint) return;

        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof LocalPlayer)) return;
        if (TiltStateStorage.getTiltState(self.getUUID())) {
            ci.cancel();
        }
    }
}