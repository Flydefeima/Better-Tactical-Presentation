package com.feima.btp.client.hud;

import com.feima.btp.BTPMod;
import com.feima.btp.config.BTPHudConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 倍率提示 HUD。
 * 实现“三角洲行动”风格的 HUD 重叠、透明度衰减与滑动动效。
 */
@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ZoomHintOverlay {
    private static final ResourceLocation BG_TEXTURE = 
            new ResourceLocation(BTPMod.MOD_ID, "textures/gui/zoom_hint_bg.png");

    private static final int TEX_WIDTH = 348;
    private static final int TEX_HEIGHT = 42;
    private static final float ASPECT_RATIO = (float) TEX_WIDTH / TEX_HEIGHT;
    private static final int BASE_BG_HEIGHT = 12;

    // 动画参数（单位：tick）
    private static final int FADE_IN_TICKS = 5;   // 淡入阶段持续 5 tick
    private static final int FADE_OUT_TICKS = 10; // 淡出阶段持续 10 tick
    private static final int MAX_MESSAGES = 3;    // 最大同屏数量

    // 消息队列（索引 0 是最新的）
    private static final List<HudMessage> activeMessages = new ArrayList<>();

    private ZoomHintOverlay() {}

    public static void show(String msg) {
        addMessage(msg, false);
    }

    /** 仅用于据枪档提示，便于切换到不支持据枪的枪械时单独清除。 */
    public static void showTiltHint(String msg) {
        addMessage(msg, true);
    }

    public static void clearTiltHints() {
        activeMessages.removeIf(message -> message.tiltHint);
    }

    private static void addMessage(String msg, boolean tiltHint) {
        if (!BTPHudConfig.enableZoomHintHud) return;

        // 1. 加速旧提示：每次新消息进来，旧消息的生命周期加快，促使它们提前淡出
        for (HudMessage existing : activeMessages) {
            existing.life += 8;
            // 限制寿命，防止超过总时长导致计算越界（闪烁的原因）
            existing.life = Math.min(existing.life, BTPHudConfig.zoomHintDuration - 1);
        }

        // 2. 新提示插队
        activeMessages.add(0, new HudMessage(msg, tiltHint));
        while (activeMessages.size() > MAX_MESSAGES) {
            activeMessages.remove(activeMessages.size() - 1);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        
        // 清理寿命结束的消息
        activeMessages.removeIf(msg -> ++msg.life >= BTPHudConfig.zoomHintDuration);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (activeMessages.isEmpty() || !BTPHudConfig.enableZoomHintHud) return;
        
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;

        GuiGraphics graphics = event.getGuiGraphics();
        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();

        int centerX = (int) (screenWidth * BTPHudConfig.zoomHintXPosition);
        int baseCenterY = (int) (screenHeight * BTPHudConfig.zoomHintYPosition);

        float textScale = (float) BTPHudConfig.zoomHintTextScale;
        float bgScale = (float) BTPHudConfig.zoomHintBgScale;
        float configBgAlpha = (float) BTPHudConfig.zoomHintBgAlpha;
        int maxTicks = BTPHudConfig.zoomHintDuration;

        // 基准背景高度：只在循环外计算一次，作为每条消息的初始值
        final int baseBgHeight = Math.max(6, (int) (BASE_BG_HEIGHT * bgScale));

        // 从后往前渲染，保证新的盖住旧的
        for (int i = activeMessages.size() - 1; i >= 0; i--) {
            HudMessage msg = activeMessages.get(i);
            
            // --- 核心：重叠堆叠参数 ---
            // 基础间距只留 6 像素（默认框高 12），产生 50% 的重叠
            int spacing = (int) (6 * bgScale); 
            int targetCenterY = baseCenterY - (i * spacing);
            
            // 首次渲染时，直接把当前位置定在目标位置
            if (!msg.initialized) {
                msg.currentY = targetCenterY;
                msg.initialized = true;
            } else {
                // 位置平滑插值，让旧提示被“顶”上去
                msg.currentY = Mth.lerp(0.35f, msg.currentY, targetCenterY);
            }

            // --- 动画进度计算 ---
            float life = msg.life;
            float alpha = 1.0f;
            float yOffset = 0.0f;

            // 1. 淡入阶段 (从下方滑入，透明度渐显)
            if (life < FADE_IN_TICKS) {
                float t = Mth.clamp(life / (float) FADE_IN_TICKS, 0.0f, 1.0f);
                float easeT = easeOutCubic(t);
                alpha = easeT;
                yOffset = (1.0f - easeT) * 15.0f; // 从下往上滑入
            } 
            // 2. 淡出阶段 (向上飘动，透明度渐隐)
            else if (life > maxTicks - FADE_OUT_TICKS) {
                float t = Mth.clamp((life - (maxTicks - FADE_OUT_TICKS)) / (float) FADE_OUT_TICKS, 0.0f, 1.0f);
                float easeT = easeOutCubic(t);
                alpha = 1.0f - easeT;
                yOffset = -easeT * 15.0f; // 向上飘走
            }

            // --- 强烈的渐变衰减 ---
            // i=0 最新 (100%)，i=1 次旧 (~45%)，i=2 最旧 (~10% 几乎消失)
            float stackAlpha = switch (i) {
                case 0 -> 1.0f;
                case 1 -> 0.45f;
                default -> 0.1f; 
            };
            
            // 最终透明度
            alpha *= stackAlpha;

            // 最终的绘制 Y 坐标 (基准位 + 动画偏移)
            float drawY = msg.currentY + yOffset;

            // --- 尺寸计算 (大小完全一致，不受 i 影响) ---
            // 关键修复：使用局部变量 localBgHeight，避免污染 baseBgHeight 影响后续消息。
            // 修改前 bgHeight 是循环外变量，最旧的消息（i 最大）先渲染，
            // 会把它撑大，导致后续所有消息共享最大尺寸，失去「每条独立自适应」的设计。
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

            // --- 渲染背景 ---
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha * configBgAlpha);

            graphics.blit(BG_TEXTURE, bgX, bgY, currentBgWidth, localBgHeight, 
                    0, 0, TEX_WIDTH, TEX_HEIGHT, TEX_WIDTH, TEX_HEIGHT);

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0f);
            RenderSystem.disableBlend();

            // --- 渲染文字 ---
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

    // 缓动函数
    private static float easeOutCubic(float t) {
        return 1.0f - (float) Math.pow(1.0f - t, 3);
    }

    private static class HudMessage {
        final String text;
        int life = 0;
        float currentY = 0f;
        boolean initialized = false;

        final boolean tiltHint;

        HudMessage(String text, boolean tiltHint) {
            this.text = text;
            this.tiltHint = tiltHint;
        }
    }
}