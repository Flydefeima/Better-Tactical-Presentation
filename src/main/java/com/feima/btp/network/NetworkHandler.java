package com.feima.btp.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import static com.feima.btp.BTPMod.MOD_ID;

/**
 * 双端通用的网络通道注册（NeoForge 1.21.1 payload 体系）。
 *
 * <p>NeoForge 21.1 把 {@code IPayloadRegistrar} 更名为 {@code PayloadRegistrar}，
 * 方法签名保持一致。
 */
@EventBusSubscriber(modid = MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class NetworkHandler {

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(ServerboundTiltPacket.TYPE,
                ServerboundTiltPacket.STREAM_CODEC, ServerboundTiltPacket::handle);
        registrar.playToClient(ClientboundTiltPacket.TYPE,
                ClientboundTiltPacket.STREAM_CODEC, ClientboundTiltPacket::handle);
    }

    private NetworkHandler() {}
}