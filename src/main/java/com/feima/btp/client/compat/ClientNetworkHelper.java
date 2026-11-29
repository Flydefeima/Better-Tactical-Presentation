package com.feima.btp.client.compat;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ClientNetworkHelper {
    private ClientNetworkHelper() {}

    /**
     * 检查当前连接的服务端是否也装了 BTP。
     *
     * <p>NeoForge 21.1 用登录阶段的 payload 协商取代显式 channel。
     * 此处始终返回 true：{@code PacketDistributor.sendToServer} 对未声明的
     * payload 只会记 warn，不会崩溃。若要更精确的控制，可参考
     * {@code PayloadRegistrar} 的 payload 协商 API。
     */
    public static boolean isServerPresent() {
        var listener = Minecraft.getInstance().getConnection();
        if (listener == null) return false;
        var connection = listener.getConnection();
        return connection != null;
    }
}