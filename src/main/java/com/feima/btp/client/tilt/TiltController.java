package com.feima.btp.client.tilt;

import com.feima.btp.BTPMod;
import com.feima.btp.client.compat.ClientNetworkHelper;
import com.feima.btp.config.BTPConfig;
import com.feima.btp.config.TiltTriggerMode;
import com.feima.btp.network.ServerboundTiltPacket;
import com.feima.btp.network.TiltStateStorage;
import com.feima.btp.util.InputHelper;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;

@EventBusSubscriber(modid = BTPMod.MOD_ID, value = Dist.CLIENT)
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

    private TiltController() {}

    public static boolean isTilting() {
        if (!tilting) return false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        return IGun.mainHandHoldGun(player);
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
        if (player == null) return;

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
        sendTiltStateToServer(true);
    }

    public static void exitTilt() {
        if (!tilting) return;
        tilting = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            TiltStateStorage.setTiltState(player.getUUID(), false);
        }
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
            op.aim(false);
        }
        if (AimKey.AIM_KEY.isDown()) {
            AimKey.AIM_KEY.setDown(false);
        }
    }

    private static void sendTiltStateToServer(boolean state) {
        if (Minecraft.getInstance().player == null) return;
        if (!ClientNetworkHelper.isServerPresent()) return;
        PacketDistributor.sendToServer(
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

        if (!isHoldingGun(player)) {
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

    @SubscribeEvent
    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TiltMode mode = ensureMode();
        if (mode != null) {
            mode.reset();
        }
        holdActive = false;
        forceReset();
        activeMode = null;
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (handleHoldKey(mc, player, event.getKey(), event.getAction(), false)) return;

        if (mc.screen != null) return;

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

        TiltMode mode = ensureMode();
        if (mode == null) return;
        if (mode.onMouseInput(mc, player, event.getButton(), event.getAction())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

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