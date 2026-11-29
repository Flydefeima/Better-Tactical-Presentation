package com.feima.btp;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.config.BTPHudConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * BTP 主入口。
 *
 * <p><b>临时移除的可选兼容</b>（后续版本再补）：
 * <ul>
 *   <li>PlayerAnimator：第三人称据枪动画（BTPAnimator / LoopUpperMixin 等）</li>
 *   <li>Cloth Config：Mods 菜单里的配置界面（BTPMenuIntegration 等）</li>
 * </ul>
 * 当前版本仅保留核心据枪逻辑与网络 / 配置项定义，配置通过手改 toml 调整。
 *
 * <p><b>注意</b>：{@link com.feima.btp.network.NetworkHandler} 通过
 * {@code @EventBusSubscriber(bus = Bus.MOD)} 自动注册到 MOD 总线，本类
 * <b>不应</b>再通过 {@code modEventBus.addListener(NetworkHandler::register)}
 * 手动注册——那会导致 {@code RegisterPayloadHandlersEvent} 处理两次，
 * 第二次注册同类型 payload 时抛
 * {@code UnsupportedOperationException: Cannot register payload ... as it is already registered}。
 */
@Mod(BTPMod.MOD_ID)
public class BTPMod {
    public static final String MOD_ID = "btp";

    public BTPMod(ModContainer modContainer) {
        if (FMLEnvironment.dist.isClient()) {
            modContainer.registerConfig(ModConfig.Type.CLIENT, BTPConfig.SPEC, "btp-client.toml");
            modContainer.registerConfig(ModConfig.Type.CLIENT, BTPHudConfig.SPEC, "btp-hud.toml");
        }
    }
}