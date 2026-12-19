package com.feima.btp.client.animation;

import com.feima.btp.BTPLog;
import com.feima.btp.BTPMod;
import com.feima.btp.client.TiltStateManager;
import com.feima.btp.client.tilt.TiltController;
import com.feima.btp.config.BTPConfig;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.compat.playeranimator.PlayerAnimatorCompat;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BTPAnimator {

    private static final int BTP_LAYER_PRIORITY = 110;
    private static final ResourceLocation BTP_LAYER = BTPMod.BTP_LOOP_LAYER;

    private static final long FIRE_ANIMATION_DURATION_MS = 350;
    private static final long FIRE_LOOP_RESUME_LEAD_MS = 50;

    private static final TiltAnimState STATE = new TiltAnimState();
    private static final Map<UUID, TiltAnimNames.GunKind> REMOTE_KINDS = new HashMap<>();

    private enum GunKindState { NONE, PISTOL, RIFLE }

    private static GunKindState lastGunKindState = GunKindState.NONE;
    private static boolean lastFrameProne = false;
    private static long fireStartNs = 0L;

    public static boolean isTiltAnimationActive() {
        return STATE.isAnimActive();
    }

    public static boolean isFireAnimationActive() {
        return STATE.isFiring();
    }

    public static void registerAnimationLayers() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                BTP_LAYER,
                BTP_LAYER_PRIORITY,
                player -> {
                    BTPAnimationLayer layer = new BTPAnimationLayer(null, TiltAdjust.getModifier(player));
                    layer.setAnimation(IdentityAnimation.INSTANCE);
                    return layer;
                }
        );
    }

    public static void clearRemoteKind(UUID playerId) {
        if (playerId != null) {
            REMOTE_KINDS.remove(playerId);
        }
    }

    public static void resetState() {
        STATE.resetAll();
        lastFrameProne = false;
        lastGunKindState = GunKindState.NONE;
        fireStartNs = 0L;
        TiltAdjust.setApplying(false);
        REMOTE_KINDS.clear();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!BTPMod.isPlayerAnimatorLoaded) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;

        LocalPlayer local = mc.player;

        if (local != null && !mc.options.getCameraType().isFirstPerson()) {
            tickLocal(local, mc);
        }

        if (mc.level != null) {
            for (Player other : mc.level.players()) {
                if (other == local) continue;
                if (other instanceof AbstractClientPlayer acp) {
                    tickRemote(acp);
                }
            }
        }
    }

    private static void tickLocal(LocalPlayer player, Minecraft mc) {
        ModifierLayer<IAnimation> layer = TiltLayerController.getLayer(player, BTP_LAYER);
        if (layer == null) return;

        if (!PlayerAnimatorCompat.canPlayAnimation(player)) {
            hardClear(layer);
            return;
        }

        if (IGun.mainHandHoldGun(player)
                && !TiltController.canTiltOnGun(player.getMainHandItem())) {
            hardClear(layer);
            return;
        }

        if (TiltController.isHoldingTiltAndAiming()) {
            hardClear(layer);
            return;
        }

        boolean isProne = isProne(player);
        STATE.onProneChanged(lastFrameProne, isProne);
        lastFrameProne = isProne;

        if (STATE.tickProneTransition() || isProne) {
            hardClear(layer);
            return;
        }

        if (!BTPConfig.breakSprint && player.isSprinting()) {
            hardClear(layer);
            return;
        }

        IGunOperator gunOperator = IGunOperator.fromLivingEntity(player);
        if (gunOperator.getSynReloadState().getStateType().isReloading()) {
            hardClear(layer);
            return;
        }

        GunKindState currentKind = getGunKindState(player.getMainHandItem());
        if (currentKind != lastGunKindState) {
            GunKindState prevKind = lastGunKindState;
            lastGunKindState = currentKind;

            boolean wasGun = prevKind != GunKindState.NONE;
            boolean isGun = currentKind != GunKindState.NONE;

            if (wasGun && isGun) {
                if (TiltController.isTilting() || shouldPlayCrouchTilt(player)) {
                    reloadTiltAnimation(player, layer);
                }
            } else if (isGun || wasGun) {
                if (TiltController.isTilting() || shouldPlayCrouchTilt(player)) {
                    hardClear(layer);
                    return;
                }
            }
        }

        tickFireLifecycle(player, layer);

        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        boolean isTilting = TiltController.isTilting();
        boolean isCrouchTilt = shouldPlayCrouchTilt(player);

        if (isCrouchTilt && !isTilting) {
            boolean isAiming = operator.isAim() || AimKey.AIM_KEY.isDown();
            if (isAiming) {
                TiltAdjust.setApplying(false);
                layer.setAnimation(IdentityAnimation.INSTANCE);
                STATE.reset();
            } else {
                TiltLayerController.enter(player, layer, STATE);
            }
        } else if (isTilting) {
            TiltLayerController.enter(player, layer, STATE);
        } else {
            TiltLayerController.exitOrIdle(player, layer, STATE);
        }
    }

    private static void reloadTiltAnimation(LocalPlayer player, ModifierLayer<IAnimation> layer) {
        if (STATE.isFiring()) return;
        if (!BTPConfig.enableThirdPersonTiltAnimation) return;

        TiltAnimNames.GunKind kind = TiltAnimNames.forGun(player.getMainHandItem());
        KeyframeAnimationPlayer loopPlayer = AnimationRegistry.player(kind.fileId(), kind.loop());
        if (loopPlayer == null) return;

        TiltAdjust.setApplying(true);

        AbstractFadeModifier fade = AbstractFadeModifier.standardFadeIn(
                TiltLayerController.fadeTicks(), Ease.INOUTSINE);
        layer.replaceAnimationWithFade(fade, loopPlayer);
        STATE.markTilting();
    }

    private static GunKindState getGunKindState(ItemStack stack) {
        if (stack.isEmpty()) return GunKindState.NONE;
        if (IGun.getIGunOrNull(stack) == null) return GunKindState.NONE;
        return TiltAnimNames.isPistol(stack) ? GunKindState.PISTOL : GunKindState.RIFLE;
    }

    private static void tickRemote(AbstractClientPlayer player) {
        ModifierLayer<IAnimation> layer = TiltLayerController.getLayer(player, BTP_LAYER);
        if (layer == null) return;

        if (!PlayerAnimatorCompat.canPlayAnimation(player)) {
            REMOTE_KINDS.remove(player.getUUID());
            IAnimation current = layer.getAnimation();
            if (current != null && current != IdentityAnimation.INSTANCE) {
                AbstractFadeModifier fade = AbstractFadeModifier.standardFadeIn(
                        TiltLayerController.fadeTicks(), Ease.INOUTSINE);
                layer.replaceAnimationWithFade(fade, IdentityAnimation.INSTANCE);
            }
            return;
        }

        IAnimation current = layer.getAnimation();
        if (IGun.mainHandHoldGun(player)
                && !TiltController.canTiltOnGun(player.getMainHandItem())) {
            REMOTE_KINDS.remove(player.getUUID());
            if (current != null && current != IdentityAnimation.INSTANCE) {
                layer.setAnimation(IdentityAnimation.INSTANCE);
            }
            return;
        }

        boolean shouldTilt = TiltStateManager.isTilting(player);
        if (shouldTilt) {
            TiltAnimNames.GunKind want = TiltAnimNames.forGun(player.getMainHandItem());
            TiltAnimNames.GunKind have = REMOTE_KINDS.get(player.getUUID());

            boolean needReload = current == null
                    || current == IdentityAnimation.INSTANCE
                    || !current.isActive()
                    || want != have;

            if (needReload) {
                KeyframeAnimationPlayer loopPlayer = AnimationRegistry.player(want.fileId(), want.loop());
                if (loopPlayer != null) {
                    AbstractFadeModifier fade = AbstractFadeModifier.standardFadeIn(
                            TiltLayerController.fadeTicks(), Ease.INOUTSINE);
                    layer.replaceAnimationWithFade(fade, loopPlayer);
                    REMOTE_KINDS.put(player.getUUID(), want);
                }
            }
        } else {
            REMOTE_KINDS.remove(player.getUUID());
            if (current != null && current != IdentityAnimation.INSTANCE) {
                AbstractFadeModifier fade = AbstractFadeModifier.standardFadeIn(
                        TiltLayerController.fadeTicks(), Ease.INOUTSINE);
                layer.replaceAnimationWithFade(fade, IdentityAnimation.INSTANCE);
            }
        }
    }

    // 修复 #12：改用 GunFireEvent 使其与 TaCZ 的开火音效同步
    @SubscribeEvent
    public static void onGunFire(GunFireEvent event) {
        if (event.getLogicalSide().isServer()) return;
        if (!BTPMod.isPlayerAnimatorLoaded) return;

        LivingEntity shooter = event.getShooter();
        if (!(shooter instanceof LocalPlayer player)) return;
        if (player != Minecraft.getInstance().player) return;
        if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;

        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (operator.isAim()) return;

        boolean shouldPlayShoot = TiltController.isTilting() || shouldPlayCrouchTilt(player);
        if (!shouldPlayShoot) return;
        if (!BTPConfig.breakSprint && player.isSprinting()) return;

        playFire(player);
    }

    @SubscribeEvent
    public static void onGunReload(GunReloadEvent event) {
        if (event.getLogicalSide().isServer()) return;
        if (!BTPMod.isPlayerAnimatorLoaded) return;

        LivingEntity shooter = event.getEntity();
        if (!(shooter instanceof LocalPlayer player)) return;
        if (player != Minecraft.getInstance().player) return;

        ModifierLayer<IAnimation> layer = TiltLayerController.getLayer(player, BTP_LAYER);
        if (layer == null) return;
        hardClear(layer);
    }

    private static void hardClear(ModifierLayer<IAnimation> layer) {
        TiltAdjust.setApplying(false);
        layer.setAnimation(IdentityAnimation.INSTANCE);
        STATE.reset();
        fireStartNs = 0L;
    }

    private static void playFire(LocalPlayer player) {
        ModifierLayer<IAnimation> layer = TiltLayerController.getLayer(player, BTP_LAYER);
        if (layer == null) return;
        if (!STATE.isAnimActive()) return;

        TiltAnimNames.GunKind kind = TiltAnimNames.forGun(player.getMainHandItem());
        KeyframeAnimationPlayer firePlayer = AnimationRegistry.player(kind.fileId(), kind.fire());
        if (firePlayer == null) return;

        TiltAdjust.setApplying(true);
        layer.setAnimation(firePlayer);
        STATE.markFiring();
        fireStartNs = System.nanoTime();
    }

    private static void tickFireLifecycle(LocalPlayer player, ModifierLayer<IAnimation> layer) {
        if (!STATE.isFiring()) return;

        long elapsedMs = (System.nanoTime() - fireStartNs) / 1_000_000L;
        if (elapsedMs < FIRE_ANIMATION_DURATION_MS - FIRE_LOOP_RESUME_LEAD_MS) return;

        TiltAnimNames.GunKind kind = TiltAnimNames.forGun(player.getMainHandItem());
        KeyframeAnimationPlayer loopPlayer = AnimationRegistry.player(kind.fileId(), kind.loop());
        if (loopPlayer != null) {
            layer.setAnimation(loopPlayer);
            STATE.markTilting();
        } else {
            hardClear(layer);
        }
    }

    private static boolean shouldPlayCrouchTilt(LocalPlayer player) {
        return !BTPConfig.disableVanillaCrouchTilt
                && player.isCrouching()
                && IGun.mainHandHoldGun(player)
                && TiltController.canTiltOnGun(player.getMainHandItem());
    }

    private static boolean isProne(LocalPlayer player) {
        if (player == null) return false;
        return player.getPose() == Pose.SWIMMING && !player.isSwimming();
    }
}