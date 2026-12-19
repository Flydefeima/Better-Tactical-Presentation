package com.feima.btp.network;

import com.feima.btp.BTPLog;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public class ServerboundTiltPacket {
    private final boolean tilting;
    private final float spreadMultiplier;

    public ServerboundTiltPacket(boolean tilting, float spreadMultiplier) {
        this.tilting = tilting;
        this.spreadMultiplier = spreadMultiplier;
    }

    public static void encode(ServerboundTiltPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.tilting);
        buf.writeFloat(msg.spreadMultiplier);
    }

    public static ServerboundTiltPacket decode(FriendlyByteBuf buf) {
        return new ServerboundTiltPacket(buf.readBoolean(), buf.readFloat());
    }

    public static void handle(ServerboundTiltPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender == null) {
                BTPLog.LOGGER.warn("Received tilt packet from null sender");
                return;
            }
            // 修复 #6：限流与防广播风暴，状态未变不广播
            boolean oldState = TiltStateStorage.getTiltState(sender.getUUID());
            if (oldState == msg.tilting && Math.abs(TiltStateStorage.getSpreadMultiplier(sender.getUUID()) - msg.spreadMultiplier) < 0.001f) {
                return; // 状态与数值都未变，直接忽略
            }

            TiltStateStorage.setTiltState(sender.getUUID(), msg.tilting);
            TiltStateStorage.setSpreadMultiplier(sender.getUUID(), msg.spreadMultiplier);

            NetworkHandler.CHANNEL.send(
                    PacketDistributor.TRACKING_ENTITY.with(() -> sender),
                    new ClientboundTiltPacket(sender.getUUID(), msg.tilting)
            );
        });
        context.setPacketHandled(true);
    }
}