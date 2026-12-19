package com.feima.btp.client.tilt;

import com.feima.btp.BTPLog;
import com.feima.btp.BTPMod;
import com.feima.btp.client.compat.ClientNetworkHelper;
import com.feima.btp.client.hud.ZoomHintOverlay;
import com.feima.btp.client.compat.TaCZLabsCompat;
import com.feima.btp.config.BTPConfig;
import com.feima.btp.config.TiltTriggerMode;
import com.feima.btp.network.GunTiltDisabledStorage;
import com.feima.btp.network.NetworkHandler;
import com.feima.btp.network.ServerboundTiltPacket;
import com.feima.btp.network.ServerboundGunTiltDisabledPacket;
import com.feima.btp.network.TiltStateStorage;
import com.feima.btp.util.InputHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_GUN_TILT_DISABLE_KEY;

@Mod.EventBusSubscriber(modid = BTPMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TiltController {

    public static final ScheduledExecutorService SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "BTP-TiltTimer");
                t.setDaemon(true);
                return t;
            });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (SCHEDULER.isShutdown()) return;
            SCHEDULER.shutdown();
            try {
                if (!SCHEDULER.awaitTermination(100, TimeUnit.MILLISECONDS)) {
                    SCHEDULER.shutdownNow();
                }
            } catch (InterruptedException e) {
                SCHEDULER.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }, "BTP-TiltTimer-Shutdown"));
    }

    private static boolean tilting = false;
    private static boolean wasAimingBeforeTilt = false;
    private static TiltMode activeMode = null;
    private static boolean holdActive = false;

    private static String lastGunId = null;
    private static ResourceLocation lastGunResourceId = null;
    private static final Map<String, GunState> GUN_STATES = new HashMap<>();

    /** Throttle for "aim forced while tilting" logs so they don't spam every tick. */
    private static long lastAimOverrideLogNs = 0L;
    private static final long AIM_OVERRIDE_LOG_COOLDOWN_NS = 500_000_000L; // 0.5s

    public static class GunState {
        public boolean tilting = false;
        public int defaultMode = 0;
        public boolean zoomStageSelected = false;
    }

    private TiltController() {}

    public static boolean isTilting() {
        if (!tilting) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !IGun.mainHandHoldGun(player)) return false;
        return canTiltOnGun(player.getMainHandItem());
    }

    public static boolean canTiltOnGun(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IGun iGun)) {
            return false;
        }
        if (BTPConfig.forceTiltOnAllGuns) return true;

        return TimelessAPI.getCommonGunIndex(iGun.getGunId(stack))
                .map(index -> index.getGunData() != null && index.getGunData().canSlide())
                .orElse(false);
    }

    public static boolean getWasAimingBeforeTilt() {
        return wasAimingBeforeTilt;
    }

    public static boolean isHoldActive() {
        return holdActive;
    }

    public static boolean isHoldingTiltAndAiming() {
        if (!holdActive) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        return operator.isAim() || AimKey.AIM_KEY.isDown();
    }

    public static boolean isZoomStageMode() {
        return ensureMode() == ZoomStageTiltMode.INSTANCE;
    }

    public static void enterTilt(boolean recordAim) {
        if (tilting) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null
                || !canTiltOnGun(player.getMainHandItem())
                || isGunTiltDisabled(player, player.getMainHandItem())) return;

        if (recordAim) {
            wasAimingBeforeTilt = IClientPlayerGunOperator.fromLocalPlayer(player).isAim();
        }

        if (BTPConfig.breakSprint) {
            player.setSprinting(false);
        }
        IClientPlayerGunOperator.fromLocalPlayer(player).aim(false);
        AimKey.AIM_KEY.setDown(false);
        tilting = true;
        TiltStateStorage.setTiltState(player.getUUID(), true);
        TaCZLabsCompat.suppressCrosshair();
        sendTiltStateToServer(true);
    }

    public static void exitTilt() {
        if (!tilting) return;
        tilting = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            TiltStateStorage.setTiltState(player.getUUID(), false);
        }
        TaCZLabsCompat.restoreCrosshair();
        sendTiltStateToServer(false);
    }

    public static void forceReset() {
        boolean wasTilting = tilting;
        tilting = false;
        holdActive = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            TiltStateStorage.setTiltState(player.getUUID(), false);
        }
        if (wasTilting) {
            sendTiltStateToServer(false);
        }
        wasAimingBeforeTilt = false;
        TaCZLabsCompat.restoreCrosshair();
    }

    public static void restoreAim(LocalPlayer player) {
        if (player == null) return;
        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (!op.isAim()) {
            op.aim(true);
            AimKey.AIM_KEY.setDown(true);
        }
    }

    public static void cancelAim(LocalPlayer player) {
        if (player == null) return;
        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (op.isAim()) {
            op.aim(false);
            AimKey.AIM_KEY.setDown(false);
        }
    }

    public static boolean isHoldingGun(LocalPlayer player) {
        if (player == null) return false;
        return IGun.mainHandHoldGun(player);
    }

    public static void releaseUseInput() {
        Minecraft.getInstance().options.keyUse.setDown(false);
    }

    private static void suppressAimIfTilting(LocalPlayer player) {
        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (op.isAim()) {
            long now = System.nanoTime();
            if (now - lastAimOverrideLogNs > AIM_OVERRIDE_LOG_COOLDOWN_NS) {
                BTPLog.LOGGER.warn("BTP: 玩家处于据枪状态，但检测到异常瞄准（Aim）状态，已强制取消。可能是枪包或环境触发了错误逻辑。");
                lastAimOverrideLogNs = now;
            }
            op.aim(false);
        }
        if (AimKey.AIM_KEY.isDown()) {
            AimKey.AIM_KEY.setDown(false);
        }
    }

    private static void sendTiltStateToServer(boolean state) {
        if (Minecraft.getInstance().player == null) return;
        if (!ClientNetworkHelper.isServerPresent()) return;
        NetworkHandler.CHANNEL.sendToServer(
                new ServerboundTiltPacket(state, (float) BTPConfig.tiltSpreadMultiplier)
        );
    }

    private static TiltMode modeFor(TiltTriggerMode trigger) {
        return switch (trigger) {
            case DEFAULT -> DefaultTiltMode.INSTANCE;
            case LONG_PRESS -> LongPressTiltMode.INSTANCE;
            case ZOOM_STAGE -> ZoomStageTiltMode.INSTANCE;
            case NONE -> null;
        };
    }

    private static TiltMode determineMode() {
        return modeFor(BTPConfig.tiltTriggerMode);
    }

    private static TiltMode ensureMode() {
        if (activeMode == null) {
            activeMode = determineMode();
        }
        return activeMode;
    }

    public static boolean tryHandleZoomAsTilt() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !canTiltOnGun(player.getMainHandItem())) return false;
        if (ensureMode() != ZoomStageTiltMode.INSTANCE) return false;
        return ZoomStageTiltMode.INSTANCE.tryHandleZoomAsTilt();
    }

    private static boolean handleHoldKey(Minecraft mc, LocalPlayer player,
                                         int keyOrButton, int action, boolean isMouseEvent) {
        if (!BTPConfig.enableHoldTilt) return false;

        InputConstants.Key bound = HOLD_TILT_KEY.getKey();
        boolean boundIsMouse = bound.getType() == InputConstants.Type.MOUSE;
        if (boundIsMouse != isMouseEvent) return false;

        if (keyOrButton != bound.getValue()) return false;

        if (action != GLFW.GLFW_PRESS && action != GLFW.GLFW_RELEASE) return false;

        while (HOLD_TILT_KEY.consumeClick()) {}

        if (!isHoldingGun(player)
                || !canTiltOnGun(player.getMainHandItem())
                || isGunTiltDisabled(player, player.getMainHandItem())) {
            if (holdActive) {
                holdActive = false;
                exitTilt();
                return true;
            }
            return false;
        }

        if (action == GLFW.GLFW_PRESS) {
            if (mc.screen != null) return false;
            if (!holdActive) {
                holdActive = true;
                enterTilt(true);
                return true;
            }
            return false;
        }

        if (holdActive) {
            holdActive = false;
            exitTilt();
            TiltMode mode = ensureMode();
            if (mode != null) {
                mode.onHoldKeyReleased(player);
            } else if (InputHelper.isPhysicalRightPressed()) {
                restoreAim(player);
            }
            return mc.screen == null;
        }
        return false;
    }

    public static String getGunUUID(ItemStack stack) {
        return GunTiltDisabledStorage.getOrCreateGunId(stack);
    }

    private static ResourceLocation getGunResourceId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IGun iGun)) {
            return null;
        }
        return iGun.getGunId(stack);
    }

    public static boolean isGunTiltDisabled(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof IGun)) return false;
        String gunShortId = GunTiltDisabledStorage.getOrCreateGunId(stack);
        ResourceLocation gunId = GunTiltDisabledStorage.getGunId(stack);
        return GunTiltDisabledStorage.isDisabled(player.getUUID(), gunShortId, gunId);
    }

    public static boolean isGunTiltDisabled(ItemStack stack) {
        return isGunTiltDisabled(Minecraft.getInstance().player, stack);
    }

    private static void toggleCurrentGunTiltDisabled(LocalPlayer player) {
        if (player == null) return;
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof IGun)) return;

        String gunShortId = GunTiltDisabledStorage.getOrCreateGunId(stack);
        ResourceLocation gunId = GunTiltDisabledStorage.getGunId(stack);
        if (gunShortId == null || gunId == null) return;

        boolean kindMode = BTPConfig.toggleGunTiltDisableKind;
        boolean currentlyDisabled = kindMode
                ? GunTiltDisabledStorage.isKindDisabled(player.getUUID(), gunId)
                : GunTiltDisabledStorage.isIdDisabled(player.getUUID(), gunShortId);

        if (!kindMode && GunTiltDisabledStorage.isKindDisabled(player.getUUID(), gunId)) {
            return;
        }

        boolean newState = !currentlyDisabled;

        if (ClientNetworkHelper.isServerPresent()) {
            NetworkHandler.CHANNEL.sendToServer(
                    new ServerboundGunTiltDisabledPacket(newState, gunShortId, gunId, kindMode));
        } else {
            if (newState) {
                if (kindMode) {
                    GunTiltDisabledStorage.disableKind(player.getUUID(), gunId);
                } else {
                    GunTiltDisabledStorage.disableId(player.getUUID(), gunShortId, gunId);
                }
            } else {
                if (kindMode) {
                    GunTiltDisabledStorage.removeKind(player.getUUID(), gunId);
                } else {
                    GunTiltDisabledStorage.removeId(player.getUUID(), gunShortId);
                }
            }
        }

        if (newState) {
            holdActive = false;
            if (activeMode != null) activeMode.reset();
            forceReset();
        }

        player.displayClientMessage(
                Component.translatable(newState
                        ? "message.btp.gun_tilt_disabled"
                        : "message.btp.gun_tilt_enabled"),
                true
        );
    }

    private static void saveStateToGun(String shortId) {
        if (shortId == null) return;
        GunState state = new GunState();
        state.tilting = tilting;
        if (activeMode instanceof DefaultTiltMode dm) {
            state.defaultMode = dm.getMode();
        }
        if (activeMode instanceof ZoomStageTiltMode zm) {
            state.zoomStageSelected = zm.isZoomStageSelected();
        }
        GUN_STATES.put(shortId, state);
    }

    private static void restoreStateFromGun(String shortId, LocalPlayer player) {
        if (shortId == null) return;
        GunState state = GUN_STATES.get(shortId);
        if (state != null && isHoldingGun(player) && canTiltOnGun(player.getMainHandItem())) {
            if (activeMode instanceof DefaultTiltMode dm) {
                dm.setMode(state.defaultMode);
            }
            if (activeMode instanceof ZoomStageTiltMode zm) {
                zm.setZoomStageSelected(state.zoomStageSelected);
            }
            if (state.tilting) {
                enterTilt(false);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TiltMode mode = ensureMode();
        if (mode != null) {
            mode.reset();
        }
        holdActive = false;
        forceReset();
        activeMode = null;
        GUN_STATES.clear();
        lastGunId = null;
        lastGunResourceId = null;
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (handleHoldKey(mc, player, event.getKey(), event.getAction(), false)) return;

        if (mc.screen != null) return;

        if (isGunTiltDisabled(player, player.getMainHandItem())) return;
        if (!canTiltOnGun(player.getMainHandItem())) return;

        TiltMode mode = ensureMode();
        if (mode == null) return;
        mode.onKeyInput(mc, player, event.getKey(), event.getAction());
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (handleHoldKey(mc, player, event.getButton(), event.getAction(), true)) {
            event.setCanceled(true);
            return;
        }

        if (mc.screen != null) return;
        if (isGunTiltDisabled(player, player.getMainHandItem())) return;
        if (!canTiltOnGun(player.getMainHandItem())) return;

        TiltMode mode = ensureMode();
        if (mode == null) return;
        if (mode.onMouseInput(mc, player, event.getButton(), event.getAction())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        ItemStack stack = player.getMainHandItem();
        String currentId = getGunUUID(stack);
        ResourceLocation currentResourceId = getGunResourceId(stack);

        boolean actuallySwitchedGun = false;
        if (!Objects.equals(lastGunId, currentId)) {
            if (Objects.equals(lastGunResourceId, currentResourceId)) {
                lastGunId = currentId;
            } else {
                actuallySwitchedGun = true;
            }
        } else if (!Objects.equals(lastGunResourceId, currentResourceId)) {
            actuallySwitchedGun = true;
        }

        if (actuallySwitchedGun) {
            if (lastGunId != null) {
                saveStateToGun(lastGunId);
            }
            lastGunId = currentId;
            lastGunResourceId = currentResourceId;

            if (activeMode == null) {
                activeMode = determineMode();
            }

            if (activeMode != null) {
                activeMode.reset();
            }
            forceReset();

            boolean currentGunCanTilt = canTiltOnGun(player.getMainHandItem());
            if (BTPConfig.rememberTiltStatePerGun && currentGunCanTilt
                    && activeMode != LongPressTiltMode.INSTANCE) {
                restoreStateFromGun(currentId, player);
            }

            boolean rightButtonDown = InputHelper.isPhysicalRightPressed();
            if (activeMode != null) {
                activeMode.onGunChanged(mc, player, currentGunCanTilt && rightButtonDown);
            }
            if (!currentGunCanTilt && rightButtonDown && isHoldingGun(player)
                    && activeMode != LongPressTiltMode.INSTANCE) {
                restoreAim(player);
            }
        }

        while (TOGGLE_GUN_TILT_DISABLE_KEY.consumeClick()) {
            toggleCurrentGunTiltDisabled(player);
        }

        if (isGunTiltDisabled(player, player.getMainHandItem())) {
            holdActive = false;
            if (activeMode != null) activeMode.reset();
            if (tilting) forceReset();
            ZoomHintOverlay.clearTiltHints();
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
            return;
        }

        if (!canTiltOnGun(player.getMainHandItem())) {
            holdActive = false;
            if (activeMode != null) activeMode.reset();
            if (tilting) forceReset();
            ZoomHintOverlay.clearTiltHints();
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
            return;
        }

        if (!BTPConfig.enableHoldTilt && holdActive) {
            holdActive = false;
            exitTilt();
            TiltMode mode = ensureMode();
            if (mode != null) {
                mode.onHoldKeyReleased(player);
            }
        }

        TiltMode desiredMode = determineMode();

        if (activeMode != desiredMode) {
            if (activeMode != null) {
                activeMode.reset();
            }
            holdActive = false;
            forceReset();
            activeMode = desiredMode;
        }

        if (activeMode != null) {
            activeMode.onClientTick(mc, player);
        } else {
            while (TOGGLE_TILT_KEY.consumeClick()) {}
            while (HOLD_TILT_KEY.consumeClick()) {}
        }

        if (tilting) {
            suppressAimIfTilting(player);
        }

        if (tilting && !isHoldingGun(player)) {
            forceReset();
        }
    }
}