package com.feima.btp;

import com.feima.btp.network.ClientboundTiltPacket;
import com.feima.btp.network.NetworkHandler;
import com.feima.btp.network.TiltStateStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * 服务端 / 单人游戏内置服务器的事件订阅。
 * 修复 #5：完全移除了容易误伤箱内物品的"短 ID 扫描清理"逻辑。
 */
@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ServerEventHandler {

    private ServerEventHandler() {}

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() == null) return;
        TiltStateStorage.clearPlayer(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof ServerPlayer target)) return;
        if (!(event.getEntity() instanceof ServerPlayer observer)) return;
        if (!TiltStateStorage.getTiltState(target.getUUID())) return;

        NetworkHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> observer),
                new ClientboundTiltPacket(target.getUUID(), true)
        );
    }
}