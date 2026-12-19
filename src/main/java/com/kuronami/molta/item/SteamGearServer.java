package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.network.CameraShakeServer;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side tick logic for the steam gear set: goggles night vision,
 * greaves dash and boots lava protection. Costs are paid from the worn
 * backtank (creative play is free).
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SteamGearServer {

    /** Latest hover/boost input per player, mirrored from the client payload. */
    private static final Map<UUID, HoverInput> HOVER_INPUTS = new ConcurrentHashMap<>();

    /** Jump-hold state per player: how long the current press has been held in the air. */
    private static final Map<UUID, JumpHold> JUMP_HOLDS = new ConcurrentHashMap<>();

    /** One client input snapshot: jump and sneak held while flying the chestplate. */
    public record HoverInput(boolean jumping, boolean sneaking) {
        public static final HoverInput NONE = new HoverInput(false, false);
    }

    /** Previous tick's jump state and the airborne hold counter built from it. */
    private record JumpHold(boolean jumping, int airborneTicks) {
        static final JumpHold NONE = new JumpHold(false, 0);
    }

    private SteamGearServer() {
    }

    /** Stores the latest chestplate input sent by {@code player}'s client. */
    public static void setHoverInput(UUID playerId, boolean jumping, boolean sneaking) {
        if (!jumping && !sneaking) {
            HOVER_INPUTS.remove(playerId);
        } else {
            HOVER_INPUTS.put(playerId, new HoverInput(jumping, sneaking));
        }
    }

    /** Forgets a player's input (logout / world change). */
    public static void clearHoverInput(UUID playerId) {
        HOVER_INPUTS.remove(playerId);
    }

    /** Flips the night-vision toggle on the worn goggles. */
    public static void toggleGoggles(ServerPlayer player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
        if (worn == null || !(worn.getItem() instanceof DwarvenGogglesItem)) {
            return;
        }
        DwarvenGogglesItem.setNightVisionEnabled(worn, !DwarvenGogglesItem.isNightVisionEnabled(worn));
    }

    /** Horizontal steam dash while wearing greaves: 150 mB / 60 tick, or 120 mB / 40 tick for overpressure leggings. */
    public static void steamDash(ServerPlayer player) {
        ItemStack legs = player.getItemBySlot(EquipmentSlot.LEGS);
        if (legs == null || !(legs.getItem() instanceof DwarvenGreavesItem)) {
            return;
        }
        boolean overpressure = legs.getItem() instanceof OverpressureLeggingsItem;
        if (player.getCooldowns().isOnCooldown(legs.getItem())) {
            return;
        }
        int costMb = overpressure
                ? EndgameGearLogic.OVERPRESSURE_DASH_STEAM_COST_MB
                : SteamGearLogic.DASH_COST_MB;
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, costMb)) {
            return;
        }
        player.getCooldowns().addCooldown(legs.getItem(), overpressure
                ? EndgameGearLogic.OVERPRESSURE_DASH_COOLDOWN_TICKS
                : SteamGearLogic.DASH_COOLDOWN_TICKS);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
        if (horizontal.lengthSqr() < 1.0E-6) {
            horizontal = Vec3.directionFromRotation(0.0F, player.getYRot());
            horizontal = new Vec3(horizontal.x, 0.0, horizontal.z);
        }
        horizontal = horizontal.normalize();
        // About 6 blocks of travel on the greaves, about 10 on the overpressure set.
        double impulse = overpressure ? 2.0 : 1.2;
        player.setDeltaMovement(horizontal.scale(impulse).add(0.0, 0.12, 0.0));
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        if (player.level() instanceof ServerLevel serverLevel) {
            MoltaSoundCues.playSteamPuff(serverLevel, player.blockPosition(), SoundSource.PLAYERS, 0.5F, overpressure ? 1.4F : 1.0F);
            Vec3 pos = player.position().add(0.0, 0.8, 0.0);
            if (overpressure) {
                serverLevel.sendParticles(ModParticles.STEAM_JET.get(),
                        pos.x, pos.y, pos.z, 18, 0.35, 0.25, 0.35, 0.08);
            } else {
                serverLevel.sendParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 12, 0.3, 0.3, 0.3, 0.05);
            }
        }
    }

    /**
     * Landing: overpressure boots ignore all fall damage and, from 5 blocks,
     * spend 200 mB on a shockwave that only hurts {@link Enemy} mobs; the base
     * dwarven boots cut fall damage by 35% for 80 mB (never to zero).
     */
    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (feet != null && feet.getItem() instanceof OverpressureBootsItem) {
            overpressureLanding(event, player);
            return;
        }
        if (event.getDistance() < 4.0F) {
            return;
        }
        if (feet == null || !(feet.getItem() instanceof DwarvenBootsItem)) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, 80)) {
            return;
        }
        event.setDamageMultiplier(event.getDamageMultiplier() * 0.65F);
        if (player.level() instanceof ServerLevel serverLevel) {
            MoltaSoundCues.playSteamPuff(serverLevel, player.blockPosition(), SoundSource.PLAYERS, 0.5F, 1.2F);
            Vec3 pos = player.position();
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4.0D;
                serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                        pos.x + Math.cos(angle) * 0.4D, pos.y + 0.1D, pos.z + Math.sin(angle) * 0.4D,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                    pos.x, pos.y + 0.1D, pos.z, 6, 0.3D, 0.05D, 0.3D, 0.02D);
        }
    }

    private static void overpressureLanding(LivingFallEvent event, Player player) {
        float fallDistance = event.getDistance();
        event.setDamageMultiplier(0.0F);
        if (fallDistance < EndgameGearLogic.SHOCKWAVE_MIN_FALL_HEIGHT) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(
                player, EndgameGearLogic.SHOCKWAVE_STEAM_COST_MB)) {
            return;
        }
        float damage = EndgameGearLogic.computeLandingShockwaveDamage(fallDistance);
        if (damage <= 0.0F) {
            return;
        }
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(EndgameGearLogic.SHOCKWAVE_RADIUS),
                candidate -> candidate instanceof Enemy && candidate.isAlive() && candidate != player)) {
            target.hurt(player.damageSources().playerAttack(player), damage);
            Vec3 away = target.position().subtract(player.position());
            Vec3 horizontal = new Vec3(away.x, 0.0D, away.z);
            if (horizontal.lengthSqr() > 1.0E-6D) {
                Vec3 push = horizontal.normalize().scale(1.2D);
                target.push(push.x, 0.6D, push.z);
            } else {
                target.push(0.0D, 0.6D, 0.0D);
            }
        }
        if (player.level() instanceof ServerLevel serverLevel) {
            Vec3 pos = player.position();
            MoltaSoundCues.playShockwaveBlast(serverLevel, player.blockPosition(), SoundSource.PLAYERS, 0.65F, 1.0F);
            MoltaSoundCues.playSteamPuff(serverLevel, player.blockPosition(), SoundSource.PLAYERS, 0.55F, 0.8F);
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), pos.x, pos.y + 0.2D, pos.z,
                    24, EndgameGearLogic.SHOCKWAVE_RADIUS * 0.4D, 0.1D,
                    EndgameGearLogic.SHOCKWAVE_RADIUS * 0.4D, 0.08D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), pos.x, pos.y + 0.2D, pos.z,
                    20, 0.6D, 0.15D, 0.6D, 0.1D);
            CameraShakeServer.pulse(serverLevel, pos, 14.0D, 0.40F, 7);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player == null || player.level().isClientSide()) {
            return;
        }
        if (player.onGround()) {
            // Landing refills the grapple Mk.II air recasts.
            HighPressureGrappleItem.resetAirRecasts(player);
        }
        tickGoggles(player);
        tickBoots(player);
        applyHoverTick(player);
    }

    /**
     * One tick of overpressure chestplate flight using the vanilla inputs:
     * jump boosts upward, jump+sneak (or sneak while falling) holds the
     * height. Steam pays per tick; the flight-kick counters are reset so
     * {@code allow-flight=false} servers never kick the player and fall
     * damage is cleared on landing.
     *
     * @return true when a mode was applied this tick
     */
    public static boolean applyHoverTick(Player player) {
        if (player == null) {
            return false;
        }
        HoverInput input = HOVER_INPUTS.getOrDefault(player.getUUID(), HoverInput.NONE);
        JumpHold previous = JUMP_HOLDS.getOrDefault(player.getUUID(), JumpHold.NONE);
        int airborneJumpTicks = EndgameGearLogic.nextAirborneJumpTicks(input.jumping(),
                previous.jumping(), player.onGround(), previous.airborneTicks());
        if (input == HoverInput.NONE) {
            JUMP_HOLDS.remove(player.getUUID());
            return false;
        }
        JUMP_HOLDS.put(player.getUUID(), new JumpHold(input.jumping(), airborneJumpTicks));
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest == null || !(chest.getItem() instanceof OverpressureChestplateItem)) {
            return false;
        }
        EndgameGearLogic.FlightMode mode = EndgameGearLogic.flightMode(input.jumping(),
                input.sneaking(), player.getDeltaMovement().y, flightContext(player), airborneJumpTicks);
        if (mode == EndgameGearLogic.FlightMode.NONE) {
            return false;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(
                player, EndgameGearLogic.steamCostPerTick(mode))) {
            return false;
        }
        Vec3 velocity = player.getDeltaMovement();
        double vy = mode == EndgameGearLogic.FlightMode.BOOST
                ? EndgameGearLogic.boostedDeltaY(velocity.y)
                : EndgameGearLogic.hoveredDeltaY(velocity.y);
        player.setDeltaMovement(velocity.x, vy, velocity.z);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        if (player.level() instanceof ServerLevel serverLevel) {
            spawnThrusterJets(serverLevel, player, mode);
        }
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            // Not flight to the server: keep the allow-flight=false kick counter at bay.
            serverPlayer.connection.aboveGroundTickCount = 0;
            serverPlayer.connection.clientIsFloating = false;
        }
        return true;
    }

    /** Flight context of the player: the chestplate stays off while something else moves them. */
    private static EndgameGearLogic.FlightContext flightContext(Player player) {
        return new EndgameGearLogic.FlightContext(player.onGround(), player.isPassenger(),
                player.isInWater(), player.isInLava(), player.onClimbable(),
                player.getAbilities().flying, player.isFallFlying());
    }

    /**
     * Back twin-thruster exhaust while the jet armor flies: a steam jet from
     * both nozzles every 2 ticks on boost and every 3 on hover (boost adds a
     * few forge sparks), plus a light puff of sound every 12 ticks.
     */
    private static void spawnThrusterJets(ServerLevel serverLevel, Player player,
            EndgameGearLogic.FlightMode mode) {
        boolean boost = mode == EndgameGearLogic.FlightMode.BOOST;
        if (player.tickCount % (boost ? 2 : 3) == 0) {
            EndgameGearLogic.ThrusterNozzles nozzles = EndgameGearLogic.thrusterOffsets(player.yBodyRot);
            for (EndgameGearLogic.Nozzle nozzle : nozzles.all()) {
                double x = player.getX() + nozzle.x();
                double y = player.getY() + nozzle.y();
                double z = player.getZ() + nozzle.z();
                serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y, z,
                        boost ? 3 : 2, 0.04D, -0.12D, 0.04D, 0.01D);
                if (boost) {
                    serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), x, y, z,
                            1, 0.03D, -0.08D, 0.03D, 0.01D);
                }
            }
        }
        if (player.tickCount % 12 == 0) {
            MoltaSoundCues.playSteamPuff(serverLevel, player.blockPosition(), SoundSource.PLAYERS, 0.35F, boost ? 1.35F : 1.15F);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        HighPressureGrappleItem.forgetAirRecasts(event.getEntity().getUUID());
        clearHoverInput(event.getEntity().getUUID());
        JUMP_HOLDS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        HighPressureGrappleItem.forgetAirRecasts(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        HighPressureGrappleItem.clearAirRecasts();
        JUMP_HOLDS.clear();
    }

    private static void tickGoggles(Player player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
        if (worn == null || !(worn.getItem() instanceof DwarvenGogglesItem)
                || !DwarvenGogglesItem.isNightVisionEnabled(worn)) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative) {
            long tick = player.level().getGameTime();
            if (tick % 20L == 0L) {
                if (!SteamBacktankItem.consumeFromPlayer(player, 1)) {
                    DwarvenGogglesItem.setNightVisionEnabled(worn, false);
                    return;
                }
            }
            if (SteamBacktankItem.wornBacktank(player) == null
                    && SteamBacktankItem.wornSteam(player) <= 0) {
                // No backtank at all: the toggle stays but grants nothing.
                // (consume above already handles the empty-tank case per second.)
            }
        }
        // 400 ticks (20 s), refreshed every tick: the remaining time never drops
        // into vanilla's last-10-seconds flicker window for the screen and sky.
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false));
    }

    private static void tickBoots(Player player) {
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (feet == null || !(feet.getItem() instanceof DwarvenBootsItem)) {
            return;
        }
        boolean inDanger = player.isInLava() || player.getRemainingFireTicks() > 0 || player.isOnFire();
        if (!inDanger) {
            return;
        }
        if (feet.getItem() instanceof OverpressureBootsItem) {
            // Overpressure still pays for lava/fire protection: no free
            // unlimited resistance when the worn tank is empty.
            boolean creative = player.getAbilities().instabuild;
            if (!creative && !SteamBacktankItem.consumeFromPlayer(player,
                    SteamGearLogic.BOOTS_LAVA_COST_MB_PER_TICK)) {
                return;
            }
            player.clearFire();
            player.setRemainingFireTicks(0);
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false));
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, SteamGearLogic.BOOTS_LAVA_COST_MB_PER_TICK)) {
            return;
        }
        player.clearFire();
        player.setRemainingFireTicks(0);
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false));
    }
}
