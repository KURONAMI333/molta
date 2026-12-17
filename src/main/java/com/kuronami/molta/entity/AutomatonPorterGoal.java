package com.kuronami.molta.entity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * Porter goal: haul up to 16 items per trip from a source to a store.
 * With both hammer links set it runs that fixed route; without links it
 * lifts machine output (and any cached store surplus) into the nearest
 * chest/barrel/vault within the home cache radius.
 */
public class AutomatonPorterGoal extends Goal {

    private static final double ARRIVE_DIST_SQ = 2.5D * 2.5D;
    private static final int CARRY_MAX = 16;
    private static final int MAX_PHASE_TICKS = 1200;
    /** Ticks between two delivery actions at base work speed. */
    private static final int WORK_INTERVAL_TICKS = 10;

    private enum Phase {
        TO_SOURCE,
        TO_DEST
    }

    private final SteamAutomatonEntity automaton;
    @Nullable
    private BlockPos sourcePos;
    @Nullable
    private BlockPos destPos;
    private Phase phase = Phase.TO_SOURCE;
    private int phaseTicks;
    private int workCooldown;

    public AutomatonPorterGoal(SteamAutomatonEntity automaton) {
        this.automaton = automaton;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (automaton.level().isClientSide || automaton.isDormant() || automaton.isWaiting()) {
            return false;
        }
        if (!automaton.hasPorterHarness() || automaton.getSteamMb() < SteamAutomatonEntity.WORK_STEAM_MB) {
            return false;
        }
        if (automaton.getCachedFuelSourcePositions().isEmpty()
                && automaton.getCachedBoilerPositions().isEmpty()) {
            automaton.refreshNearbyCache();
        }
        sourcePos = resolveSource();
        destPos = resolveDest();
        if (sourcePos == null || destPos == null) {
            return false;
        }
        phaseTicks = 0;
        phase = automaton.getCarriedStack().isEmpty() ? Phase.TO_SOURCE : Phase.TO_DEST;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (automaton.level().isClientSide || automaton.isDormant()) {
            return false;
        }
        if (sourcePos == null || destPos == null || phaseTicks >= MAX_PHASE_TICKS) {
            return false;
        }
        if (phase == Phase.TO_SOURCE) {
            return automaton.getCarriedStack().isEmpty();
        }
        return !automaton.getCarriedStack().isEmpty();
    }

    @Override
    public void tick() {
        phaseTicks++;
        if (workCooldown > 0) {
            workCooldown--;
        }
        if (sourcePos == null || destPos == null) {
            return;
        }
        if (phase == Phase.TO_SOURCE) {
            tickToSource();
        } else {
            tickToDest();
        }
    }

    private void tickToSource() {
        if (!automaton.getCarriedStack().isEmpty()) {
            phase = Phase.TO_DEST;
            phaseTicks = 0;
            return;
        }
        Vec3 target = Vec3.atCenterOf(sourcePos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.distanceToSqr(target) > ARRIVE_DIST_SQ) {
            automaton.getNavigation().moveTo(target.x, target.y, target.z, 1.1D);
            return;
        }
        automaton.getNavigation().stop();
        if (tryExtract(sourcePos)) {
            phase = Phase.TO_DEST;
            phaseTicks = 0;
        } else {
            phaseTicks = MAX_PHASE_TICKS;
        }
    }

    private void tickToDest() {
        Vec3 target = Vec3.atCenterOf(destPos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.getCarriedStack().isEmpty()) {
            phase = Phase.TO_SOURCE;
            phaseTicks = 0;
            return;
        }
        if (automaton.distanceToSqr(target) > ARRIVE_DIST_SQ) {
            automaton.getNavigation().moveTo(target.x, target.y, target.z, 1.1D);
            return;
        }
        automaton.getNavigation().stop();
        depositCarried();
    }

    private boolean tryExtract(BlockPos pos) {
        IItemHandler handler = handlerAt(pos);
        if (handler == null) {
            return false;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.isEmpty() || !stack.getCraftingRemainingItem().isEmpty()) {
                continue;
            }
            ItemStack carried = automaton.getCarriedStack();
            // Components matter: two named swords or two potions are not one stack.
            if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, stack)) {
                continue;
            }
            // Never stack past the item's own limit (swords, potions, books stay single).
            int cap = Math.min(CARRY_MAX, stack.getMaxStackSize());
            int room = cap - carried.getCount();
            if (room <= 0) {
                continue;
            }
            ItemStack extracted = handler.extractItem(slot, Math.min(room, stack.getCount()), false);
            if (!extracted.isEmpty()) {
                if (carried.isEmpty()) {
                    automaton.setCarriedStack(extracted);
                } else {
                    ItemStack merged = carried.copy();
                    merged.grow(extracted.getCount());
                    automaton.setCarriedStack(merged);
                }
                return true;
            }
        }
        return false;
    }

    private void depositCarried() {
        if (workCooldown > 0) {
            return;
        }
        IItemHandler handler = handlerAt(destPos);
        if (handler == null) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        ItemStack carried = automaton.getCarriedStack();
        ItemStack remainder = carried.copy();
        for (int slot = 0; slot < handler.getSlots() && !remainder.isEmpty(); slot++) {
            remainder = handler.insertItem(slot, remainder, false);
        }
        int inserted = carried.getCount() - remainder.getCount();
        if (inserted <= 0) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        automaton.setCarriedStack(remainder);
        automaton.consumeSteamMb(SteamAutomatonEntity.WORK_STEAM_MB);
        workCooldown = automaton.effectiveWorkDelay(WORK_INTERVAL_TICKS);
        if (automaton.level() instanceof ServerLevel serverLevel) {
            MoltaSoundCues.playAutomatonShovel(serverLevel, destPos, SoundSource.BLOCKS, 0.5F, 1.0F);
            Vec3 center = Vec3.atCenterOf(destPos);
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), center.x, center.y + 0.5D, center.z,
                    8, 0.3D, 0.3D, 0.3D, 0.04D);
        }
        if (remainder.isEmpty()) {
            phase = Phase.TO_SOURCE;
            phaseTicks = 0;
        }
    }

    @Nullable
    private BlockPos resolveSource() {
        BlockPos linked = automaton.getPorterSourcePos();
        if (linked != null) {
            return hasAnyItem(linked) ? linked : null;
        }
        // Auto mode: nearest cached machine/store that holds anything portable.
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        List<BlockPos> candidates = new java.util.ArrayList<>();
        candidates.addAll(automaton.getCachedBoilerPositions());
        candidates.addAll(automaton.getCachedFuelSourcePositions());
        for (BlockPos pos : candidates) {
            double distSq = automaton.distanceToSqr(Vec3.atCenterOf(pos));
            if (distSq < bestDistSq && hasAnyItem(pos)) {
                best = pos;
                bestDistSq = distSq;
            }
        }
        return best;
    }

    @Nullable
    private BlockPos resolveDest() {
        BlockPos linked = automaton.getPorterDestPos();
        if (linked != null) {
            return linked;
        }
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos pos : automaton.getCachedFuelSourcePositions()) {
            if (pos.equals(sourcePos)) {
                continue;
            }
            double distSq = automaton.distanceToSqr(Vec3.atCenterOf(pos));
            if (distSq < bestDistSq) {
                best = pos;
                bestDistSq = distSq;
            }
        }
        return best;
    }

    private boolean hasAnyItem(BlockPos pos) {
        IItemHandler handler = handlerAt(pos);
        if (handler == null) {
            return false;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (!handler.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private IItemHandler handlerAt(BlockPos pos) {
        if (!automaton.level().isLoaded(pos)) {
            return null;
        }
        return automaton.level().getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    }

    @Override
    public void stop() {
        sourcePos = null;
        destPos = null;
        phaseTicks = 0;
        workCooldown = 0;
    }

    /** Chest/barrel/vault test used when resolving stores. */
    static boolean isStore(BlockEntity blockEntity) {
        return blockEntity instanceof ChestBlockEntity
                || blockEntity instanceof BarrelBlockEntity;
    }
}
