package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-pressure grapple Mk.II: 48 m reach and a 1.8x reel for 120 mB. It may
 * be recast up to two times in the air (three leaps total) before landing;
 * the counter resets on the ground. While reeling the server-side flight-kick
 * counter is cleared so {@code allow-flight=false} servers do not kick.
 */
public class HighPressureGrappleItem extends SteamGrappleItem {

    /** Pull speed cap of the Mk.II, blocks per tick. */
    public static final double MAX_PULL_SPEED_MK2 = MAX_PULL_SPEED * EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_REEL_MULT;

    /**
     * Server-side air recast counters by player. Transient on purpose: a
     * logout, dimension change or server stop drops the entry instead of
     * persisting a stale count into the player's saved data.
     */
    private static final Map<UUID, Integer> AIR_RECASTS = new ConcurrentHashMap<>();

    public HighPressureGrappleItem(Properties properties) {
        super(properties);
    }

    /** Air recasts already spent before landing. */
    public static int airRecastsUsed(Player player) {
        Integer used = AIR_RECASTS.get(player.getUUID());
        return used == null ? 0 : Math.max(0, used);
    }

    /** Clears the air recast counter (landing). */
    public static void resetAirRecasts(Player player) {
        AIR_RECASTS.remove(player.getUUID());
    }

    /** Drops one player's counter when they leave, change dimension or the server stops. */
    public static void forgetAirRecasts(UUID playerId) {
        AIR_RECASTS.remove(playerId);
    }

    /** Drops every counter when the server stops. */
    public static void clearAirRecasts() {
        AIR_RECASTS.clear();
    }

    /**
     * Checks the recast cap for the current ground state and, when the shot
     * is allowed, records it. Returns false when the player is out of air
     * recasts.
     */
    public static boolean tryUseAirRecast(Player player) {
        boolean onGround = player.onGround();
        int used = airRecastsUsed(player);
        if (!EndgameGearLogic.canAirRecast(onGround, used)) {
            return false;
        }
        int next = EndgameGearLogic.nextAirRecasts(onGround, used);
        if (next <= 0) {
            AIR_RECASTS.remove(player.getUUID());
        } else {
            AIR_RECASTS.put(player.getUUID(), next);
        }
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        if (!EndgameGearLogic.canAirRecast(player.onGround(), airRecastsUsed(player))) {
            return InteractionResult.FAIL;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_RANGE));
        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.FAIL;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(
                player, EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_STEAM_COST_MB)) {
            return InteractionResult.FAIL;
        }
        tryUseAirRecast(player);
        player.getCooldowns().addCooldown(stack, 10);
        MoltaSoundCues.playGrappleLaunch(level, player.blockPosition(), SoundSource.PLAYERS, 0.6F, 1.2F);
        Vec3 target = hit.getLocation();
        Vec3 toTarget = target.subtract(player.position()).normalize();
        Vec3 velocity = toTarget.scale(1.5 * EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_REEL_MULT)
                .add(0.0, 0.35, 0.0);
        if (velocity.length() > MAX_PULL_SPEED_MK2) {
            velocity = velocity.normalize().scale(MAX_PULL_SPEED_MK2);
        }
        player.setDeltaMovement(velocity);
        com.kuronami.molta.compat.MoltaCompat.syncVelocity(player);
        player.fallDistance = 0.0F;
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            // Reeling is not flight: keep the allow-flight=false kick counter at bay.
            serverPlayer.connection.aboveGroundTickCount = 0;
            serverPlayer.connection.clientIsFloating = false;
        }
        if (level instanceof ServerLevel serverLevel) {
            ModNetworking.sendGrappleLine(serverLevel, player, eye, target, true, 16);
            serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), target.x, target.y, target.z,
                    14, 0.22D, 0.22D, 0.22D, 0.10D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), target.x, target.y, target.z,
                    10, 0.20D, 0.20D, 0.20D, 0.06D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), eye.x, eye.y - 0.15D, eye.z,
                    6, 0.12D, 0.12D, 0.12D, 0.04D);
        }
        com.kuronami.molta.compat.MoltaCompat.swing(player, hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }
}
