package com.feima.btp.mixin;

import com.feima.btp.client.tilt.TiltController;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.api.modifier.CacheValue;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

@Mixin(value = CacheValue.class, remap = false)
public class CacheValueMixin {

    // 单条缓存：TaCZ 的 CacheValue 实例稳定（换枪 / 切配件时才重建），
    // 用源 Map 引用 + 倍率做 key，避免每次 getValue 都 new HashMap。
    private static Map<?, ?> btp$lastSource = null;
    private static float btp$lastMultiplier = 1.0f;
    private static Map<InaccuracyType, Float> btp$lastScaled = null;

    @Inject(method = "getValue", at = @At("RETURN"), cancellable = true, remap = false)
    private void btp$modifySpreadOnRead(CallbackInfoReturnable<Object> cir) {
        float multiplier = (float) BTPConfig.tiltSpreadMultiplier;
        if (Math.abs(multiplier - 1.0) < 0.0001) return;
        if (!TiltController.isTilting()) return;

        Object value = cir.getReturnValue();
        if (!(value instanceof Map<?, ?> map) || map.isEmpty()) return;

        for (Object key : map.keySet()) {
            if (!(key instanceof InaccuracyType)) return;
        }

        if (map == btp$lastSource && Math.abs(multiplier - btp$lastMultiplier) < 0.0001f) {
            cir.setReturnValue(btp$lastScaled);
            return;
        }

        @SuppressWarnings("unchecked")
        Map<InaccuracyType, Float> source = (Map<InaccuracyType, Float>) map;
        Map<InaccuracyType, Float> scaled = new HashMap<>(source.size());
        for (Map.Entry<InaccuracyType, Float> e : source.entrySet()) {
            scaled.put(e.getKey(), e.getValue() * multiplier);
        }

        btp$lastSource = source;
        btp$lastMultiplier = multiplier;
        btp$lastScaled = scaled;

        cir.setReturnValue(scaled);
    }
}