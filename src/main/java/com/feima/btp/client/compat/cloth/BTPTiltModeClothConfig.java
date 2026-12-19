package com.feima.btp.client.compat.cloth;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.config.TiltTriggerMode;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.entries.EnumListEntry;
import net.minecraft.network.chat.Component;

import java.util.concurrent.atomic.AtomicReference;

public class BTPTiltModeClothConfig {
    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {
        ConfigCategory tiltMode = root.getOrCreateCategory(Component.translatable("config.btp.category.tilt_mode"));

        // 持有 enum entry 引用，后续 requirement 读 UI 实时值
        AtomicReference<EnumListEntry<TiltTriggerMode>> triggerModeRef = new AtomicReference<>();
        EnumListEntry<TiltTriggerMode> triggerModeEntry = entryBuilder.startEnumSelector(
                        Component.translatable("config.btp.tiltTriggerMode"),
                        TiltTriggerMode.class,
                        BTPConfig.TILT_TRIGGER_MODE.get())
                .setDefaultValue(TiltTriggerMode.DEFAULT)
                .setEnumNameProvider(e -> Component.translatable("config.btp.tiltTriggerMode." + e.name()))
                .setTooltip(Component.translatable("config.btp.tiltTriggerMode.desc"))
                .setSaveConsumer(BTPConfig.TILT_TRIGGER_MODE::set)
                .build();
        triggerModeRef.set(triggerModeEntry);
        tiltMode.addEntry(triggerModeEntry);

        tiltMode.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.enableHoldTilt"), BTPConfig.ENABLE_HOLD_TILT.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.enableHoldTilt.desc"))
                .setSaveConsumer(BTPConfig.ENABLE_HOLD_TILT::set).build());

        // interruptOnToggle 只在 DEFAULT 模式显示（实时读 enum 当前值）
        tiltMode.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.interruptOnToggle"), BTPConfig.INTERRUPT_ON_TOGGLE.get())
                .setDefaultValue(false).setTooltip(Component.translatable("config.btp.interruptOnToggle.desc"))
                .setRequirement(() -> {
                    EnumListEntry<TiltTriggerMode> ref = triggerModeRef.get();
                    return ref == null || ref.getValue() == TiltTriggerMode.DEFAULT;
                })
                .setSaveConsumer(BTPConfig.INTERRUPT_ON_TOGGLE::set).build());

        // showLongPressTiltMessages 只在 LONG_PRESS 模式显示
        tiltMode.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.showLongPressTiltMessages"), BTPConfig.SHOW_LONG_PRESS_TILT_MESSAGES.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.showLongPressTiltMessages.desc"))
                .setRequirement(() -> {
                    EnumListEntry<TiltTriggerMode> ref = triggerModeRef.get();
                    return ref == null || ref.getValue() == TiltTriggerMode.LONG_PRESS;
                })
                .setSaveConsumer(BTPConfig.SHOW_LONG_PRESS_TILT_MESSAGES::set).build());

        // longPressThreshold 只在 LONG_PRESS 模式显示
        tiltMode.addEntry(entryBuilder.startIntField(Component.translatable("config.btp.longPressThreshold"), BTPConfig.LONG_PRESS_THRESHOLD.get())
                .setMin(50).setMax(2000).setDefaultValue(200).setTooltip(Component.translatable("config.btp.longPressThreshold.desc"))
                .setRequirement(() -> {
                    EnumListEntry<TiltTriggerMode> ref = triggerModeRef.get();
                    return ref == null || ref.getValue() == TiltTriggerMode.LONG_PRESS;
                })
                .setSaveConsumer(BTPConfig.LONG_PRESS_THRESHOLD::set).build());
    }
}