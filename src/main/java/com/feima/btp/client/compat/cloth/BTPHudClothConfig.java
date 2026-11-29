package com.feima.btp.client.compat.cloth;

import com.feima.btp.config.BTPHudConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class BTPHudClothConfig {
    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory hud = root.getOrCreateCategory(Component.translatable("config.btp.category.hud"));

        hud.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.hud.enableZoomHint"), BTPHudConfig.ENABLE_ZOOM_HINT_HUD.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.hud.enableZoomHint.desc"))
                .setSaveConsumer(BTPHudConfig.ENABLE_ZOOM_HINT_HUD::set).build());

        hud.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.hud.xPosition"), BTPHudConfig.ZOOM_HINT_X_POSITION.get())
                .setMin(0.0).setMax(1.0).setDefaultValue(0.5).setTooltip(Component.translatable("config.btp.hud.xPosition.desc"))
                .setSaveConsumer(BTPHudConfig.ZOOM_HINT_X_POSITION::set).build());

        hud.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.hud.yPosition"), BTPHudConfig.ZOOM_HINT_Y_POSITION.get())
                .setMin(0.0).setMax(1.0).setDefaultValue(0.2).setTooltip(Component.translatable("config.btp.hud.yPosition.desc"))
                .setSaveConsumer(BTPHudConfig.ZOOM_HINT_Y_POSITION::set).build());

        hud.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.hud.textScale"), BTPHudConfig.ZOOM_HINT_TEXT_SCALE.get())
                .setMin(0.1).setMax(2.0).setDefaultValue(0.75).setTooltip(Component.translatable("config.btp.hud.textScale.desc"))
                .setSaveConsumer(BTPHudConfig.ZOOM_HINT_TEXT_SCALE::set).build());

        hud.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.hud.bgScale"), BTPHudConfig.ZOOM_HINT_BG_SCALE.get())
                .setMin(0.5).setMax(3.0).setDefaultValue(1.0).setTooltip(Component.translatable("config.btp.hud.bgScale.desc"))
                .setSaveConsumer(BTPHudConfig.ZOOM_HINT_BG_SCALE::set).build());

        hud.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.hud.bgAlpha"), BTPHudConfig.ZOOM_HINT_BG_ALPHA.get())
                .setMin(0.0).setMax(1.0).setDefaultValue(0.8).setTooltip(Component.translatable("config.btp.hud.bgAlpha.desc"))
                .setSaveConsumer(BTPHudConfig.ZOOM_HINT_BG_ALPHA::set).build());

        hud.addEntry(entryBuilder.startIntField(Component.translatable("config.btp.hud.duration"), BTPHudConfig.ZOOM_HINT_DURATION.get())
                .setMin(10).setMax(200).setDefaultValue(40).setTooltip(Component.translatable("config.btp.hud.duration.desc"))
                .setSaveConsumer(BTPHudConfig.ZOOM_HINT_DURATION::set).build());
    }
}