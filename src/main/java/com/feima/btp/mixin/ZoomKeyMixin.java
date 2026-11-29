package com.feima.btp.mixin;

import com.feima.btp.client.tilt.TiltController;
import com.feima.btp.client.tilt.ZoomStageTiltMode;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.ZoomKey;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ClientMessagePlayerZoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 拦截 TaCZ 的 V 键（及手柄 V）逻辑。
 *
 * <p><b>TaCZ 1.2.0 接口变更</b>：
 * <ul>
 *   <li>旧版（1.1.8）主入口：{@code doZoomLogic()}，返回 {@code void}</li>
 *   <li>新版（1.2.0）主入口：{@code onZoomPress()}，返回 {@code boolean}</li>
 * </ul>
 * 手柄入口 {@code onZoomControllerPress(boolean)} 内部调用 {@code onZoomPress()}，
 * 因此只拦截 {@code onZoomPress} 即可同时覆盖键盘与手柄两条路径。
 *
 * <p><b>TaCZ 的 aim 检查位置（重要）</b>：
 * TaCZ 的 V 键 aim 检查在<b>客户端</b> {@code ZoomKey.onZoomPress()}：
 * <pre>
 *   if (operator.isAim()) {
 *       NetworkHandler.CHANNEL.sendToServer(new ClientMessagePlayerZoom());
 *       return true;
 *   }
 *   return false;   // 非瞄准状态直接返回，不发包
 * </pre>
 * 而<b>服务端</b> {@code ClientMessagePlayerZoom.handle()} 直接调用
 * {@code IGunOperator.zoom()}，<b>不检查任何 aim 状态</b>。
 *
 * <p>因此 BTP 在非瞄准状态下代理发包时<b>不需要</b>临时设置 aim 状态
 * ——服务端 {@code zoom()} 不读 aim，客户端 FOV 变化也有一帧以上的延迟
 * （{@code aim_time} 默认 0.2s），临时 aim 对发包生效性无任何影响。
 * 移除临时 aim 后，V 键从「aim→zoom→aim 三次网络往返 + 两次 AimKey 状态
 * 扰动」简化为「单次 zoom 包」。
 *
 * <p><b>三个功能的模式范围</b>：
 * <ol>
 *   <li><b>不开镜切倍率</b>（{@code enableZoomWithoutAim}）：<b>所有触发模式</b>。
 *       非瞄准状态下按 V 时，BTP 直接代理发包，让 TaCZ 1.2.0 移除的功能重新可用。
 *       这条独立于 {@code tiltTriggerMode}。</li>
 *   <li><b>倍率提示</b>（{@code "2x"} / {@code "4x"} 等）：<b>所有触发模式</b>。
 *       只要本次 V 会实际发包（无论是玩家已瞄准让 TaCZ 发包，还是 BTP 代理发包），
 *       就显示切换到的倍率。其他模式下玩家看不到反馈、容易误以为 V 键没生效。</li>
 *   <li><b>据枪档</b>（"据枪"作为倍率循环的最后一档）：<b>仅 ZOOM_STAGE 模式</b>。
 *       这是 ZOOM_STAGE 独有的设计——其他模式没有"档位"概念，V 键只是
 *       普通的倍率切换。</li>
 * </ol>
 */
@Mixin(value = ZoomKey.class, remap = false)
public class ZoomKeyMixin {

    @Inject(method = "onZoomPress", at = @At("HEAD"),
            cancellable = true, remap = false)
    private static void btp$interceptZoomKey(CallbackInfoReturnable<Boolean> cir) {
        if (btp$handleZoom()) {
            cir.setReturnValue(true);
        }
    }

    /**
     * 统一处理 V 键。返回 true 表示本次 V 键已完全由 BTP 接管（应 cancel TaCZ 原逻辑）；
     * 返回 false 表示继续让 TaCZ 处理（BTP 可能已显示提示）。
     *
     * <p><b>执行顺序</b>：
     * <ol>
     *   <li>据枪档开/关（{@link TiltController#tryHandleZoomAsTilt}）——
     *       仅 ZOOM_STAGE 模式下可能返回 true；返回 true 时直接接管，
     *       走"战术据枪 开/关"或"回到第一档倍率"提示</li>
     *   <li>判断本次 V 是否会实际发包：
     *       <ul>
     *         <li>已瞄准 → TaCZ 原版会发包</li>
     *         <li>非瞄准 + {@code enableZoomWithoutAim} → BTP 代理发包</li>
     *       </ul></li>
     *   <li>若会发包 → <b>所有触发模式</b>下显示"下一档倍率"提示</li>
     *   <li>若走代理发包分支 → 直接发包并 cancel TaCZ 原逻辑
     *       （不需要临时 aim：服务端 zoom() 不检查 aim，见类注释）</li>
     *   <li>否则（已瞄准）→ 让 TaCZ 原版发包</li>
     * </ol>
     */
    private static boolean btp$handleZoom() {
        // 1. 据枪档（已含"战术据枪 开/关"或"回到第一档倍率"提示）
        //    仅 ZOOM_STAGE 模式下可能返回 true
        if (TiltController.tryHandleZoomAsTilt()) {
            return true;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return false;

        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return false;
        if (!IGun.mainHandHoldGun(player)) return false;

        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean wasAim = op.isAim();
        boolean willProxySend = !wasAim && BTPConfig.enableZoomWithoutAim;
        boolean willSendZoom = wasAim || willProxySend;

        // 2. 显示倍率提示——所有触发模式下生效
        //    条件 willSendZoom 确保只在本次 V 会实际发包时显示，
        //    避免 enableZoomWithoutAim=false 且未瞄准时显示"未生效"的提示
        if (willSendZoom) {
            ZoomStageTiltMode.showNextZoomHint(player);
        }

        // 3. 非瞄准状态下 BTP 代理发包（恢复 TaCZ 1.2.0 移除的"不开镜切倍率"）
        //    不需要临时 aim(true)→发包→aim(false)：
        //    - 服务端 ClientMessagePlayerZoom.handle → zoom() 不检查 aim
        //    - 客户端 FOV 的 aim 进度有一帧以上延迟（aim_time 默认 0.2s），
        //      临时 aim 一帧内对 FOV 无可见影响
        if (willProxySend) {
            NetworkHandler.CHANNEL.sendToServer(new ClientMessagePlayerZoom());
            return true;
        }

        // 4. 已瞄准 → 让 TaCZ 原版发包，BTP 已在第 2 步显示提示
        return false;
    }
}