package com.feima.btp.network;

import com.tacz.guns.api.item.IGun;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class GunTiltDisabledStorage {
    public static final String TAG_STATE_ID = "BTP_StateId";
    public static final String TAG_STATE_UUID_LEGACY = "BTP_StateUUID";

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private static final Map<UUID, Map<String, ResourceLocation>> DISABLED_IDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Set<ResourceLocation>> DISABLED_KINDS = new ConcurrentHashMap<>();

    private GunTiltDisabledStorage() {}

    public static String generateShortId() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        char[] buf = new char[8];
        for (int i = 0; i < 8; i++) {
            buf[i] = HEX[r.nextInt(16)];
        }
        return new String(buf);
    }

    public static String getOrCreateGunId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IGun)) return null;
        CompoundTag tag = stack.getOrCreateTag();

        if (tag.contains(TAG_STATE_ID, Tag.TAG_STRING)) {
            String id = tag.getString(TAG_STATE_ID);
            if (id != null && id.length() == 8) {
                return id;
            }
        }

        if (tag.hasUUID(TAG_STATE_UUID_LEGACY)) {
            UUID legacy = tag.getUUID(TAG_STATE_UUID_LEGACY);
            String hex = legacy.toString().replace("-", "");
            String shortId = hex.length() >= 8 ? hex.substring(0, 8) : generateShortId();
            tag.putString(TAG_STATE_ID, shortId);
            tag.remove(TAG_STATE_UUID_LEGACY);
            return shortId;
        }

        String shortId = generateShortId();
        tag.putString(TAG_STATE_ID, shortId);
        return shortId;
    }

    public static String getGunIdIfPresent(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IGun)) return null;
        CompoundTag tag = stack.getTag();
        if (tag == null) return null;

        if (tag.contains(TAG_STATE_ID, Tag.TAG_STRING)) {
            String id = tag.getString(TAG_STATE_ID);
            if (id != null && id.length() == 8) return id;
        }

        if (tag.hasUUID(TAG_STATE_UUID_LEGACY)) {
            UUID legacy = tag.getUUID(TAG_STATE_UUID_LEGACY);
            String hex = legacy.toString().replace("-", "");
            return hex.length() >= 8 ? hex.substring(0, 8) : null;
        }
        return null;
    }

    public static ResourceLocation getGunId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IGun)) return null;
        return ((IGun) stack.getItem()).getGunId(stack);
    }

    public static boolean isIdDisabled(UUID playerId, String gunShortId) {
        if (playerId == null || gunShortId == null) return false;
        Map<String, ResourceLocation> map = DISABLED_IDS.get(playerId);
        return map != null && map.containsKey(gunShortId);
    }

    public static boolean isDisabled(UUID playerId, String gunShortId, ResourceLocation gunId) {
        if (playerId == null) return false;
        if (gunId != null && isKindDisabled(playerId, gunId)) return true;
        if (gunShortId != null) {
            Map<String, ResourceLocation> map = DISABLED_IDS.get(playerId);
            if (map != null && map.containsKey(gunShortId)) return true;
        }
        return false;
    }

    public static boolean isKindDisabled(UUID playerId, ResourceLocation gunId) {
        if (playerId == null || gunId == null) return false;
        Set<ResourceLocation> set = DISABLED_KINDS.get(playerId);
        return set != null && set.contains(gunId);
    }

    public static void disableId(UUID playerId, String gunShortId, ResourceLocation gunId) {
        if (playerId == null || gunShortId == null || gunId == null) return;
        if (isKindDisabled(playerId, gunId)) return;
        DISABLED_IDS.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>()).put(gunShortId, gunId);
    }

    public static void disableKind(UUID playerId, ResourceLocation gunId) {
        if (playerId == null || gunId == null) return;
        Map<String, ResourceLocation> ids = DISABLED_IDS.get(playerId);
        if (ids != null) {
            ids.entrySet().removeIf(e -> gunId.equals(e.getValue()));
            if (ids.isEmpty()) DISABLED_IDS.remove(playerId);
        }
        DISABLED_KINDS.computeIfAbsent(playerId, k -> ConcurrentHashMap.newKeySet()).add(gunId);
    }

    public static void removeId(UUID playerId, String gunShortId) {
        if (playerId == null || gunShortId == null) return;
        Map<String, ResourceLocation> map = DISABLED_IDS.get(playerId);
        if (map != null) {
            map.remove(gunShortId);
            if (map.isEmpty()) DISABLED_IDS.remove(playerId);
        }
    }

    public static void removeKind(UUID playerId, ResourceLocation gunId) {
        if (playerId == null || gunId == null) return;
        Set<ResourceLocation> set = DISABLED_KINDS.get(playerId);
        if (set != null) {
            set.remove(gunId);
            if (set.isEmpty()) DISABLED_KINDS.remove(playerId);
        }
    }

    public static void clearPlayer(UUID playerId) {
        if (playerId == null) return;
        DISABLED_IDS.remove(playerId);
        DISABLED_KINDS.remove(playerId);
    }

    /**
     * 清除所有玩家的禁用记录（包括离线玩家）。
     */
    public static void clearAll() {
        DISABLED_IDS.clear();
        DISABLED_KINDS.clear();
    }

    public static Map<String, ResourceLocation> getDisabledIds(UUID playerId) {
        if (playerId == null) return Collections.emptyMap();
        Map<String, ResourceLocation> map = DISABLED_IDS.get(playerId);
        if (map == null || map.isEmpty()) return Collections.emptyMap();

        Map<String, ResourceLocation> copy = new HashMap<>(map);
        Set<ResourceLocation> kinds = DISABLED_KINDS.get(playerId);
        if (kinds == null || kinds.isEmpty()) return Collections.unmodifiableMap(copy);

        copy.entrySet().removeIf(e -> kinds.contains(e.getValue()));
        return Collections.unmodifiableMap(copy);
    }

    public static Set<ResourceLocation> getDisabledKinds(UUID playerId) {
        if (playerId == null) return Collections.emptySet();
        Set<ResourceLocation> set = DISABLED_KINDS.get(playerId);
        return set == null ? Collections.emptySet() : Collections.unmodifiableSet(set);
    }

    public static void replaceSnapshot(UUID playerId,
                                       Map<String, ResourceLocation> ids,
                                       Set<ResourceLocation> kinds) {
        if (playerId == null) return;
        Set<ResourceLocation> normalizedKinds = ConcurrentHashMap.newKeySet();
        if (kinds != null) normalizedKinds.addAll(kinds);

        if (ids == null || ids.isEmpty()) {
            DISABLED_IDS.remove(playerId);
        } else {
            Map<String, ResourceLocation> normalizedIds = new ConcurrentHashMap<>(ids);
            normalizedIds.entrySet().removeIf(e -> normalizedKinds.contains(e.getValue()));
            if (normalizedIds.isEmpty()) {
                DISABLED_IDS.remove(playerId);
            } else {
                DISABLED_IDS.put(playerId, normalizedIds);
            }
        }
        if (normalizedKinds.isEmpty()) {
            DISABLED_KINDS.remove(playerId);
        } else {
            DISABLED_KINDS.put(playerId, normalizedKinds);
        }
    }
}