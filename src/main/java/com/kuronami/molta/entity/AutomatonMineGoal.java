package com.kuronami.molta.entity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.AutomatonRoleLogic;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Miner goal: drill only inside the hammer-marked box (both corners set,
 * at most 12x8x12), top block first. Without both corners this goal never
 * activates, so an equipped drill arm never touches the surroundings.
 * Each broken block fires the block-break event through a fake player
 * owned by the automaton owner; a cancelled event means no mining.
 * Drops ride in the carried stack to the nearest cached store; when no
 * store can take them the automaton pauses instead of dropping loot.
 */
public class AutomatonMineGoal extends Goal {

    private static final double ARRIVE_DIST_SQ = 2.5D * 2.5D;
    private static final int MAX_PHASE_TICKS = 1200;
    /** Ticks between two drilled blocks at base work speed. */
    private static final int MINE_INTERVAL_TICKS = 10;

    private enum Phase {
        TO_BLOCK,
        TO_STORE
    }

    private final SteamAutomatonEntity automaton;
    @Nullable
    private BlockPos targetPos;
    @Nullable
    private BlockPos storePos;
    private Phase phase = Phase.TO_BLOCK;
    private int phaseTicks;
    private int mineCooldown;
    @Nullable
    private Player fakePlayer;

    public AutomatonMineGoal(SteamAutomatonEntity automaton) {
        this.automaton = automaton;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (automaton.level().isClientSide || automaton.isDormant() || automaton.isWaiting()) {
            return false;
        }
        if (!com.kuronami.molta.config.MoltaConfig.automatonMinerEnabled()) {
            return false;
        }
        if (!automaton.hasDrillArm() || automaton.getSteamMb() < SteamAutomatonEntity.WORK_STEAM_MB) {
            return false;
        }
        BlockPos c1 = automaton.getMineCorner1();
        BlockPos c2 = automaton.getMineCorner2();
        if (c1 == null || c2 == null) {
            return false;
        }
        if (!AutomatonRoleLogic.validateMineBox(c1.getX(), c1.getY(), c1.getZ(),
                c2.getX(), c2.getY(), c2.getZ())) {
            return false;
        }
        if (!automaton.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        phaseTicks = 0;
        if (!automaton.getCarriedStack().isEmpty()) {
            storePos = nearestStore();
            if (storePos == null) {
                return false;
            }
            phase = Phase.TO_STORE;
            return true;
        }
        targetPos = findTargetBlock();
        if (targetPos == null) {
            return false;
        }
        phase = Phase.TO_BLOCK;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (automaton.level().isClientSide || automaton.isDormant()
                || phaseTicks >= MAX_PHASE_TICKS) {
            return false;
        }
        if (!com.kuronami.molta.config.MoltaConfig.automatonMinerEnabled()) {
            return false;
        }
        if (automaton.getMineCorner1() == null || automaton.getMineCorner2() == null) {
            return false;
        }
        return phase == Phase.TO_STORE
                ? !automaton.getCarriedStack().isEmpty()
                : targetPos != null && isMineableAt(targetPos);
    }

    @Override
    public void tick() {
        phaseTicks++;
        if (mineCooldown > 0) {
            mineCooldown--;
        }
        emitBoundaryParticles();
        if (phase == Phase.TO_STORE) {
            tickToStore();
        } else {
            tickToBlock();
        }
    }

    private void tickToBlock() {
        if (targetPos == null || !isMineableAt(targetPos)) {
            targetPos = findTargetBlock();
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        Vec3 target = Vec3.atCenterOf(targetPos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.distanceToSqr(target) > ARRIVE_DIST_SQ) {
            automaton.getNavigation().moveTo(target.x, target.y, target.z, 1.1D);
            return;
        }
        automaton.getNavigation().stop();
        mineTarget();
    }

    private void mineTarget() {
        if (mineCooldown > 0) {
            return;
        }
        if (!(automaton.level() instanceof ServerLevel serverLevel) || targetPos == null) {
            return;
        }
        BlockState state = serverLevel.getBlockState(targetPos);
        Player fake = fakePlayer();
        // Protection mods / claims get the final word.
        var breakEvent = CommonHooks.fireBlockBreak(serverLevel, net.minecraft.world.level.GameType.SURVIVAL,
                (net.minecraft.server.level.ServerPlayer) fake, targetPos, state);
        if (breakEvent.isCanceled()) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        List<ItemStack> drops = Block.getDrops(state, serverLevel, targetPos,
                serverLevel.getBlockEntity(targetPos), fake, ItemStack.EMPTY);
        serverLevel.removeBlock(targetPos, false);
        automaton.consumeSteamMb(SteamAutomatonEntity.WORK_STEAM_MB);
        automaton.triggerMineAnim();
        mineCooldown = automaton.effectiveWorkDelay(MINE_INTERVAL_TICKS);
        MoltaSoundCues.playHammerStrike(serverLevel, targetPos, SoundSource.BLOCKS, 0.55F, 1.0F);
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(), targetPos.getX() + 0.5D,
                targetPos.getY() + 0.5D, targetPos.getZ() + 0.5D, 8, 0.3D, 0.3D, 0.3D, 0.05D);
        for (ItemStack drop : drops) {
            mergeIntoCarried(drop, targetPos);
        }
        targetPos = null;
        if (!automaton.getCarriedStack().isEmpty()) {
            storePos = nearestStore();
            if (storePos != null) {
                phase = Phase.TO_STORE;
                phaseTicks = 0;
            } else {
                // Nowhere to put the loot: pause here rather than litter it.
                phaseTicks = MAX_PHASE_TICKS;
            }
        } else {
            phaseTicks = 0;
        }
    }

    private void mergeIntoCarried(ItemStack drop, BlockPos atPos) {
        if (drop.isEmpty()) {
            return;
        }
        ItemStack carried = automaton.getCarriedStack();
        if (carried.isEmpty()) {
            int keep = Math.min(drop.getCount(), drop.getMaxStackSize());
            automaton.setCarriedStack(drop.copyWithCount(keep));
            dropOverflow(drop.copyWithCount(drop.getCount() - keep), atPos);
        } else if (ItemStack.isSameItemSameComponents(carried, drop)) {
            ItemStack merged = carried.copy();
            merged.grow(drop.getCount());
            int keep = Math.min(merged.getCount(), merged.getMaxStackSize());
            int overflow = merged.getCount() - keep;
            merged.setCount(keep);
            automaton.setCarriedStack(merged);
            // Overflow past the stack limit goes back to the drilled spot, never void.
            dropOverflow(drop.copyWithCount(overflow), atPos);
        } else {
            // One basket slot only: overflow of a second type pops out at the
            // drilled block rather than vanishing.
            ItemStack overflow = drop.copy();
            var itemEntity = new net.minecraft.world.entity.item.ItemEntity(
                    automaton.level(), atPos.getX() + 0.5D, atPos.getY() + 0.5D, atPos.getZ() + 0.5D, overflow);
            automaton.level().addFreshEntity(itemEntity);
        }
    }

    private void dropOverflow(ItemStack overflow, BlockPos atPos) {
        if (overflow.isEmpty() || !(automaton.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Block.popResource(serverLevel, atPos, overflow);
    }

    private void tickToStore() {
        if (storePos == null) {
            storePos = nearestStore();
        }
        if (storePos == null) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        Vec3 target = Vec3.atCenterOf(storePos);
        automaton.getLookControl().setLookAt(target.x, target.y, target.z);
        if (automaton.distanceToSqr(target) > ARRIVE_DIST_SQ) {
            automaton.getNavigation().moveTo(target.x, target.y, target.z, 1.1D);
            return;
        }
        automaton.getNavigation().stop();
        IItemHandler handler = handlerAt(storePos);
        if (handler == null) {
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        ItemStack carried = automaton.getCarriedStack();
        ItemStack remainder = carried.copy();
        for (int slot = 0; slot < handler.getSlots() && !remainder.isEmpty(); slot++) {
            remainder = handler.insertItem(slot, remainder, false);
        }
        if (remainder.getCount() == carried.getCount()) {
            // Store full: hold position with the load (no foot drops).
            phaseTicks = MAX_PHASE_TICKS;
            return;
        }
        automaton.setCarriedStack(remainder);
        if (remainder.isEmpty()) {
            phase = Phase.TO_BLOCK;
            phaseTicks = 0;
            targetPos = findTargetBlock();
            if (targetPos == null) {
                phaseTicks = MAX_PHASE_TICKS;
            }
        }
    }

    @Nullable
    private BlockPos findTargetBlock() {
        BlockPos c1 = automaton.getMineCorner1();
        BlockPos c2 = automaton.getMineCorner2();
        if (c1 == null || c2 == null) {
            return null;
        }
        int minX = Math.min(c1.getX(), c2.getX());
        int maxX = Math.max(c1.getX(), c2.getX());
        int minY = Math.min(c1.getY(), c2.getY());
        int maxY = Math.max(c1.getY(), c2.getY());
        int minZ = Math.min(c1.getZ(), c2.getZ());
        int maxZ = Math.max(c1.getZ(), c2.getZ());
        for (int y = maxY; y >= minY; y--) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (isMineableAt(pos)) {
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    private boolean isMineableAt(BlockPos pos) {
        var level = automaton.level();
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        boolean hasBlockEntity = state.hasBlockEntity() || level.getBlockEntity(pos) != null;
        boolean blacklisted = state.is(SteamAutomatonEntity.DRILL_BLACKLIST);
        float destroySpeed = state.getDestroySpeed(level, pos);
        return AutomatonRoleLogic.isMineableHardness(destroySpeed, hasBlockEntity, blacklisted);
    }

    @Nullable
    private BlockPos nearestStore() {
        if (automaton.getCachedFuelSourcePositions().isEmpty()) {
            automaton.refreshNearbyCache();
        }
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos pos : automaton.getCachedFuelSourcePositions()) {
            double distSq = automaton.distanceToSqr(Vec3.atCenterOf(pos));
            if (distSq < bestDistSq) {
                best = pos;
                bestDistSq = distSq;
            }
        }
        return best;
    }

    private void emitBoundaryParticles() {
        if (automaton.tickCount % Math.max(1, automaton.effectiveWorkDelay(20)) != 0
                || !(automaton.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos c1 = automaton.getMineCorner1();
        BlockPos c2 = automaton.getMineCorner2();
        if (c1 == null || c2 == null) {
            return;
        }
        for (BlockPos corner : new BlockPos[]{c1, c2}) {
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                    corner.getX() + 0.5D, corner.getY() + 0.5D, corner.getZ() + 0.5D,
                    2, 0.2D, 0.2D, 0.2D, 0.02D);
        }
    }

    private Player fakePlayer() {
        if (fakePlayer == null && automaton.level() instanceof ServerLevel serverLevel) {
            UUID owner = automaton.getOwnerUuid();
            GameProfile profile = owner != null
                    ? new GameProfile(owner, "Molta")
                    : new GameProfile(UUID.nameUUIDFromBytes(
                            "molta-automaton".getBytes(StandardCharsets.UTF_8)), "Molta");
            fakePlayer = FakePlayerFactory.get(serverLevel, profile);
        }
        return fakePlayer;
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
        targetPos = null;
        storePos = null;
        phaseTicks = 0;
        mineCooldown = 0;
        automaton.setMining(false);
    }
}
