package com.feima.btp.config;

import com.feima.btp.BTPMod;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class BTPConfig {
    public static final ForgeConfigSpec SPEC;

    // ===== General =====
    public static final ForgeConfigSpec.BooleanValue DISABLE_VANILLA_CROUCH_TILT;
    public static final ForgeConfigSpec.BooleanValue FORCE_TILT_ON_ALL_GUNS;
    public static final ForgeConfigSpec.BooleanValue BREAK_SPRINT;

    // ===== Combat =====
    public static final ForgeConfigSpec.DoubleValue TILT_SPREAD_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue TILT_RECOIL_MULTIPLIER;

    // ===== State =====
    public static final ForgeConfigSpec.BooleanValue REMEMBER_TILT_STATE_PER_GUN;
    public static final ForgeConfigSpec.BooleanValue TOGGLE_GUN_TILT_DISABLE_KIND;

    // ===== Visual =====
    public static final ForgeConfigSpec.ConfigValue<String> TACTICAL_CROSSHAIR;
    public static final ForgeConfigSpec.BooleanValue ENABLE_THIRD_PERSON_TILT_ANIMATION;
    public static final ForgeConfigSpec.IntValue TILT_TRANSITION_TIME_MS;
    public static final ForgeConfigSpec.BooleanValue COMPAT_TACZLABS_CROSSHAIR;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ZOOM_WITHOUT_AIM;

    // ===== Tilt Mode =====
    public static final ForgeConfigSpec.EnumValue<TiltTriggerMode> TILT_TRIGGER_MODE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_HOLD_TILT;
    public static final ForgeConfigSpec.BooleanValue INTERRUPT_ON_TOGGLE;
    public static final ForgeConfigSpec.BooleanValue SHOW_LONG_PRESS_TILT_MESSAGES;
    public static final ForgeConfigSpec.IntValue LONG_PRESS_THRESHOLD;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        // ============================================================
        // General
        // ============================================================
        builder.comment("General Settings", "常规设置").push("general");

        DISABLE_VANILLA_CROUCH_TILT = builder
                .comment("Disable TACZ vanilla crouch tilt.", "禁用 TaCZ 原版蹲下据枪。")
                .define("disableVanillaCrouchTilt", true);

        FORCE_TILT_ON_ALL_GUNS = builder
                .comment("Ignore the gun's can_slide flag.", "忽略枪械的 can_slide 属性，据枪时强制斜握。")
                .define("forceTiltOnAllGuns", true);

        BREAK_SPRINT = builder
                .comment("Force-disable sprint while tilting.", "据枪时强制禁止疾跑。")
                .define("breakSprint", true);

        builder.pop();

        // ============================================================
        // Combat
        // ============================================================
        builder.comment("Combat Modifiers", "战斗数值").push("combat");

        TILT_SPREAD_MULTIPLIER = builder
                .comment("Spread multiplier while tilting (0.0~2.0).", "据枪时的散布倍率（0.0~2.0）。")
                .defineInRange("tiltSpreadMultiplier", 0.3, 0.0, 2.0);

        TILT_RECOIL_MULTIPLIER = builder
                .comment("Recoil multiplier while tilting (0.0~2.0).", "据枪时的后坐力倍率（0.0~2.0）。")
                .defineInRange("tiltRecoilMultiplier", 0.5, 0.0, 2.0);

        builder.pop();

        // ============================================================
        // State Management
        // ============================================================
        builder.comment("State Management", "状态管理").push("state");

        REMEMBER_TILT_STATE_PER_GUN = builder
                .comment("Remember tilt/aim state for each specific gun.",
                         "记忆每把枪械的据枪/瞄准状态。")
                .define("rememberTiltStatePerGun", true);

        TOGGLE_GUN_TILT_DISABLE_KIND = builder
                .comment("Toggle tilt-disable by gun type instead of individual gun UUID.",
                         "开启后，禁用键按枪械类型切换；关闭时仅切换当前枪械实例（UUID）。")
                .define("toggleGunTiltDisableKind", false);

        builder.pop();

        // ============================================================
        // Visuals
        // ============================================================
        builder.comment("Visuals & Animations", "视觉与动画").push("visual");

        TACTICAL_CROSSHAIR = builder
                .comment("Crosshair type while tilting.", "据枪时的准星类型（如 DOT_1）。")
                .define("tacticalCrosshair", "DOT_1");

        ENABLE_THIRD_PERSON_TILT_ANIMATION = builder
                .comment("Play third-person tilt animation.", "播放第三人称据枪动画。")
                .define("enableThirdPersonTiltAnimation", true);

        TILT_TRANSITION_TIME_MS = builder
                .comment("Tilt fade-in/out time in ms.", "据枪淡入/淡出时长（毫秒）。")
                .defineInRange("tiltTransitionTimeMs", 250, 0, 1000);

        COMPAT_TACZLABS_CROSSHAIR = builder
                .comment("Auto-hide TaCZ:Labs crosshair.", "据枪时自动隐藏 TaCZ:Labs 准星。")
                .define("compatTaczLabsCrosshair", true);

        ENABLE_ZOOM_WITHOUT_AIM = builder
                .comment("Allow TaCZ zoom switch (V key) while not aiming.", "允许不开镜时切换倍率（V 键）。")
                .define("enableZoomWithoutAim", true);

        builder.pop();

        // ============================================================
        // Tilt Mode
        // ============================================================
        builder.comment("Tilt Trigger Mode Settings", "据枪触发模式设置").push("tilt_mode");

        TILT_TRIGGER_MODE = builder
                .comment("Valid values: DEFAULT, LONG_PRESS, ZOOM_STAGE, NONE", "可选值：DEFAULT、LONG_PRESS、ZOOM_STAGE、NONE")
                .defineEnum("tiltTriggerMode", TiltTriggerMode.DEFAULT);

        ENABLE_HOLD_TILT = builder
                .comment("Enable the hold-to-tilt key.", "启用按住据枪键。")
                .define("enableHoldTilt", true);

        INTERRUPT_ON_TOGGLE = builder
                .comment("(DEFAULT) Toggling instantly stops current action.", "（DEFAULT）切换时立即停止当前动作。")
                .define("interruptOnToggle", false);

        SHOW_LONG_PRESS_TILT_MESSAGES = builder
                .comment("(LONG_PRESS) Show tilt on/off messages.", "（LONG_PRESS）显示据枪开关的消息。")
                .define("showLongPressTiltMessages", true);

        LONG_PRESS_THRESHOLD = builder
                .comment("(LONG_PRESS) Long press threshold in ms.", "（LONG_PRESS）长按判定阈值（毫秒）。")
                .defineInRange("longPressThreshold", 200, 50, 2000);

        builder.pop();

        SPEC = builder.build();
    }

    // 静态快照字段 (保持原有默认值)
    public static boolean disableVanillaCrouchTilt = true;
    public static boolean forceTiltOnAllGuns = true;
    public static boolean breakSprint = true;

    public static double tiltSpreadMultiplier = 0.3;
    public static double tiltRecoilMultiplier = 0.5;

    public static boolean rememberTiltStatePerGun = true;
    public static boolean toggleGunTiltDisableKind = false;

    public static String tacticalCrosshair = "DOT_1";
    public static boolean enableThirdPersonTiltAnimation = true;
    public static int tiltTransitionTimeMs = 250;
    public static boolean compatTaczLabsCrosshair = true;
    public static boolean enableZoomWithoutAim = true;

    public static TiltTriggerMode tiltTriggerMode = TiltTriggerMode.DEFAULT;
    public static boolean enableHoldTilt = true;
    public static boolean interruptOnToggle = false;
    public static boolean showLongPressTiltMessages = true;
    public static int longPressThreshold = 200;

    @SubscribeEvent
    public static void onConfigLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) reload();
    }

    @SubscribeEvent
    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) reload();
    }

    public static void reload() {
        disableVanillaCrouchTilt = DISABLE_VANILLA_CROUCH_TILT.get();
        forceTiltOnAllGuns = FORCE_TILT_ON_ALL_GUNS.get();
        breakSprint = BREAK_SPRINT.get();

        tiltSpreadMultiplier = TILT_SPREAD_MULTIPLIER.get();
        tiltRecoilMultiplier = TILT_RECOIL_MULTIPLIER.get();

        rememberTiltStatePerGun = REMEMBER_TILT_STATE_PER_GUN.get();
        toggleGunTiltDisableKind = TOGGLE_GUN_TILT_DISABLE_KIND.get();

        tacticalCrosshair = TACTICAL_CROSSHAIR.get();
        enableThirdPersonTiltAnimation = ENABLE_THIRD_PERSON_TILT_ANIMATION.get();
        tiltTransitionTimeMs = TILT_TRANSITION_TIME_MS.get();
        compatTaczLabsCrosshair = COMPAT_TACZLABS_CROSSHAIR.get();
        enableZoomWithoutAim = ENABLE_ZOOM_WITHOUT_AIM.get();

        tiltTriggerMode = TILT_TRIGGER_MODE.get();
        enableHoldTilt = ENABLE_HOLD_TILT.get();
        interruptOnToggle = INTERRUPT_ON_TOGGLE.get();
        showLongPressTiltMessages = SHOW_LONG_PRESS_TILT_MESSAGES.get();
        longPressThreshold = LONG_PRESS_THRESHOLD.get();
    }
}