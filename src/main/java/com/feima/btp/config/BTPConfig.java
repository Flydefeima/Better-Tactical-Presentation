package com.feima.btp.config;

import com.feima.btp.BTPMod;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class BTPConfig {
    public static final ForgeConfigSpec SPEC;

    // ===== general =====
    public static final ForgeConfigSpec.BooleanValue DISABLE_VANILLA_CROUCH_TILT;
    public static final ForgeConfigSpec.BooleanValue FORCE_TILT_ON_ALL_GUNS;
    public static final ForgeConfigSpec.BooleanValue BREAK_SPRINT;
    public static final ForgeConfigSpec.DoubleValue TILT_SPREAD_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue COMPAT_TACZLABS_CROSSHAIR;
    public static final ForgeConfigSpec.BooleanValue RESET_TO_AIM_ON_ITEM_SWITCH;
    public static final ForgeConfigSpec.ConfigValue<String> TACTICAL_CROSSHAIR;
    public static final ForgeConfigSpec.BooleanValue ENABLE_THIRD_PERSON_TILT_ANIMATION;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ZOOM_WITHOUT_AIM;
    public static final ForgeConfigSpec.IntValue TILT_TRANSITION_TIME_MS;
    public static final ForgeConfigSpec.DoubleValue TILT_RECOIL_MULTIPLIER;

    // ===== tilt mode =====
    public static final ForgeConfigSpec.EnumValue<TiltTriggerMode> TILT_TRIGGER_MODE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_HOLD_TILT;
    public static final ForgeConfigSpec.BooleanValue INTERRUPT_ON_TOGGLE;
    public static final ForgeConfigSpec.BooleanValue SHOW_LONG_PRESS_TILT_MESSAGES;
    public static final ForgeConfigSpec.IntValue LONG_PRESS_THRESHOLD;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Better Tactical Presentation settings.").push("general");

        DISABLE_VANILLA_CROUCH_TILT = builder
                .comment("Disable TACZ's vanilla crouch tilt so BTP can control tilting on its own.")
                .define("disableVanillaCrouchTilt", true);

        FORCE_TILT_ON_ALL_GUNS = builder
                .comment("Ignore the gun's can_slide flag and always tilt while using BTP tilt.")
                .define("forceTiltOnAllGuns", true);

        BREAK_SPRINT = builder
                .comment("Force-disable sprinting while tilting. Client-side block only.")
                .define("breakSprint", true);

        TILT_SPREAD_MULTIPLIER = builder
                .comment("Weapon spread multiplier while tilting, range 0.0~2.0. (Default: 0.3)")
                .defineInRange("tiltSpreadMultiplier", 0.3, 0.0, 2.0);

        COMPAT_TACZLABS_CROSSHAIR = builder
                .comment("Automatically hide the TaCZ:Labs crosshair while tilting.")
                .define("compatTaczLabsCrosshair", true);

        RESET_TO_AIM_ON_ITEM_SWITCH = builder
                .comment("Reset the player back to aim mode when the main-hand item is switched.")
                .define("resetToAimOnItemSwitch", true);

        TACTICAL_CROSSHAIR = builder
                .comment("Crosshair type shown while tilting (e.g. DOT_1). Leave empty to disable it.")
                .define("tacticalCrosshair", "DOT_1");

        ENABLE_THIRD_PERSON_TILT_ANIMATION = builder
                .comment("Play the tilt animation in third-person view.")
                .define("enableThirdPersonTiltAnimation", true);

        ENABLE_ZOOM_WITHOUT_AIM = builder
                .comment("Allow switching the TaCZ zoom stage with the V key while not aiming.")
                .define("enableZoomWithoutAim", true);

        TILT_TRANSITION_TIME_MS = builder
                .comment("Tilt fade-in / fade-out duration in milliseconds. (Default: 250)")
                .defineInRange("tiltTransitionTimeMs", 250, 0, 1000);

        TILT_RECOIL_MULTIPLIER = builder
                .comment("Weapon recoil multiplier while tilting, range 0.0~2.0. (Default: 0.5)")
                .defineInRange("tiltRecoilMultiplier", 0.5, 0.0, 2.0);

        builder.pop();

        builder.comment("Tilt trigger mode settings.").push("tilt_mode");

        TILT_TRIGGER_MODE = builder
                .comment("Tilt trigger mode. Valid values: DEFAULT, LONG_PRESS, ZOOM_STAGE, NONE.")
                .defineEnum("tiltTriggerMode", TiltTriggerMode.DEFAULT);

        ENABLE_HOLD_TILT = builder
                .comment("Enable the hold-to-tilt key binding.")
                .define("enableHoldTilt", true);

        INTERRUPT_ON_TOGGLE = builder
                .comment("(DEFAULT mode) Toggling instantly stops the current action.")
                .define("interruptOnToggle", false);

        SHOW_LONG_PRESS_TILT_MESSAGES = builder
                .comment("(LONG_PRESS mode) Show aim on/off and tilt-on action-bar messages.")
                .define("showLongPressTiltMessages", true);

        LONG_PRESS_THRESHOLD = builder
                .comment("(LONG_PRESS mode) Right-click long-press threshold in milliseconds.")
                .defineInRange("longPressThreshold", 200, 50, 2000);

        builder.pop();


        SPEC = builder.build();
    }

    public static boolean disableVanillaCrouchTilt = true;
    public static boolean forceTiltOnAllGuns = true;
    public static boolean breakSprint = true;
    public static double tiltSpreadMultiplier = 0.3;
    public static boolean compatTaczLabsCrosshair = true;
    public static boolean resetToAimOnItemSwitch = true;
    public static String tacticalCrosshair = "DOT_1";
    public static boolean enableThirdPersonTiltAnimation = true;
    public static boolean enableZoomWithoutAim = true;
    public static int tiltTransitionTimeMs = 250;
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
        compatTaczLabsCrosshair = COMPAT_TACZLABS_CROSSHAIR.get();
        resetToAimOnItemSwitch = RESET_TO_AIM_ON_ITEM_SWITCH.get();
        tacticalCrosshair = TACTICAL_CROSSHAIR.get();
        enableThirdPersonTiltAnimation = ENABLE_THIRD_PERSON_TILT_ANIMATION.get();
        enableZoomWithoutAim = ENABLE_ZOOM_WITHOUT_AIM.get();
        tiltTransitionTimeMs = TILT_TRANSITION_TIME_MS.get();
        tiltRecoilMultiplier = TILT_RECOIL_MULTIPLIER.get();

        tiltTriggerMode = TILT_TRIGGER_MODE.get();
        enableHoldTilt = ENABLE_HOLD_TILT.get();
        interruptOnToggle = INTERRUPT_ON_TOGGLE.get();
        showLongPressTiltMessages = SHOW_LONG_PRESS_TILT_MESSAGES.get();
        longPressThreshold = LONG_PRESS_THRESHOLD.get();

    }
}
