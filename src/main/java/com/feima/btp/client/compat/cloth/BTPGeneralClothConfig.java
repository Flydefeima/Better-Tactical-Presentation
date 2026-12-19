package com.feima.btp.client.compat.cloth;

import com.feima.btp.config.BTPConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

public class BTPGeneralClothConfig {
    public static void init(ConfigBuilder root, ConfigEntryBuilder entryBuilder) {

        // ==========================================
        // 1. 常规设置
        // ==========================================
        ConfigCategory general = root.getOrCreateCategory(Component.translatable("config.btp.category.general"));

        general.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.disableVanillaCrouchTilt"), BTPConfig.DISABLE_VANILLA_CROUCH_TILT.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.disableVanillaCrouchTilt.desc"))
                .setSaveConsumer(BTPConfig.DISABLE_VANILLA_CROUCH_TILT::set).build());
        general.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.forceTiltOnAllGuns"), BTPConfig.FORCE_TILT_ON_ALL_GUNS.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.forceTiltOnAllGuns.desc"))
                .setSaveConsumer(BTPConfig.FORCE_TILT_ON_ALL_GUNS::set).build());
        general.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.breakSprint"), BTPConfig.BREAK_SPRINT.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.breakSprint.desc"))
                .setSaveConsumer(BTPConfig.BREAK_SPRINT::set).build());

        // ==========================================
        // 2. 战斗数值
        // ==========================================
        ConfigCategory combat = root.getOrCreateCategory(Component.translatable("config.btp.category.combat"));

        combat.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.tiltSpreadMultiplier"), BTPConfig.TILT_SPREAD_MULTIPLIER.get())
                .setMin(0.0).setMax(2.0).setDefaultValue(0.3).setTooltip(Component.translatable("config.btp.tiltSpreadMultiplier.desc"))
                .setSaveConsumer(BTPConfig.TILT_SPREAD_MULTIPLIER::set).build());
        combat.addEntry(entryBuilder.startDoubleField(Component.translatable("config.btp.tiltRecoilMultiplier"), BTPConfig.TILT_RECOIL_MULTIPLIER.get())
                .setMin(0.0).setMax(2.0).setDefaultValue(0.5).setTooltip(Component.translatable("config.btp.tiltRecoilMultiplier.desc"))
                .setSaveConsumer(BTPConfig.TILT_RECOIL_MULTIPLIER::set).build());

        // ==========================================
        // 3. 状态管理
        // ==========================================
        ConfigCategory state = root.getOrCreateCategory(Component.translatable("config.btp.category.state"));

        state.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.rememberTiltStatePerGun"), BTPConfig.REMEMBER_TILT_STATE_PER_GUN.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.rememberTiltStatePerGun.desc"))
                .setSaveConsumer(BTPConfig.REMEMBER_TILT_STATE_PER_GUN::set).build());

        state.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.toggleGunTiltDisableKind"), BTPConfig.TOGGLE_GUN_TILT_DISABLE_KIND.get())
                .setDefaultValue(false).setTooltip(Component.translatable("config.btp.toggleGunTiltDisableKind.desc"))
                .setSaveConsumer(BTPConfig.TOGGLE_GUN_TILT_DISABLE_KIND::set).build());

        // ==========================================
        // 4. 视觉与动画
        // ==========================================
        ConfigCategory visual = root.getOrCreateCategory(Component.translatable("config.btp.category.visual"));

        visual.addEntry(entryBuilder.startStrField(Component.translatable("config.btp.tacticalCrosshair"), BTPConfig.TACTICAL_CROSSHAIR.get())
                .setDefaultValue("DOT_1").setTooltip(Component.translatable("config.btp.tacticalCrosshair.desc"))
                .setSaveConsumer(BTPConfig.TACTICAL_CROSSHAIR::set).build());

        visual.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.enableThirdPersonTiltAnimation"), BTPConfig.ENABLE_THIRD_PERSON_TILT_ANIMATION.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.enableThirdPersonTiltAnimation.desc"))
                .setRequirement(() -> ModList.get().isLoaded("playeranimator"))
                .setSaveConsumer(BTPConfig.ENABLE_THIRD_PERSON_TILT_ANIMATION::set).build());

        visual.addEntry(entryBuilder.startIntField(Component.translatable("config.btp.tiltTransitionTimeMs"), BTPConfig.TILT_TRANSITION_TIME_MS.get())
                .setMin(0).setMax(1000).setDefaultValue(250).setTooltip(Component.translatable("config.btp.tiltTransitionTimeMs.desc"))
                .setSaveConsumer(BTPConfig.TILT_TRANSITION_TIME_MS::set).build());

        visual.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.compatTaczLabsCrosshair"), BTPConfig.COMPAT_TACZLABS_CROSSHAIR.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.compatTaczLabsCrosshair.desc"))
                .setRequirement(() -> ModList.get().isLoaded("taczlabs"))
                .setSaveConsumer(BTPConfig.COMPAT_TACZLABS_CROSSHAIR::set).build());

        visual.addEntry(entryBuilder.startBooleanToggle(Component.translatable("config.btp.enableZoomWithoutAim"), BTPConfig.ENABLE_ZOOM_WITHOUT_AIM.get())
                .setDefaultValue(true).setTooltip(Component.translatable("config.btp.enableZoomWithoutAim.desc"))
                .setSaveConsumer(BTPConfig.ENABLE_ZOOM_WITHOUT_AIM::set).build());
    }
}