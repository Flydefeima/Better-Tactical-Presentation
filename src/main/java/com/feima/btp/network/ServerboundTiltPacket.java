package com.feima.btp.network;

import com.feima.btp.BTPLog;
import com.feima.btp.BTPMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端 → 服务端：同步玩家据枪状态 + 当前据枪散布倍率。
 *
 * <p>倍率只在进入/退出据枪时发送（{@code TiltController.enterTilt/exitTilt} 触发），
 * 设计意图与 1.20.1 版一致。
 */
public class ServerboundTiltPacket implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ServerboundTiltPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(BTPMod.MOD_ID, "tilt_state_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundTiltPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, msg) -> {
                        buf.writeBoolean(msg.tilting);
                        buf.writeFloat(msg.spreadMultiplier);
                    },
                    buf -> new ServerboundTiltPacket(buf.readBoolean(), buf.readFloat()));

    private final boolean tilting;
    private final float spreadMultiplier;

    public ServerboundTiltPacket(boolean tilting, float spreadMultiplier) {
        this.tilting = tilting;
        this.spreadMultiplier = spreadMultiplier;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerboundTiltPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sender)) {
                BTPLog.LOGGER.warn("Received tilt packet from non-server-player context");
                return;
            }
            TiltStateStorage.setTiltState(sender.getUUID(), msg.tilting);
            TiltStateStorage.setSpreadMultiplier(sender.getUUID(), msg.spreadMultiplier);

            // 只广播给追踪该玩家的其他客户端；发送者自身的 tilt 状态
            // 由客户端 TiltController 直接维护（并写入本地 TiltStateStorage）。
            // 等价于旧 PacketDistributor.TRACKING_ENTITY
            PacketDistributor.sendToPlayersTrackingEntity(
                    sender,
                    new ClientboundTiltPacket(sender.getUUID(), msg.tilting));
        });
    }
}
