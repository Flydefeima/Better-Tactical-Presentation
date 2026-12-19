package com.feima.btp.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 服务端 → 客户端：某玩家完整的禁用据枪列表。
 *
 * <p>发给追踪目标玩家的所有观察者 + 目标玩家自己，使客户端能正确判断
 * "本地玩家自己能否据枪"和"远程玩家的蹲下据枪是否被禁用"。
 */
public class ClientboundGunTiltDisabledSnapshotPacket {
    private final UUID playerId;
    private final Map<String, ResourceLocation> ids;
    private final Set<ResourceLocation> kinds;

    public ClientboundGunTiltDisabledSnapshotPacket(UUID playerId,
                                                     Map<String, ResourceLocation> ids,
                                                     Set<ResourceLocation> kinds) {
        this.playerId = playerId;
        this.ids = ids;
        this.kinds = kinds;
    }

    public static ClientboundGunTiltDisabledSnapshotPacket of(UUID playerId) {
        return new ClientboundGunTiltDisabledSnapshotPacket(
                playerId,
                new HashMap<>(GunTiltDisabledStorage.getDisabledIds(playerId)),
                new HashSet<>(GunTiltDisabledStorage.getDisabledKinds(playerId)));
    }

    public static void encode(ClientboundGunTiltDisabledSnapshotPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.playerId);
        buf.writeVarInt(msg.ids.size());
        for (Map.Entry<String, ResourceLocation> e : msg.ids.entrySet()) {
            buf.writeUtf(e.getKey());
            buf.writeResourceLocation(e.getValue());
        }
        buf.writeVarInt(msg.kinds.size());
        for (ResourceLocation id : msg.kinds) {
            buf.writeResourceLocation(id);
        }
    }

    public static ClientboundGunTiltDisabledSnapshotPacket decode(FriendlyByteBuf buf) {
        UUID playerId = buf.readUUID();
        int idCount = buf.readVarInt();
        Map<String, ResourceLocation> ids = new HashMap<>(Math.max(1, idCount));
        for (int i = 0; i < idCount; i++) {
            ids.put(buf.readUtf(), buf.readResourceLocation());
        }
        int kindCount = buf.readVarInt();
        Set<ResourceLocation> kinds = new HashSet<>(Math.max(1, kindCount));
        for (int i = 0; i < kindCount; i++) {
            kinds.add(buf.readResourceLocation());
        }
        return new ClientboundGunTiltDisabledSnapshotPacket(playerId, ids, kinds);
    }

    public static void handle(ClientboundGunTiltDisabledSnapshotPacket msg,
                              Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() ->
                GunTiltDisabledStorage.replaceSnapshot(msg.playerId, msg.ids, msg.kinds));
        context.setPacketHandled(true);
    }
}
