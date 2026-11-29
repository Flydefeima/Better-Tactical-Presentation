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
 *
 * <p><b>职责</b>：
 * <ul>
 *   <li><b>登出清理</b>：{@link PlayerEvent.PlayerLoggedOutEvent} 时清
 *       {@link TiltStateStorage} 中该 UUID 的残留条目。{@code REMOTE_TILT_STATES}
 *       / {@code SPREAD_MULTIPLIERS} 是进程级 ConcurrentHashMap，玩家离开后不清理
 *       会持续累积——大型多人服上这是真实的资源泄漏。</li>
 *   <li><b>StartTracking 补发</b>：{@link PlayerEvent.StartTracking} 时如果被追踪
 *       的玩家正处于据枪状态，向观察者补发 {@link ClientboundTiltPacket}。
 *       否则「A 长期据枪，B 后进入视野」的场景下，B 收不到 A 的状态包，
 *       在 B 视角 A 没有据枪动画，直到 A 退出重进据枪。</li>
 * </ul>
 *
 * <p><b>与客户端清理的关系</b>：
 * <ul>
 *   <li>本类监听服务端事件（玩家登出 / 开始追踪）</li>
 *   <li>客户端 {@code BTPEventHandler.onEntityLeaveLevel} 监听
 *       {@code EntityLeaveLevelEvent}，清理客户端进程的 {@link TiltStateStorage}
 *       和 {@link com.feima.btp.client.animation.BTPAnimator#clearRemoteKind}</li>
 * </ul>
 * 两者互补：服务端管服务端进程内的状态，客户端管客户端进程内的缓存。
 */
@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ServerEventHandler {

    private ServerEventHandler() {}

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() == null) return;
        TiltStateStorage.clearPlayer(event.getEntity().getUUID());
    }

    /**
     * 玩家 A 开始被玩家 B 追踪时补发 A 的据枪状态。
     *
     * <p>这是 BTP 唯一的「首次进入视野时同步状态」机制。如果 A 的据枪状态
     * 在 B 首次看到 A 之前就是 true，{@code ServerboundTiltPacket} 已经发过，
     * 但那时 B 还没追踪 A——{@code PacketDistributor.TRACKING_ENTITY} 不会
     * 发给尚未追踪的客户端。本方法在追踪建立的瞬间补发。
     *
     * <p>只补发 {@code tilting = true} 的状态。{@code false} 是默认值，
     * 客户端 {@code TiltStateStorage.getTiltState} 对未记录 UUID 返回 false，
     * 无需补发。
     */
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