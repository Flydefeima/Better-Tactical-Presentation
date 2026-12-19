package com.feima.btp.client.tilt;

import com.feima.btp.config.BTPConfig;
import com.feima.btp.util.BTPTipsHelper;
import com.feima.btp.util.InputHelper;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.network.message.ClientMessagePlayerZoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

import static com.feima.btp.client.BTPEventHandler.HOLD_TILT_KEY;
import static com.feima.btp.client.BTPEventHandler.TOGGLE_TILT_KEY;

public final class ZoomStageTiltMode implements TiltMode {

    public static final ZoomStageTiltMode INSTANCE = new ZoomStageTiltMode();

    private boolean zoomStageSelected = false;
    private boolean wasScreenOpen = false;

    private ZoomStageTiltMode() {}

    public boolean isZoomStageSelected() {
        return zoomStageSelected;
    }

    public void setZoomStageSelected(boolean zoomStageSelected) {
        this.zoomStageSelected = zoomStageSelected;
    }

    @Override
    public String id() {
        return "zoom_stage";
    }

    @Override
    public void onKeyInput(Minecraft mc, LocalPlayer player, int keyCode, int action) {
    }

    @Override
    public boolean onMouseInput(Minecraft mc, LocalPlayer player, int button, int action) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;
        if (TiltController.isHoldActive()) return false;
        if (!zoomStageSelected) return false;

        if (action == GLFW.GLFW_PRESS) {
            if (!TiltController.isTilting()) {
                TiltController.enterTilt(false);
            }
            return true;
        }
        if (action == GLFW.GLFW_RELEASE) {
            if (TiltController.isTilting()) {
                TiltController.exitTilt();
            }
            return true;
        }
        return false;
    }

    @Override
    public void onClientTick(Minecraft mc, LocalPlayer player) {
        while (TOGGLE_TILT_KEY.consumeClick()) {}
        while (HOLD_TILT_KEY.consumeClick()) {}

        if (TiltController.isHoldActive()) return;

        if (mc.screen != null) {
            wasScreenOpen = true;
            if (TiltController.isTilting()) {
                TiltController.exitTilt();
            }
            return;
        }

        // 仅在 GUI 刚关闭的第一帧检测恢复
        if (wasScreenOpen) {
            wasScreenOpen = false;
            if (InputHelper.isPhysicalRightPressed() && TiltController.isHoldingGun(player)) {
                if (zoomStageSelected && !TiltController.isTilting()) {
                    TiltController.enterTilt(false);
                } else if (!zoomStageSelected) {
                    TiltController.restoreAim(player);
                }
            }
        }

        if (zoomStageSelected && !TiltController.isHoldingGun(player)) {
            forceReset();
            return;
        }

        if (zoomStageSelected) {
            AimKey.AIM_KEY.setDown(false);
            IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
            if (op.isAim()) {
                op.aim(false);
            }
        }
    }

    @Override
    public void onGunChanged(Minecraft mc, LocalPlayer player, boolean rightButtonDown) {
        if (rightButtonDown) {
            if (zoomStageSelected && !TiltController.isTilting()) {
                TiltController.enterTilt(false);
            } else if (!zoomStageSelected) {
                TiltController.restoreAim(player);
            }
        }
    }

    @Override
    public void reset() {
        zoomStageSelected = false;
        wasScreenOpen = false;
    }

    @Override
    public void onHoldKeyReleased(LocalPlayer player) {
        if (!InputHelper.isPhysicalRightPressed()) return;
        if (!TiltController.isHoldingGun(player)) return;

        if (zoomStageSelected) {
            TiltController.enterTilt(false);
        } else {
            TiltController.restoreAim(player);
        }
    }

    public boolean tryHandleZoomAsTilt() {
        if (TiltController.isHoldActive()) return false;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return false;
        if (mc.screen != null) return false;
        if (!TiltController.isHoldingGun(player)) return false;
        if (!TiltController.canTiltOnGun(player.getMainHandItem())) return false;

        if (zoomStageSelected) {
            exitZoomStage(player);
            float firstZoom = getFirstZoom(player);
            if (firstZoom >= 0) {
                BTPTipsHelper.sendZoomHintMessage(player, firstZoom);
            }
            return true;
        }

        if (!isAtLastZoomStage(player)) return false;

        enterZoomStage(player);
        BTPTipsHelper.sendZoomStageEnterMessage(player);
        return true;
    }

    public static float getFirstZoom(LocalPlayer player) {
        if (player == null) return -1f;
        ItemStack gun = player.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return -1f;

        ResourceLocation scopeId = iGun.getAttachmentId(gun, AttachmentType.SCOPE);
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            scopeId = iGun.getBuiltInAttachmentId(gun, AttachmentType.SCOPE);
        }
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            return 1.0f;
        }

        Optional<ClientAttachmentIndex> idx = TimelessAPI.getClientAttachmentIndex(scopeId);
        if (idx.isEmpty()) return -1f;
        float[] zooms = idx.get().getZoom();
        if (zooms == null || zooms.length == 0) return -1f;
        return zooms[0];
    }

    public static float getNextZoom(LocalPlayer player) {
        if (player == null) return -1f;
        ItemStack gun = player.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return -1f;

        ResourceLocation scopeId = iGun.getAttachmentId(gun, AttachmentType.SCOPE);
        boolean builtin = false;
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            scopeId = iGun.getBuiltInAttachmentId(gun, AttachmentType.SCOPE);
            builtin = true;
        }
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            return -1f;
        }
        if (builtin) {
            return -1f;
        }

        Optional<ClientAttachmentIndex> idx = TimelessAPI.getClientAttachmentIndex(scopeId);
        if (idx.isEmpty()) return -1f;
        float[] zooms = idx.get().getZoom();
        if (zooms == null || zooms.length <= 1) return -1f;

        int current = AttachmentItemDataAccessor.getZoomNumberFromTag(
                iGun.getAttachmentTag(gun, AttachmentType.SCOPE));
        int next = (current + 1) % zooms.length;
        return zooms[next];
    }

    public static void showNextZoomHint(LocalPlayer player) {
        float nextZoom = getNextZoom(player);
        if (nextZoom < 0) return;
        BTPTipsHelper.sendZoomHintMessage(player, nextZoom);
    }

    private boolean isAtLastZoomStage(LocalPlayer player) {
        ItemStack gun = player.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return false;

        ResourceLocation scopeId = iGun.getAttachmentId(gun, AttachmentType.SCOPE);
        boolean builtin = false;
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            scopeId = iGun.getBuiltInAttachmentId(gun, AttachmentType.SCOPE);
            builtin = true;
        }
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            return true;
        }

        Optional<ClientAttachmentIndex> idx = TimelessAPI.getClientAttachmentIndex(scopeId);
        if (idx.isEmpty()) return false;
        float[] zooms = idx.get().getZoom();
        if (zooms == null || zooms.length <= 1) {
            return true;
        }

        int current = builtin
                ? 0
                : AttachmentItemDataAccessor.getZoomNumberFromTag(
                        iGun.getAttachmentTag(gun, AttachmentType.SCOPE));
        return (current % zooms.length) == zooms.length - 1;
    }

    private void enterZoomStage(LocalPlayer player) {
        zoomStageSelected = true;
        if (InputHelper.isPhysicalRightPressed()) {
            TiltController.enterTilt(false);
        }
    }

    private void exitZoomStage(LocalPlayer player) {
        zoomStageSelected = false;

        if (TiltController.isTilting()) {
            TiltController.exitTilt();
        }

        IClientPlayerGunOperator op = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean wasAim = op.isAim();

        if (!wasAim) {
            op.aim(true);
            AimKey.AIM_KEY.setDown(true);
        }

        com.tacz.guns.network.NetworkHandler.CHANNEL
                .sendToServer(new ClientMessagePlayerZoom());

        if (!wasAim && !InputHelper.isPhysicalRightPressed()) {
            op.aim(false);
            AimKey.AIM_KEY.setDown(false);
        }
    }

    private void forceReset() {
        zoomStageSelected = false;
        TiltController.forceReset();
    }
}