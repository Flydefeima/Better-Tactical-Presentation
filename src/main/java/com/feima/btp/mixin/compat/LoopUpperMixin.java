package com.feima.btp.mixin.compat;

import com.feima.btp.BTPMod;
import com.feima.btp.client.TiltStateManager;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.compat.playeranimator.animation.AnimationManager;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 据枪时屏蔽 TaCZ 的上半身 loop 动画。
 * 修复：移除了仅限本地玩家的限制，使用 TiltStateManager 统一判断本地和远程，
 * 彻底解决远程玩家 BTP 动画被 TaCZ 动画覆盖/冲突的问题。
 */
@Mixin(value = AnimationManager.class, remap = false)
public class LoopUpperMixin {

    @Inject(
            method = "playLoopUpperAnimation",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void btp$interceptLoopOnTiltFire(AbstractClientPlayer player,
                                                     GunDisplayInstance display,
                                                     float limbSwingAmount,
                                                     CallbackInfo ci) {
        if (!BTPMod.isPlayerAnimatorLoaded) return;
        if (!BTPConfig.enableThirdPersonTiltAnimation) return;

        // TiltStateManager 内部会同时处理本地玩家（查 TiltController）和远程玩家（查 TiltStateStorage）
        if (TiltStateManager.isTilting(player)) {
            ci.cancel();
        }
    }
}