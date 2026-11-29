package com.feima.btp.mixin;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.network.TiltStateStorage;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 据枪时阻断疾跑。
 *
 * <p><b>类加载契约</b>：本 mixin 混入双端类 {@link LivingEntity}。为避免
 * 专用服务器在 {@code setSprinting} 调用时触发 {@code TiltController} 类加载
 * （该类引用 {@code Minecraft} 等客户端类），本 mixin 改用双端安全的
 * {@link TiltStateStorage}，并通过 {@link FMLEnvironment#dist} 判断是否客户端
 * ——{@code BTPConfig.breakSprint} 是 CLIENT 配置，专用服务器不读玩家设置。
 *
 * <p><b>本地玩家范围约束</b>：vanilla 的 {@code LivingEntity.setSprinting}
 * 在客户端收到 {@code ClientboundSetEntityDataPacket} 时也会被调用于远程玩家。
 * 如果不对本地玩家做过滤，客户端会 cancel 掉远程玩家的 sprint 状态更新——
 * 服务端认为他在 sprint，客户端看到他站着，C/S 视觉撕裂。因此本 mixin
 * 只对 {@link LocalPlayer} 生效。远程玩家的据枪状态通过
 * {@code ClientboundTiltPacket} 同步，其表现完全由动画层驱动，不需要
 * 干预 sprint 同步。
 *
 * <p><b>为什么服务端不做阻断</b>：客户端阻断 sprint 后不会向服务端发
 * {@code START_SPRINTING} 包，服务端因此也不会进入 sprint。两端状态天然一致。
 */
@Mixin(LivingEntity.class)
public class SprintBlockMixin {

    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void btp$blockSprintWhileTilting(boolean sprinting, CallbackInfo ci) {
        if (!sprinting) return;
        if (!FMLEnvironment.dist.isClient()) return;
        if (!BTPConfig.breakSprint) return;

        LivingEntity self = (LivingEntity) (Object) this;
        // 只对本地玩家生效——远程玩家的 sprint 状态由服务端权威，客户端不应 cancel
        if (!(self instanceof LocalPlayer)) return;
        if (TiltStateStorage.getTiltState(self.getUUID())) {
            ci.cancel();
        }
    }
}