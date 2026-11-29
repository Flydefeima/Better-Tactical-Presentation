package com.feima.btp.config;

import com.feima.btp.BTPMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

@EventBusSubscriber(modid = BTPMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class BTPHudConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENABLE_ZOOM_HINT_HUD;
    public static final ModConfigSpec.DoubleValue ZOOM_HINT_X_POSITION;
    public static final ModConfigSpec.DoubleValue ZOOM_HINT_Y_POSITION;
    public static final ModConfigSpec.DoubleValue ZOOM_HINT_TEXT_SCALE;
    public static final ModConfigSpec.DoubleValue ZOOM_HINT_BG_SCALE;
    public static final ModConfigSpec.DoubleValue ZOOM_HINT_BG_ALPHA;
    public static final ModConfigSpec.IntValue ZOOM_HINT_DURATION;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("HUD settings for BTP.")
                .translation("config.btp.category.hud")
                .push("hud");

        ENABLE_ZOOM_HINT_HUD = builder
                .comment("Enable the zoom hint HUD overlay.")
                .translation("config.btp.hud.enableZoomHint")
                .define("enableZoomHintHud", true);

        ZOOM_HINT_X_POSITION = builder
                .comment("Horizontal position ratio, where 0.0 is the far left and 1.0 is the far right.")
                .translation("config.btp.hud.xPosition")
                .defineInRange("xPosition", 0.5, 0.0, 1.0);

        ZOOM_HINT_Y_POSITION = builder
                .comment("Vertical position ratio, where 0.0 is the top and 1.0 is the bottom.")
                .translation("config.btp.hud.yPosition")
                .defineInRange("yPosition", 0.2, 0.0, 1.0);

        ZOOM_HINT_TEXT_SCALE = builder
                .comment("Text scale ratio, where 1.0 is the default Minecraft font size.")
                .translation("config.btp.hud.textScale")
                .defineInRange("textScale", 0.75, 0.1, 2.0);

        ZOOM_HINT_BG_SCALE = builder
                .comment("Background texture scale ratio, where 1.0 is the default size.")
                .translation("config.btp.hud.bgScale")
                .defineInRange("backgroundScale", 1.0, 0.5, 3.0);

        ZOOM_HINT_BG_ALPHA = builder
                .comment("Background opacity, where 0.0 is fully transparent and 1.0 is fully opaque.")
                .translation("config.btp.hud.bgAlpha")
                .defineInRange("backgroundAlpha", 0.8, 0.0, 1.0);

        ZOOM_HINT_DURATION = builder
                .comment("How long the hint stays on screen, in ticks (20 ticks = 1 second).")
                .translation("config.btp.hud.duration")
                .defineInRange("durationTicks", 40, 10, 200);

        builder.pop();
        SPEC = builder.build();
    }

    public static boolean enableZoomHintHud = true;
    public static double zoomHintXPosition = 0.5;
    public static double zoomHintYPosition = 0.2;
    public static double zoomHintTextScale = 0.75;
    public static double zoomHintBgScale = 1.0;
    public static double zoomHintBgAlpha = 0.8;
    public static int zoomHintDuration = 40;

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
        enableZoomHintHud = ENABLE_ZOOM_HINT_HUD.get();
        zoomHintXPosition = ZOOM_HINT_X_POSITION.get();
        zoomHintYPosition = ZOOM_HINT_Y_POSITION.get();
        zoomHintTextScale = ZOOM_HINT_TEXT_SCALE.get();
        zoomHintBgScale = ZOOM_HINT_BG_SCALE.get();
        zoomHintBgAlpha = ZOOM_HINT_BG_ALPHA.get();
        zoomHintDuration = ZOOM_HINT_DURATION.get();
    }
}