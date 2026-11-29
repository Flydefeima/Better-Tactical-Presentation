package com.feima.btp.network;

import com.feima.btp.BTPMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public class ClientboundTiltPacket implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ClientboundTiltPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(BTPMod.MOD_ID, "tilt_state_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundTiltPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeUUID(msg.playerId);
                        buf.writeBoolean(msg.tilting);
                    },
                    buf -> new ClientboundTiltPacket(buf.readUUID(), buf.readBoolean()));

    private final UUID playerId;
    private final boolean tilting;

    public ClientboundTiltPacket(UUID playerId, boolean tilting) {
        this.playerId = playerId;
        this.tilting = tilting;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ClientboundTiltPacket msg, IPayloadContext ctx) {
        // 使用 TiltStateStorage 而非 TiltStateManager：
        // 后者引用 Minecraft / TiltToggleHandler，服务端加载会崩
        ctx.enqueueWork(() ->
                TiltStateStorage.setTiltState(msg.playerId, msg.tilting));
    }
}
