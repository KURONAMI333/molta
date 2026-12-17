package com.kuronami.molta.entity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Stoker goal: fetch solid fuel (up to 8) from a nearby store and feed a
 * fuel-hungry boiler through its external item handler slot 0.
 */
public class AutomatonStokeBoilerGoal extends Goal {

    private static final double ARRIVE_DIST_SQ = 2.5D * 2.5D;
    private static final int BOILER_LOW_COUNT = 8;
    private static final int CARRY_MAX = 8;
    private static final int MAX_PHASE_TICKS = 800;
    /** Ticks between two stoke deposits at base work speed. */
    private static final int WORK_INTERVAL_TICKS = 20;

    private enum Phase {
        TO_FUEL,
        TO_BOILER
    }

    private final SteamAutomatonEntity automaton;
    @Nullable
    private BlockPos targetBoilerPos;
    @Nullable
    private BlockPos fuelSourcePos;
    private Phase phase = Phase.TO_FUEL;
    private int phaseTicks;
    private int workCooldown;
    private final Set<BlockPos> triedFuelSources = new HashSet<>();

    public AutomatonStokeBoilerGoal(SteamAutomatonEntity automaton) {
        this.automaton = automaton;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (automaton.level().isClientSide || automaton.isDormant()) {
            return false;
        }
        if (!automaton.hasStokerShovel() || automaton.isWaiting()) {
            return false;
        }
        if (automaton.getSteamMb() < automaton.getLowSteamMb()) {
            return false;
        }
        if (automaton.getCachedBoilerPositions().isEmpty()) {
            automaton.refreshNearbyCache();
        }
        BlockPos boiler = nearestNeedyBoiler(automaton.getCachedBoilerPositions());
        if (boiler == null) {
            return false;
        }
        targetBoilerPos = boiler;
        fuelSourcePos = null;
        triedFuelSources.clear();
        phaseTicks = 0;
        phase = automaton.getCarriedStack().isEmpty() ? Phase.TO_FUEL : Phase.TO_BOILER;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (automaton.level().isClientSide || automaton.isDormant()) {
            return false;
        }
        if (targetBoilerPos == null || phaseTicks >= MAX_PHASE_TICKS) {
            return false;
        }
        return boilerNeedsFuel(targetBoilerPos);
    }

    @Override
    public void tick() {
        phaseTicks++;
        if (workCooldown > 0) {
            workCooldown--;
        }
        if (targetBoilerPos == null) {
            return;
        }
        if (phase == Phase.TO_FUEL) {
            tickToFuel();
        } else {
            tickToBoiler();
        }
    }

    private void tickToFuel() {
        if (!automaton.getCarriedStack().isEmpty()) {
            phase = Phase.TO_BOILER;
            phaseTicks = 0;
            return;
        }
        if (fuelSourcePos == null) {
            fuelSourcePos = nearestFuelSource();
            if (fuelSourcePos == null) {
                phaseTicks = MAX_PHASE_TICKS;
                return;
            }
        }
        Vec3 target = Vec3.atCenterOf(fuelSourcePos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.distanceToSqr(target) > ARRIVE_DIST_SQ) {
            automaton.getNavigation().moveTo(target.x, target.y, target.z, 1.1D);
            return;
        }
        automaton.getNavigation().stop();
        if (tryExtractFuel(fuelSourcePos)) {
            phase = Phase.TO_BOILER;
            phaseTicks = 0;
        } else {
            triedFuelSources.add(fuelSourcePos);
            fuelSourcePos = null;
        }
    }

    private void tickToBoiler() {
        Vec3 target = Vec3.atCenterOf(targetBoilerPos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.getCarriedStack().isEmpty()) {
            phase = Phase.TO_FUEL;
            fuelSourcePos = null;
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

    private void depositCarried() {
        if (workCooldown > 0) {
            return;
        }
        IItemHandler handler = handlerAt(targetBoilerPos);
        if (handler == null || handler.getSlots() < 1) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        int slotCount = handler.getStackInSlot(0).getCount();
        int room = BOILER_LOW_COUNT - slotCount;
        if (room <= 0) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        ItemStack carried = automaton.getCarriedStack();
        ItemStack toInsert = carried.copyWithCount(Math.min(room, carried.getCount()));
        ItemStack remainder = handler.insertItem(0, toInsert, false);
        int inserted = toInsert.getCount() - remainder.getCount();
        if (inserted <= 0) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        automaton.setCarriedStack(remainder);
        automaton.consumeSteamMb(SteamAutomatonEntity.WORK_STEAM_MB);
        automaton.setStokeAnimTicks(SteamAutomatonEntity.STOKE_ANIM_DURATION);
        workCooldown = automaton.effectiveWorkDelay(WORK_INTERVAL_TICKS);
        if (automaton.level() instanceof ServerLevel serverLevel) {
            MoltaSoundCues.playAutomatonShovel(serverLevel, targetBoilerPos, SoundSource.BLOCKS, 0.5F, 1.0F);
            Vec3 center = Vec3.atCenterOf(targetBoilerPos);
            serverLevel.sendParticles(ModParticles.EMBER_MOTE.get(), center.x, center.y + 0.5D, center.z,
                    8, 0.3D, 0.3D, 0.3D, 0.04D);
        }
        if (remainder.isEmpty()) {
            // Hands empty: loop back for more until the boiler is fed.
            phase = Phase.TO_FUEL;
            fuelSourcePos = null;
            phaseTicks = 0;
        }
    }

    private boolean tryExtractFuel(BlockPos sourcePos) {
        IItemHandler handler = handlerAt(sourcePos);
        if (handler == null) {
            return false;
        }
        ItemStack carried = automaton.getCarriedStack();
        int room = CARRY_MAX - (carried.isEmpty() ? 0 : carried.getCount());
        if (room <= 0) {
            return !carried.isEmpty();
        }
        int fallbackSlot = -1;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.isEmpty() || !isSafeStokerFuel(stack)) {
                continue;
            }
            if (!carried.isEmpty() && !ItemStack.isSameItem(carried, stack)) {
                continue;
            }
            if (stack.getCraftingRemainingItem().isEmpty()) {
                takeFrom(handler, slot, stack, room);
                return !automaton.getCarriedStack().isEmpty();
            }
            if (fallbackSlot < 0) {
                fallbackSlot = slot;
            }
        }
        if (fallbackSlot >= 0) {
            takeFrom(handler, fallbackSlot, handler.getStackInSlot(fallbackSlot), room);
        }
        return !automaton.getCarriedStack().isEmpty();
    }

    private void takeFrom(IItemHandler handler, int slot, ItemStack stack, int room) {
        int take = Math.min(room, stack.getCount());
        ItemStack extracted = handler.extractItem(slot, take, false);
        if (extracted.isEmpty()) {
            return;
        }
        ItemStack carried = automaton.getCarriedStack();
        if (carried.isEmpty()) {
            automaton.setCarriedStack(extracted);
        } else if (ItemStack.isSameItem(carried, extracted)) {
            ItemStack merged = carried.copy();
            merged.grow(extracted.getCount());
            automaton.setCarriedStack(merged);
        }
    }

    @Nullable
    private BlockPos nearestNeedyBoiler(List<BlockPos> positions) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos pos : positions) {
            if (!boilerNeedsFuel(pos)) {
                continue;
            }
            double distSq = automaton.distanceToSqr(Vec3.atCenterOf(pos));
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = pos;
            }
        }
        return best;
    }

    private boolean boilerNeedsFuel(BlockPos pos) {
        IItemHandler handler = handlerAt(pos);
        return handler != null && handler.getSlots() >= 1
                && handler.getStackInSlot(0).getCount() < BOILER_LOW_COUNT;
    }

    @Nullable
    private BlockPos nearestFuelSource() {
        if (automaton.getCachedFuelSourcePositions().isEmpty()) {
            automaton.refreshNearbyCache();
        }
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos pos : automaton.getCachedFuelSourcePositions()) {
            if (triedFuelSources.contains(pos)) {
                continue;
            }
            double distSq = automaton.distanceToSqr(Vec3.atCenterOf(pos));
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = pos;
            }
        }
        return best;
    }

    /**
     * Dedicated fuels only: a chest full of building material (wood, wool,
     * chests) must never be burned just because a furnace would accept it.
     */
    private static boolean isSafeStokerFuel(ItemStack stack) {
        return stack.is(ItemTags.COALS)
                || stack.is(Items.COAL_BLOCK)
                || stack.is(Items.BLAZE_ROD)
                || stack.is(Items.DRIED_KELP_BLOCK)
                || stack.is(ModItems.SAWDUST.get());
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
        targetBoilerPos = null;
        fuelSourcePos = null;
        triedFuelSources.clear();
        phaseTicks = 0;
    }
}
