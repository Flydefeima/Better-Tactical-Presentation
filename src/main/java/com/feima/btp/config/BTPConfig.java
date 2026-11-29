package com.feima.btp.config;

import com.feima.btp.BTPMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * BTP 客户端配置。
 *
 * <p><b>临时移除的可选兼容</b>：{@code enableThirdPersonTiltAnimation} 和
 * {@code tiltTransitionTimeMs} 这两个配置项原先只服务于 PlayerAnimator 动画，
 * 当前版本随动画系统一起移除。后续补回 PlayerAnimator 时重新加回即可。
 */
@EventBusSubscriber(modid = BTPMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class BTPConfig {
    public static final ModConfigSpec SPEC;

    // ===== general =====
    public static final ModConfigSpec.BooleanValue DISABLE_VANILLA_CROUCH_TILT;
    public static final ModConfigSpec.BooleanValue FORCE_TILT_ON_ALL_GUNS;
    public static final ModConfigSpec.BooleanValue BREAK_SPRINT;
    public static final ModConfigSpec.DoubleValue TILT_SPREAD_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue RESET_TO_AIM_ON_ITEM_SWITCH;
    public static final ModConfigSpec.ConfigValue<String> TACTICAL_CROSSHAIR;
    public static final ModConfigSpec.BooleanValue ENABLE_ZOOM_WITHOUT_AIM;
    public static final ModConfigSpec.DoubleValue TILT_RECOIL_MULTIPLIER;

    // ===== tilt mode =====
    public static final ModConfigSpec.EnumValue<TiltTriggerMode> TILT_TRIGGER_MODE;
    public static final ModConfigSpec.BooleanValue ENABLE_HOLD_TILT;
    public static final ModConfigSpec.BooleanValue INTERRUPT_ON_TOGGLE;
    public static final ModConfigSpec.BooleanValue SHOW_LONG_PRESS_TILT_MESSAGES;
    public static final ModConfigSpec.IntValue LONG_PRESS_THRESHOLD;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Better Tactical Presentation settings.")
                .translation("config.btp.category.general")
                .push("general");

        DISABLE_VANILLA_CROUCH_TILT = builder
                .comment("Disable TACZ's vanilla crouch tilt so BTP can control tilting on its own.")
                .translation("config.btp.disableVanillaCrouchTilt")
                .define("disableVanillaCrouchTilt", true);

        FORCE_TILT_ON_ALL_GUNS = builder
                .comment("Ignore the gun's can_slide flag and always tilt while using BTP tilt.")
                .translation("config.btp.forceTiltOnAllGuns")
                .define("forceTiltOnAllGuns", true);

        BREAK_SPRINT = builder
                .comment("Force-disable sprinting while tilting. Client-side block only.")
                .translation("config.btp.breakSprint")
                .define("breakSprint", true);

        TILT_SPREAD_MULTIPLIER = builder
                .comment("Weapon spread multiplier while tilting, range 0.0~2.0. (Default: 0.3)")
                .translation("config.btp.tiltSpreadMultiplier")
                .defineInRange("tiltSpreadMultiplier", 0.3, 0.0, 2.0);

        RESET_TO_AIM_ON_ITEM_SWITCH = builder
                .comment("Reset the player back to aim mode when the main-hand item is switched.")
                .translation("config.btp.resetToAimOnItemSwitch")
                .define("resetToAimOnItemSwitch", true);

        TACTICAL_CROSSHAIR = builder
                .comment("Crosshair type shown while tilting (e.g. DOT_1). Leave empty to disable it.")
                .translation("config.btp.tacticalCrosshair")
                .define("tacticalCrosshair", "DOT_1");

        ENABLE_ZOOM_WITHOUT_AIM = builder
                .comment("Allow switching the TaCZ zoom stage with the V key while not aiming.")
                .translation("config.btp.enableZoomWithoutAim")
                .define("enableZoomWithoutAim", true);

        TILT_RECOIL_MULTIPLIER = builder
                .comment("Weapon recoil multiplier while tilting, range 0.0~2.0. (Default: 0.5)")
                .translation("config.btp.tiltRecoilMultiplier")
                .defineInRange("tiltRecoilMultiplier", 0.5, 0.0, 2.0);

        builder.pop();

        builder.comment("Tilt trigger mode settings.")
                .translation("config.btp.category.tilt_mode")
                .push("tilt_mode");

        TILT_TRIGGER_MODE = builder
                .comment("Tilt trigger mode. Valid values: DEFAULT, LONG_PRESS, ZOOM_STAGE, NONE.")
                .translation("config.btp.tiltTriggerMode")
                .defineEnum("tiltTriggerMode", TiltTriggerMode.DEFAULT);

        ENABLE_HOLD_TILT = builder
                .comment("Enable the hold-to-tilt key binding.")
                .translation("config.btp.enableHoldTilt")
                .define("enableHoldTilt", true);

        INTERRUPT_ON_TOGGLE = builder
                .comment("(DEFAULT mode) Toggling instantly stops the current action.")
                .translation("config.btp.interruptOnToggle")
                .define("interruptOnToggle", false);

        SHOW_LONG_PRESS_TILT_MESSAGES = builder
                .comment("(LONG_PRESS mode) Show aim on/off and tilt-on action-bar messages.")
                .translation("config.btp.showLongPressTiltMessages")
                .define("showLongPressTiltMessages", true);

        LONG_PRESS_THRESHOLD = builder
                .comment("(LONG_PRESS mode) Right-click long-press threshold in milliseconds.")
                .translation("config.btp.longPressThreshold")
                .defineInRange("longPressThreshold", 200, 50, 2000);

        builder.pop();

        SPEC = builder.build();
    }

    public static boolean disableVanillaCrouchTilt = true;
    public static boolean forceTiltOnAllGuns = true;
    public static boolean breakSprint = true;
    public static double tiltSpreadMultiplier = 0.3;
    public static boolean resetToAimOnItemSwitch = true;
    public static String tacticalCrosshair = "DOT_1";
    public static boolean enableZoomWithoutAim = true;
    public static double tiltRecoilMultiplier = 0.5;

    public static TiltTriggerMode tiltTriggerMode = TiltTriggerMode.DEFAULT;
    public static boolean enableHoldTilt = true;
    public static boolean interruptOnToggle = false;
    public static boolean showLongPressTiltMessages = true;
    public static int longPressThreshold = 200;

    @SubscribeEvent
    public static void onConfigLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) {
            reload();
        }
    }

    @SubscribeEvent
    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            reload();
        }
    }

    public static void reload() {
        disableVanillaCrouchTilt = DISABLE_VANILLA_CROUCH_TILT.get();
        forceTiltOnAllGuns = FORCE_TILT_ON_ALL_GUNS.get();
        breakSprint = BREAK_SPRINT.get();
        tiltSpreadMultiplier = TILT_SPREAD_MULTIPLIER.get();
        resetToAimOnItemSwitch = RESET_TO_AIM_ON_ITEM_SWITCH.get();
        tacticalCrosshair = TACTICAL_CROSSHAIR.get();
        enableZoomWithoutAim = ENABLE_ZOOM_WITHOUT_AIM.get();
        tiltRecoilMultiplier = TILT_RECOIL_MULTIPLIER.get();

        tiltTriggerMode = TILT_TRIGGER_MODE.get();
        enableHoldTilt = ENABLE_HOLD_TILT.get();
        interruptOnToggle = INTERRUPT_ON_TOGGLE.get();
        showLongPressTiltMessages = SHOW_LONG_PRESS_TILT_MESSAGES.get();
        longPressThreshold = LONG_PRESS_THRESHOLD.get();
    }
}