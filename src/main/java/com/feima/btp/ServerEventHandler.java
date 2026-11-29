package com.feima.btp;

import com.feima.btp.network.ClientboundTiltPacket;
import com.feima.btp.network.TiltStateStorage;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = BTPMod.MOD_ID)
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

        PacketDistributor.sendToPlayer(observer,
                new ClientboundTiltPacket(target.getUUID(), true));
    }
}