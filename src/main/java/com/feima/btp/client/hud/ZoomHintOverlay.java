package com.feima.btp.client.hud;

import com.feima.btp.BTPMod;
import com.feima.btp.config.BTPHudConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = BTPMod.MOD_ID, value = Dist.CLIENT)
public final class ZoomHintOverlay {
    private static final ResourceLocation BG_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(BTPMod.MOD_ID, "textures/gui/zoom_hint_bg.png");

    private static final int TEX_WIDTH = 348;
    private static final int TEX_HEIGHT = 42;
    private static final float ASPECT_RATIO = (float) TEX_WIDTH / TEX_HEIGHT;
    private static final int BASE_BG_HEIGHT = 12;

    private static final int FADE_IN_TICKS = 5;
    private static final int FADE_OUT_TICKS = 10;
    private static final int MAX_MESSAGES = 3;

    private static final List<HudMessage> activeMessages = new ArrayList<>();

    private ZoomHintOverlay() {}

    public static void show(String msg) {
        if (!BTPHudConfig.enableZoomHintHud) return;

        for (HudMessage existing : activeMessages) {
            existing.life += 8;
            existing.life = Math.min(existing.life, BTPHudConfig.zoomHintDuration - 1);
        }

        activeMessages.add(0, new HudMessage(msg));
        while (activeMessages.size() > MAX_MESSAGES) {
            activeMessages.remove(activeMessages.size() - 1);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        activeMessages.removeIf(msg -> ++msg.life >= BTPHudConfig.zoomHintDuration);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (activeMessages.isEmpty() || !BTPHudConfig.enableZoomHintHud) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        GuiGraphics graphics = event.getGuiGraphics();
        // RenderGuiEvent.Post 不携带 Window，改用 Minecraft 实例获取
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        int centerX = (int) (screenWidth * BTPHudConfig.zoomHintXPosition);
        int baseCenterY = (int) (screenHeight * BTPHudConfig.zoomHintYPosition);

        float textScale = (float) BTPHudConfig.zoomHintTextScale;
        float bgScale = (float) BTPHudConfig.zoomHintBgScale;
        float configBgAlpha = (float) BTPHudConfig.zoomHintBgAlpha;
        int maxTicks = BTPHudConfig.zoomHintDuration;

        final int baseBgHeight = Math.max(6, (int) (BASE_BG_HEIGHT * bgScale));

        for (int i = activeMessages.size() - 1; i >= 0; i--) {
            HudMessage msg = activeMessages.get(i);

            int spacing = (int) (6 * bgScale);
            int targetCenterY = baseCenterY - (i * spacing);

            if (!msg.initialized) {
                msg.currentY = targetCenterY;
                msg.initialized = true;
            } else {
                msg.currentY = Mth.lerp(0.35f, msg.currentY, targetCenterY);
            }

            float life = msg.life;
            float alpha = 1.0f;
            float yOffset = 0.0f;

            if (life < FADE_IN_TICKS) {
                float t = Mth.clamp(life / (float) FADE_IN_TICKS, 0.0f, 1.0f);
                float easeT = easeOutCubic(t);
                alpha = easeT;
                yOffset = (1.0f - easeT) * 15.0f;
            } else if (life > maxTicks - FADE_OUT_TICKS) {
                float t = Mth.clamp((life - (maxTicks - FADE_OUT_TICKS)) / (float) FADE_OUT_TICKS, 0.0f, 1.0f);
                float easeT = easeOutCubic(t);
                alpha = 1.0f - easeT;
                yOffset = -easeT * 15.0f;
            }

            float stackAlpha = switch (i) {
                case 0 -> 1.0f;
                case 1 -> 0.45f;
                default -> 0.1f;
            };

            alpha *= stackAlpha;

            float drawY = msg.currentY + yOffset;

            int localBgHeight = baseBgHeight;
            int scaledTextWidth = (int) (mc.font.width(msg.text) * textScale);
            int scaledTextHeight = (int) (mc.font.lineHeight * textScale);

            int currentBgWidth = (int) (localBgHeight * ASPECT_RATIO);
            int paddingX = (int) (localBgHeight * 0.8f);
            if (scaledTextWidth + paddingX > currentBgWidth) {
                currentBgWidth = scaledTextWidth + paddingX;
                localBgHeight = (int) (currentBgWidth / ASPECT_RATIO);
            }

            int bgX = centerX - currentBgWidth / 2;
            int bgY = (int) (drawY - localBgHeight / 2f);

            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha * configBgAlpha);

            graphics.blit(BG_TEXTURE, bgX, bgY, currentBgWidth, localBgHeight,
                    0, 0, TEX_WIDTH, TEX_HEIGHT, TEX_WIDTH, TEX_HEIGHT);

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0f);
            RenderSystem.disableBlend();

            if (alpha > 0.05f) {
                int textColor = (int) (alpha * 255) << 24 | 0xFFFFFF;
                float textY = drawY - scaledTextHeight / 2f;

                graphics.pose().pushPose();
                graphics.pose().translate((float) centerX, textY, 0);
                graphics.pose().scale(textScale, textScale, 1.0f);
                graphics.drawString(mc.font, msg.text, -mc.font.width(msg.text) / 2, 0, textColor, true);
                graphics.pose().popPose();
            }
        }
    }

    private static float easeOutCubic(float t) {
        return 1.0f - (float) Math.pow(1.0f - t, 3);
    }

    private static class HudMessage {
        final String text;
        int life = 0;
        float currentY = 0f;
        boolean initialized = false;

        HudMessage(String text) {
            this.text = text;
        }
    }
}