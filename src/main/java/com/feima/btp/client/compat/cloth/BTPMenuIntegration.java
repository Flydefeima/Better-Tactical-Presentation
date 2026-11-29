package com.feima.btp.client.compat.cloth;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.config.BTPHudConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;

import javax.annotation.Nullable;

/**
 * 配置界面主入口，结构对齐 TaCZ 的 {@code MenuIntegration}。
 */
public class BTPMenuIntegration {

    public static ConfigBuilder getConfigBuilder() {
        ConfigBuilder root = ConfigBuilder.create()
                .setTitle(Component.translatable("config.btp.title"))
                .setSavingRunnable(() -> {
                    BTPConfig.SPEC.save();
                    BTPConfig.reload();
                    BTPHudConfig.SPEC.save();
                    BTPHudConfig.reload();
                });
        root.setGlobalized(true);
        root.setGlobalizedExpanded(false);
        ConfigEntryBuilder entryBuilder = root.entryBuilder();

        BTPGeneralClothConfig.init(root, entryBuilder);
        BTPTiltModeClothConfig.init(root, entryBuilder);
        BTPHudClothConfig.init(root, entryBuilder);

        return root;
    }

    public static void registerModsPage() {
        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((client, parent) -> {
                    if (ModList.get().isLoaded("cloth_config")) {
                        return getConfigScreen(parent);
                    }
                    return new BTPMissingClothConfigScreen(parent);
                })
        );
    }

    public static Screen getConfigScreen(@Nullable Screen parent) {
        return BTPMenuIntegration.getConfigBuilder().setParentScreen(parent).build();
    }
}