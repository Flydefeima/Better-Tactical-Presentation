package com.feima.btp.mixin;

import com.feima.btp.client.tilt.TiltController;
import com.feima.btp.client.tilt.ZoomStageTiltMode;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.ZoomKey;
import com.tacz.guns.network.message.ClientMessagePlayerZoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ZoomKey.class, remap = false)
public class ZoomKeyMixin {

    @Inject(method = "onZoomPress", at = @At("HEAD"),
            cancellable = true, remap = false)
    private static void btp$interceptZoomKey(CallbackInfoReturnable<Boolean> cir) {
        if (btp$handleZoom()) {
            cir.setReturnValue(true);
        }
    }

    private static boolean btp$handleZoom() {
        if (TiltController.tryHandleZoomAsTilt()) {
            return true;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return false;

        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return false;
        if (!IGun.mainHandHoldGun(player)) return false;

        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean wasAim = op.isAim();
        boolean willProxySend = !wasAim && BTPConfig.enableZoomWithoutAim;
        boolean willSendZoom = wasAim || willProxySend;

        if (willSendZoom) {
            ZoomStageTiltMode.showNextZoomHint(player);
        }

        if (willProxySend) {
            // ClientMessagePlayerZoom 的构造器私有，TaCZ 提供了公有 INSTANCE 单例
            PacketDistributor.sendToServer(ClientMessagePlayerZoom.INSTANCE);
            return true;
        }

        return false;
    }
}