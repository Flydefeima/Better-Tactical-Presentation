package com.feima.btp.mixin;

import com.feima.btp.BTPMod;
import com.feima.btp.client.TiltStateManager;
import com.tacz.guns.api.client.other.ThirdPersonManager;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.animation.third.InnerThirdPersonManager;
import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 修复 #2：移除过宽的 isPlayerAnimatorLoaded 检查，让没有 PA 动画的枪也能享受平滑过渡。
 * 同时修复 #4：旁观时直接返回，防止串状态。
 */
@Mixin(value = InnerThirdPersonManager.class, remap = false)
public class InnerThirdPersonManagerMixin {

    private static final Map<Player, Float> BTP$TILT_PROGRESS = new WeakHashMap<>();
    private static final float BTP$TRANSITION_SECONDS = 0.2f;

    @Inject(
            method = "playVanillaAnimation",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void btp$smoothTiltAimPose(
            LivingEntity entityIn,
            ModelPart rightArm,
            ModelPart leftArm,
            ModelPart body,
            ModelPart head,
            IGunOperator operator,
            GunDisplayInstance display,
            CallbackInfo ci
    ) {
        // 修复 #4：如果是旁观者看别人，直接走原版逻辑
        Minecraft mc = Minecraft.getInstance();
        if (mc.cameraEntity != mc.player) {
            return;
        }
        if (!(entityIn instanceof Player player)) {
            return;
        }

        float aimingProgress = operator.getSynAimingProgress();
        float tiltProgress = btp$updateTiltProgress(player);
        float progress = Math.max(aimingProgress, tiltProgress);
        if (progress <= 0f) {
            return;
        }

        ThirdPersonManager.getAnimation(display.getThirdPersonAnimation())
                .animateGunAim(entityIn, rightArm, leftArm, body, head, progress);
        ci.cancel();
    }

    private static float btp$updateTiltProgress(Player player) {
        float deltaSeconds = Minecraft.getInstance().getDeltaFrameTime();
        if (deltaSeconds > 0.1f) {
            deltaSeconds = 0.1f;
        }
        float step = deltaSeconds / BTP$TRANSITION_SECONDS;

        float target = TiltStateManager.isTilting(player) ? 1.0f : 0.0f;
        float current = BTP$TILT_PROGRESS.getOrDefault(player, 0.0f);
        if (current < target) {
            current = Math.min(target, current + step);
        } else if (current > target) {
            current = Math.max(target, current - step);
        }

        if (current <= 0.0f) {
            BTP$TILT_PROGRESS.remove(player);
            return 0.0f;
        }
        BTP$TILT_PROGRESS.put(player, current);
        return current;
    }
}