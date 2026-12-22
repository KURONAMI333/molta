package com.kuronami.molta.entity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.UUID;

/**
 * Self-refill goal: below 20% internal steam the automaton reserves the
 * nearest free charging stand (100-tick TTL lock), walks to it, and drinks.
 */
public class AutomatonRefillSteamGoal extends Goal {

    private static final double ARRIVE_DIST_SQ = 2.5D * 2.5D;
    static final int DRAIN_PER_TICK_MB = 120;
    static final int STOP_FRACTION_TENTHS = 9;

    private final SteamAutomatonEntity automaton;
    @Nullable
    private BlockPos reservedPos;
    private long startTick;
    private int soundCooldown;

    public AutomatonRefillSteamGoal(SteamAutomatonEntity automaton) {
        this.automaton = automaton;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (automaton.level().isClientSide || automaton.isDormant()) {
            return false;
        }
        if (automaton.getSteamMb() >= automaton.getLowSteamMb()) {
            return false;
        }
        if (automaton.getCachedChargingStandPositions().isEmpty()) {
            automaton.refreshNearbyCache();
        }
        long now = automaton.level().getGameTime();
        UUID id = automaton.getUUID();
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos pos : automaton.getCachedChargingStandPositions()) {
            SteamChargingStandBlockEntity stand = standAt(pos);
            if (stand == null) {
                continue;
            }
            if (stand.getSteamAmount() <= 0 || stand.isReservedByOther(id, now)) {
                continue;
            }
            double distSq = automaton.distanceToSqr(Vec3.atCenterOf(pos));
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = pos;
            }
        }
        if (best == null) {
            return false;
        }
        SteamChargingStandBlockEntity stand = standAt(best);
        if (stand == null || !stand.tryReserve(id, now)) {
            return false;
        }
        reservedPos = best;
        startTick = now;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (reservedPos == null || automaton.isDormant() || automaton.level().isClientSide) {
            return false;
        }
        long now = automaton.level().getGameTime();
        if (now - startTick > SteamChargingStandBlockEntity.RESERVATION_TTL_TICKS) {
            return false;
        }
        if (automaton.getSteamMb() >= automaton.getMaxSteamMb() * STOP_FRACTION_TENTHS / 10) {
            return false;
        }
        SteamChargingStandBlockEntity stand = standAt(reservedPos);
        if (stand == null) {
            return false;
        }
        if (stand.getSteamAmount() <= 0) {
            return false;
        }
        UUID holder = stand.getReservedAutomatonUuid();
        return holder == null || holder.equals(automaton.getUUID());
    }

    @Override
    public void start() {
        soundCooldown = 0;
    }

    @Override
    public void tick() {
        if (reservedPos == null) {
            return;
        }
        SteamChargingStandBlockEntity stand = standAt(reservedPos);
        if (stand == null) {
            return;
        }
        Vec3 target = Vec3.atCenterOf(reservedPos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.distanceToSqr(target) > ARRIVE_DIST_SQ) {
            automaton.setCharging(false);
            automaton.getNavigation().moveTo(target.x, target.y, target.z, 1.15D);
            return;
        }
        automaton.getNavigation().stop();
        automaton.setCharging(true);
        int drained = stand.drainForAutomaton(DRAIN_PER_TICK_MB);
        if (drained <= 0) {
            automaton.setCharging(false);
            return;
        }
        automaton.addSteamMb(drained);
        if (automaton.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                    automaton.getX(), automaton.getY() + 1.2D, automaton.getZ(),
                    2, 0.2D, 0.2D, 0.2D, 0.03D);
            if (soundCooldown <= 0) {
                MoltaSoundCues.playAutomatonCharge(serverLevel, automaton.blockPosition(), SoundSource.HOSTILE, 0.5F, 1.0F);
                soundCooldown = automaton.effectiveWorkDelay(20);
            }
        }
        if (soundCooldown > 0) {
            soundCooldown--;
        }
    }

    @Override
    public void stop() {
        if (reservedPos != null) {
            SteamChargingStandBlockEntity stand = standAt(reservedPos);
            if (stand != null) {
                stand.releaseReservation(automaton.getUUID());
            }
        }
        automaton.setCharging(false);
        reservedPos = null;
    }

    /** Charging stand at {@code pos}, or null when its chunk is not loaded. */
    @Nullable
    private SteamChargingStandBlockEntity standAt(BlockPos pos) {
        if (!automaton.level().isLoaded(pos)) {
            return null;
        }
        return automaton.level().getBlockEntity(pos) instanceof SteamChargingStandBlockEntity stand
                ? stand : null;
    }
}
