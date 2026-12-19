package com.feima.btp.network;

import com.feima.btp.BTPLog;
import com.tacz.guns.api.TimelessAPI;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ServerboundGunTiltDisabledPacket {
    private final boolean disabled;
    private final String gunShortId;
    private final ResourceLocation gunId;
    private final boolean kind;

    public ServerboundGunTiltDisabledPacket(boolean disabled, String gunShortId,
                                             ResourceLocation gunId, boolean kind) {
        this.disabled = disabled;
        this.gunShortId = gunShortId;
        this.gunId = gunId;
        this.kind = kind;
    }

    public static void encode(ServerboundGunTiltDisabledPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.disabled);
        buf.writeUtf(msg.gunShortId == null ? "" : msg.gunShortId);
        buf.writeResourceLocation(msg.gunId);
        buf.writeBoolean(msg.kind);
    }

    public static ServerboundGunTiltDisabledPacket decode(FriendlyByteBuf buf) {
        boolean disabled = buf.readBoolean();
        String gunShortId = buf.readUtf();
        if (gunShortId.isEmpty()) gunShortId = null;
        return new ServerboundGunTiltDisabledPacket(
                disabled, gunShortId, buf.readResourceLocation(), buf.readBoolean());
    }

    public static void handle(ServerboundGunTiltDisabledPacket msg,
                              Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender == null) return;

            // 修复 #17：校验 gunId 是否真实存在于 TaCZ 中，防止客户端写入幽灵数据
            if (msg.gunId != null && TimelessAPI.getCommonGunIndex(msg.gunId).isEmpty()) {
                BTPLog.LOGGER.warn("Rejecting invalid gun ID packet: {}", msg.gunId);
                return;
            }

            if (msg.disabled) {
                if (msg.kind) {
                    GunTiltDisabledStorage.disableKind(sender.getUUID(), msg.gunId);
                } else {
                    GunTiltDisabledStorage.disableId(sender.getUUID(), msg.gunShortId, msg.gunId);
                }
            } else {
                if (msg.kind) {
                    GunTiltDisabledStorage.removeKind(sender.getUUID(), msg.gunId);
                } else {
                    GunTiltDisabledStorage.removeId(sender.getUUID(), msg.gunShortId);
                }
            }
            NetworkHandler.broadcastGunTiltDisabledSnapshot(sender);
        });
        context.setPacketHandled(true);
    }
}