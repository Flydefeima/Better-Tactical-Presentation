package com.feima.btp.network;

import com.feima.btp.BTPMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkHandler {
    private static final String PROTOCOL_VERSION = "1.0";
    private static final String PROTOCOL_MAJOR_PREFIX = "1.";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(BTPMod.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(NetworkHandler::isVersionCompatible)
            .serverAcceptedVersions(NetworkHandler::isVersionCompatible)
            .simpleChannel();

    private static int id = 0;
    private static boolean registered = false;

    private static boolean isVersionCompatible(String remote) {
        return remote != null && remote.startsWith(PROTOCOL_MAJOR_PREFIX);
    }

    public static void register() {
        if (registered) return;
        registered = true;
        CHANNEL.registerMessage(id++, ServerboundTiltPacket.class,
                ServerboundTiltPacket::encode, ServerboundTiltPacket::decode, ServerboundTiltPacket::handle);
        CHANNEL.registerMessage(id++, ClientboundTiltPacket.class,
                ClientboundTiltPacket::encode, ClientboundTiltPacket::decode, ClientboundTiltPacket::handle);
        CHANNEL.registerMessage(id++, ServerboundGunTiltDisabledPacket.class,
                ServerboundGunTiltDisabledPacket::encode, ServerboundGunTiltDisabledPacket::decode,
                ServerboundGunTiltDisabledPacket::handle);
        CHANNEL.registerMessage(id++, ClientboundGunTiltDisabledSnapshotPacket.class,
                ClientboundGunTiltDisabledSnapshotPacket::encode,
                ClientboundGunTiltDisabledSnapshotPacket::decode,
                ClientboundGunTiltDisabledSnapshotPacket::handle);
    }

    /** 把某玩家的禁用据枪快照广播给追踪他的所有客户端 + 他本人。 */
    public static void broadcastGunTiltDisabledSnapshot(ServerPlayer player) {
        ClientboundGunTiltDisabledSnapshotPacket snapshot =
                ClientboundGunTiltDisabledSnapshotPacket.of(player.getUUID());
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), snapshot);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), snapshot);
    }
}