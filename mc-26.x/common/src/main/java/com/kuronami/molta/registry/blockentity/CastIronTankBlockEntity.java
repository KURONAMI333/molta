package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.logic.TankMultiblockLogic;
import com.kuronami.molta.logic.TankMultiblockLogic.BreakPlan;
import com.kuronami.molta.logic.TankMultiblockLogic.MergePlan;
import com.kuronami.molta.logic.TankMultiblockLogic.Pos3i;
import com.kuronami.molta.logic.TankMultiblockLogic.Prism;
import com.kuronami.molta.logic.TankMultiblockLogic.StructureInput;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One block of the variable cuboid tank. Parts store only their relative
 * {@code controllerOffset} (the controller itself stores {@code Vec3i.ZERO});
 * width, height and fluid live on the controller, which always sits at the
 * cuboid's minimum corner. Fluid that exceeds the capacity after a load is
 * kept in a drain-only {@code overflow} stack instead of being lost.
 */
public class CastIronTankBlockEntity extends BlockEntity {
    private Vec3i controllerOffset = Vec3i.ZERO;
    private int width = 1;
    private int height = 1;
    private MoltaFluidStack fluid = MoltaFluidStack.EMPTY;
    private MoltaFluidStack overflow = MoltaFluidStack.EMPTY;
    private boolean dirty;
    private boolean visualSynced;
    private int syncTicks;
    private final MoltaFluidHandler handler = new TankHandler();

    /** Zero-capacity handler returned while the controller chunk is unloaded. */
    private static final MoltaFluidHandler ZERO_CAPACITY = new MoltaFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return 0;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return false;
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }
    };

    public CastIronTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAST_IRON_TANK.get(), pos, state);
    }

    public boolean isController() {
        return controllerOffset.equals(Vec3i.ZERO);
    }

    public Vec3i controllerOffset() {
        return controllerOffset;
    }

    public BlockPos getControllerPos() {
        return worldPosition.subtract(controllerOffset);
    }

    public int getWidth() {
        CastIronTankBlockEntity controller = isController() ? this : resolveController();
        return controller != null ? controller.width : 1;
    }

    public int getHeight() {
        CastIronTankBlockEntity controller = isController() ? this : resolveController();
        return controller != null ? controller.height : 1;
    }

    /** Capacity of the whole structure this block belongs to. */
    public int getCapacityMb() {
        return TankMultiblockLogic.capacityMb(getWidth() * getWidth() * getHeight());
    }

    /**
     * Rated steam-pool volume of this structure ({@code blockCount * 8,000}
     * mB), for future steam pressure reads. The tank stays an external
     * endpoint in this wave: its own 1xN fluid storage is unchanged.
     */
    public long getSteamPoolVolumeMb() {
        return (long) getWidth() * getWidth() * getHeight()
                * com.kuronami.molta.logic.SteamPressureNetworkLogic.TANK_BLOCK_VOLUME_MB;
    }

    /** Combined fluid (main + overflow) of the structure. */
    public MoltaFluidStack getCombinedFluid() {
        CastIronTankBlockEntity controller = isController() ? this : resolveController();
        if (controller == null) {
            return MoltaFluidStack.EMPTY;
        }
        return controller.combinedFluidInternal();
    }

    public int getFluidAmountMb() {
        return getCombinedFluid().getAmount();
    }

    /** Sets the contained fluid on the controller (world-generation display fill). */
    public void setContainedFluid(MoltaFluidStack stack) {
        if (isController()) {
            setFluidTotal(stack == null ? MoltaFluidStack.EMPTY : stack);
        }
    }

    /**
     * The fluid handler exposed to neighbours and the world. Parts delegate
     * to their controller; when the controller position is not loaded a
     * zero-capacity handler is returned without forcing a chunk load.
     */
    public MoltaFluidHandler getFluidHandler() {
        if (isController()) {
            if (level != null && !level.isLoaded(worldPosition)) {
                return ZERO_CAPACITY;
            }
            return handler;
        }
        CastIronTankBlockEntity controller = resolveController();
        return controller != null ? controller.handler : ZERO_CAPACITY;
    }

    @Nullable
    private CastIronTankBlockEntity resolveController() {
        if (level == null) {
            return null;
        }
        BlockPos controllerPos = getControllerPos();
        if (!level.isLoaded(controllerPos)) {
            return null;
        }
        BlockEntity entity = level.getBlockEntity(controllerPos);
        return entity instanceof CastIronTankBlockEntity tank ? tank : null;
    }

    private int controllerCapacityMb() {
        return TankMultiblockLogic.capacityMb(width * width * height);
    }

    private MoltaFluidStack combinedFluidInternal() {
        if (overflow.isEmpty()) {
            return fluid.copy();
        }
        if (fluid.isEmpty()) {
            return overflow.copy();
        }
        MoltaFluidStack combined = fluid.copy();
        combined.setAmount(fluid.getAmount() + overflow.getAmount());
        return combined;
    }

    /** Sets the total fluid, overflowing anything past the capacity. */
    private void setFluidTotal(MoltaFluidStack stack) {
        fluid = MoltaFluidStack.EMPTY;
        overflow = MoltaFluidStack.EMPTY;
        if (stack.isEmpty()) {
            markDirtyInternal(false);
            return;
        }
        int capacity = controllerCapacityMb();
        int mainAmount = Math.min(capacity, stack.getAmount());
        fluid = stack.copyWithAmount(mainAmount);
        if (stack.getAmount() > capacity) {
            overflow = stack.copyWithAmount(stack.getAmount() - capacity);
        }
        markDirtyInternal(true);
    }

    private void normalizeOverflow() {
        if (overflow.isEmpty() || fluid.getAmount() >= controllerCapacityMb()) {
            return;
        }
        int move = Math.min(controllerCapacityMb() - fluid.getAmount(), overflow.getAmount());
        if (move <= 0) {
            return;
        }
        fluid = fluid.isEmpty() ? overflow.copyWithAmount(move)
                : fluid.copyWithAmount(fluid.getAmount() + move);
        int left = overflow.getAmount() - move;
        overflow = left <= 0 ? MoltaFluidStack.EMPTY : overflow.copyWithAmount(left);
    }

    private void clearFluidInternal() {
        boolean had = !fluid.isEmpty() || !overflow.isEmpty();
        fluid = MoltaFluidStack.EMPTY;
        overflow = MoltaFluidStack.EMPTY;
        markDirtyInternal(had);
    }

    private void markDirtyInternal(boolean notifyComparators) {
        dirty = true;
        setChanged();
        if (notifyComparators && level instanceof ServerLevel serverLevel) {
            serverLevel.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    /** Server tick: sync visual connectivity once on load, then thin client sync to every 8 ticks while dirty. */
    public void serverTick() {
        if (level == null || level.isClientSide() || !isController()) {
            return;
        }
        if (!visualSynced) {
            visualSynced = true;
            syncPrismVisualStates(level, new Prism(toLogic(worldPosition), width, height));
        }
        if (!dirty) {
            return;
        }
        syncTicks++;
        if (syncTicks % 8 != 0) {
            return;
        }
        dirty = false;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private static final Direction[] VERTICAL_DIRS = {Direction.UP, Direction.DOWN};

    /**
     * Synchronises TOP/BOTTOM visual properties for every block in a merged
     * vertical column so stacked segments join seamlessly without horizontal
     * connections.
     */
    private static void syncPrismVisualStates(Level level, Prism prism) {
        int minY = prism.min().y();
        int maxY = minY + prism.height() - 1;
        for (Pos3i logicPos : prism.blocks()) {
            BlockPos blockPos = toBlockPos(logicPos);
            if (!level.isLoaded(blockPos)) {
                continue;
            }
            BlockState current = level.getBlockState(blockPos);
            if (!(current.getBlock() instanceof CastIronTankBlock)) {
                continue;
            }
            BlockState desired = current
                    .setValue(CastIronTankBlock.TOP, logicPos.y() == maxY)
                    .setValue(CastIronTankBlock.BOTTOM, logicPos.y() == minY);
            if (!desired.equals(current)) {
                level.setBlock(blockPos, desired,
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                                | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    // ------------------------------------------------------------------
    // Placement merge / break dissolve (shared by the block hooks)
    // ------------------------------------------------------------------

    /**
     * Attempts to merge the tank block at {@code pos} with its connected
     * neighbours. Only a valid single cuboid through the pure logic merges;
     * anything else leaves every existing structure exactly as it was.
     *
     * @return whether a merge happened
     */
    public static boolean tryMergeAt(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return false;
        }
        CastIronTankBlockEntity placed = tankAt(level, pos);
        if (placed == null || !placed.isController() || placed.width > 1 || placed.height > 1) {
            return false;
        }
        Set<BlockPos> component = connectedComponent(level, pos);
        if (component.size() <= 1) {
            return false;
        }

        // Partition the component by the structure each block belongs to.
        Map<BlockPos, Set<Pos3i>> blocksByController = new LinkedHashMap<>();
        Map<BlockPos, MoltaFluidStack> fluidByController = new LinkedHashMap<>();
        for (BlockPos blockPos : component) {
            CastIronTankBlockEntity blockBe = tankAt(level, blockPos);
            if (blockBe == null) {
                return false;
            }
            BlockPos controllerPos = blockBe.getControllerPos();
            blocksByController.computeIfAbsent(controllerPos, key -> new LinkedHashSet<>())
                    .add(toLogic(blockPos));
            if (!fluidByController.containsKey(controllerPos)) {
                CastIronTankBlockEntity controllerBe = tankAt(level, controllerPos);
                if (controllerBe == null || !controllerBe.isController()) {
                    return false;
                }
                fluidByController.put(controllerPos, controllerBe.combinedFluidInternal());
            }
        }

        MoltaFluidStack placedFluid = placed.combinedFluidInternal();
        List<StructureInput> neighbours = new ArrayList<>();
        MoltaFluidStack sourceFluid = placedFluid;
        for (Map.Entry<BlockPos, Set<Pos3i>> entry : blocksByController.entrySet()) {
            if (entry.getKey().equals(pos)) {
                continue;
            }
            MoltaFluidStack stack = fluidByController.get(entry.getKey());
            neighbours.add(new StructureInput(entry.getValue(), fluidIdOf(stack), stack.getAmount()));
            if (sourceFluid.isEmpty() && !stack.isEmpty()) {
                sourceFluid = stack;
            }
        }
        Optional<MergePlan> plan;
        try {
            plan = TankMultiblockLogic.planMergeAll(toLogic(pos), fluidIdOf(placedFluid),
                    placedFluid.getAmount(), neighbours);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        if (plan.isEmpty()) {
            return false;
        }
        Prism prism = plan.get().prism();
        BlockPos newControllerPos = toBlockPos(prism.min());
        // Already one structure with exactly these bounds: nothing to do.
        if (blocksByController.size() == 1 && blocksByController.containsKey(newControllerPos)
                && blocksByController.get(newControllerPos).size() == component.size()) {
            CastIronTankBlockEntity existing = tankAt(level, newControllerPos);
            if (existing != null && existing.width == prism.width() && existing.height == prism.height()) {
                return false;
            }
        }

        MoltaFluidStack total = plan.get().totalAmountMb() <= 0 || sourceFluid.isEmpty()
                ? MoltaFluidStack.EMPTY
                : sourceFluid.copyWithAmount(plan.get().totalAmountMb());
        for (Pos3i logicPos : prism.blocks()) {
            BlockPos blockPos = toBlockPos(logicPos);
            CastIronTankBlockEntity blockBe = tankAt(level, blockPos);
            if (blockBe == null) {
                continue;
            }
            blockBe.controllerOffset = new Vec3i(
                    logicPos.x() - prism.min().x(),
                    logicPos.y() - prism.min().y(),
                    logicPos.z() - prism.min().z());
            blockBe.fluid = MoltaFluidStack.EMPTY;
            blockBe.overflow = MoltaFluidStack.EMPTY;
            if (blockPos.equals(newControllerPos)) {
                blockBe.width = prism.width();
                blockBe.height = prism.height();
                blockBe.setFluidTotal(total);
            } else {
                blockBe.width = 1;
                blockBe.height = 1;
            }
            blockBe.markDirtyInternal(false);
            level.sendBlockUpdated(blockPos, blockBe.getBlockState(), blockBe.getBlockState(), 3);
        }
        syncPrismVisualStates(level, prism);
        return true;
    }

    /** Set by the block's {@code playerWillDestroy} for creative breaks, consumed on removal. */
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void suppressNextDrop() {
        SUPPRESS_NEXT_DROP.set(Boolean.TRUE);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) {
            SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
            return;
        }
        boolean pickupSuppressed = HammerPickupHelper.isSuppressingDrop(pos);
        try {
            MoltaFluidStack brokenShare = pickupSuppressed
                    ? MoltaFluidStack.EMPTY
                    : dissolveOnBreak(level, pos);
            boolean suppressed = pickupSuppressed || Boolean.TRUE.equals(SUPPRESS_NEXT_DROP.get());
            if (!suppressed) {
                ItemStack drop = new ItemStack(ModItems.CAST_IRON_TANK.get());
                if (!brokenShare.isEmpty()) {
                    drop.set(ModDataComponents.TANK_FLUID.get(), MoltaSimpleFluidContent.copyOf(brokenShare));
                }
                Block.popResource(level, pos, drop);
            }
        } finally {
            SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
        }
    }

    /**
     * Dissolves the structure containing {@code brokenPos} after that block
     * was removed: the remaining blocks are regrouped into valid cuboids
     * (or single blocks) and the fluid is redistributed per the pure logic.
     *
     * @return the broken block's share, to be saved on its dropped item
     */
    public static MoltaFluidStack dissolveOnBreak(Level level, BlockPos brokenPos) {
        if (level.isClientSide()) {
            return MoltaFluidStack.EMPTY;
        }
        // During onRemove the broken position's state may already be air, but
        // its block entity is still present until the level removes it.
        if (!level.isLoaded(brokenPos)) {
            return MoltaFluidStack.EMPTY;
        }
        CastIronTankBlockEntity brokenBe = level.getBlockEntity(brokenPos) instanceof CastIronTankBlockEntity tank
                ? tank : null;
        if (brokenBe == null) {
            return MoltaFluidStack.EMPTY;
        }
        BlockPos controllerPos = brokenBe.getControllerPos();
        CastIronTankBlockEntity controller = controllerPos.equals(brokenPos) ? brokenBe
                : tankAt(level, controllerPos);
        if (controller == null || !controller.isController()) {
            return brokenBe.isController() ? brokenBe.combinedFluidInternal() : MoltaFluidStack.EMPTY;
        }
        MoltaFluidStack total = controller.combinedFluidInternal();
        Prism oldPrism = new Prism(toLogic(controllerPos), controller.width, controller.height);
        Set<BlockPos> remaining = new LinkedHashSet<>();
        for (Pos3i logicPos : oldPrism.blocks()) {
            BlockPos blockPos = toBlockPos(logicPos);
            if (!blockPos.equals(brokenPos) && tankAt(level, blockPos) != null) {
                remaining.add(blockPos);
            }
        }
        if (remaining.isEmpty()) {
            controller.clearFluidInternal();
            return total.getAmount() > TankMultiblockLogic.PER_BLOCK_MB
                    ? total.copyWithAmount(TankMultiblockLogic.PER_BLOCK_MB) : total;
        }

        Set<Pos3i> remainingLogic = new LinkedHashSet<>();
        for (BlockPos blockPos : remaining) {
            remainingLogic.add(toLogic(blockPos));
        }
        BreakPlan plan;
        try {
            plan = TankMultiblockLogic.planBreak(fluidIdOf(total), total.getAmount(), remainingLogic);
        } catch (IllegalArgumentException invalid) {
            // Corrupt overfilled save: clamp to the redistributable total.
            int clamped = Math.min(total.getAmount(),
                    TankMultiblockLogic.capacityMb(remaining.size() + 1));
            plan = TankMultiblockLogic.planBreak(fluidIdOf(total), clamped, remainingLogic);
        }

        // Regroup: each connected component stays whole when it is a valid
        // prism, otherwise its blocks become independent 1x1 tanks.
        List<Set<BlockPos>> targets = new ArrayList<>();
        for (Set<BlockPos> component : connectedComponents(remaining)) {
            Set<Pos3i> componentLogic = new LinkedHashSet<>();
            for (BlockPos blockPos : component) {
                componentLogic.add(toLogic(blockPos));
            }
            if (TankMultiblockLogic.prismOf(componentLogic).isPresent()) {
                targets.add(component);
            } else {
                for (BlockPos blockPos : component) {
                    targets.add(Set.of(blockPos));
                }
            }
        }

        for (Set<BlockPos> target : targets) {
            Prism targetPrism = TankMultiblockLogic.prismOf(toLogicSet(target))
                    .orElseGet(() -> new Prism(toLogic(target.iterator().next()), 1, 1));
            BlockPos targetController = toBlockPos(targetPrism.min());
            int amount = 0;
            for (BlockPos blockPos : target) {
                amount += plan.remainingByBlock().getOrDefault(toLogic(blockPos), 0);
            }
            for (BlockPos blockPos : target) {
                CastIronTankBlockEntity blockBe = tankAt(level, blockPos);
                if (blockBe == null) {
                    continue;
                }
                blockBe.controllerOffset = new Vec3i(
                        blockPos.getX() - targetController.getX(),
                        blockPos.getY() - targetController.getY(),
                        blockPos.getZ() - targetController.getZ());
                blockBe.fluid = MoltaFluidStack.EMPTY;
                blockBe.overflow = MoltaFluidStack.EMPTY;
                if (blockPos.equals(targetController)) {
                    blockBe.width = targetPrism.width();
                    blockBe.height = targetPrism.height();
                    blockBe.setFluidTotal(amount <= 0 || total.isEmpty()
                            ? MoltaFluidStack.EMPTY : total.copyWithAmount(amount));
                } else {
                    blockBe.width = 1;
                    blockBe.height = 1;
                }
                blockBe.markDirtyInternal(false);
                level.sendBlockUpdated(blockPos, blockBe.getBlockState(), blockBe.getBlockState(), 3);
            }
            syncPrismVisualStates(level, targetPrism);
        }
        return plan.brokenShareMb() <= 0 || total.isEmpty()
                ? MoltaFluidStack.EMPTY : total.copyWithAmount(plan.brokenShareMb());
    }

    private static Set<BlockPos> connectedComponent(Level level, BlockPos start) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (Direction dir : VERTICAL_DIRS) {
                BlockPos next = current.relative(dir);
                if (!seen.contains(next) && level.isLoaded(next) && tankAt(level, next) != null) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    private static List<Set<BlockPos>> connectedComponents(Set<BlockPos> blocks) {
        List<Set<BlockPos>> components = new ArrayList<>();
        Set<BlockPos> unvisited = new LinkedHashSet<>(blocks);
        while (!unvisited.isEmpty()) {
            BlockPos start = unvisited.iterator().next();
            Set<BlockPos> component = new LinkedHashSet<>();
            Deque<BlockPos> queue = new ArrayDeque<>();
            component.add(start);
            queue.add(start);
            unvisited.remove(start);
            while (!queue.isEmpty()) {
                BlockPos current = queue.poll();
                for (Direction dir : VERTICAL_DIRS) {
                    BlockPos next = current.relative(dir);
                    if (unvisited.remove(next)) {
                        component.add(next);
                        queue.add(next);
                    }
                }
            }
            components.add(component);
        }
        return components;
    }

    private static Set<Pos3i> toLogicSet(Set<BlockPos> blocks) {
        Set<Pos3i> logic = new LinkedHashSet<>();
        for (BlockPos blockPos : blocks) {
            logic.add(toLogic(blockPos));
        }
        return logic;
    }

    private static Pos3i toLogic(BlockPos pos) {
        return new Pos3i(pos.getX(), pos.getY(), pos.getZ());
    }

    private static BlockPos toBlockPos(Pos3i pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }

    private static String fluidIdOf(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        var key = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return key != null ? key.toString() : null;
    }

    @Nullable
    private static CastIronTankBlockEntity tankAt(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (!(level.getBlockState(pos).getBlock() instanceof CastIronTankBlock)) {
            return null;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        return entity instanceof CastIronTankBlockEntity tank ? tank : null;
    }

    // ------------------------------------------------------------------
    // Fluid handler (controller view: main tank + overflow drain-first)
    // ------------------------------------------------------------------

    private final class TankHandler implements MoltaFluidHandler {
        private int txDepth;
        private boolean pendingDirty;

        private record TankSnapshot(MoltaFluidStack fluid, MoltaFluidStack overflow,
                int previousDepth, boolean previousDirty) {
        }

        private void notifyDirty() {
            if (txDepth > 0) {
                pendingDirty = true;
            } else {
                markDirtyInternal(true);
            }
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? combinedFluidInternal() : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? controllerCapacityMb() + overflow.getAmount() : 0;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            if (tank != 0 || stack.isEmpty() || FluidPipeBlockEntity.isHotFluid(stack)) {
                return false;
            }
            MoltaFluidStack current = combinedFluidInternal();
            return current.isEmpty() || current.isFluidEqual(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isFluidValid(0, resource)) {
                return 0;
            }
            int space = controllerCapacityMb() - fluid.getAmount();
            if (space <= 0) {
                return 0;
            }
            int accepted = Math.min(space, resource.getAmount());
            if (action == FluidAction.EXECUTE && accepted > 0) {
                fluid = fluid.isEmpty() ? resource.copyWithAmount(accepted)
                        : fluid.copyWithAmount(fluid.getAmount() + accepted);
                notifyDirty();
            }
            return accepted;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            MoltaFluidStack current = combinedFluidInternal();
            if (current.isEmpty() || resource.isEmpty() || !current.isFluidEqual(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            return drainInternal(Math.min(resource.getAmount(), current.getAmount()), action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            MoltaFluidStack current = combinedFluidInternal();
            if (current.isEmpty() || maxDrain <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            return drainInternal(Math.min(maxDrain, current.getAmount()), action);
        }

        private MoltaFluidStack drainInternal(int want, FluidAction action) {
            MoltaFluidStack drained = combinedFluidInternal().copyWithAmount(want);
            if (action != FluidAction.EXECUTE || want <= 0) {
                return drained;
            }
            int fromOverflow = Math.min(overflow.getAmount(), want);
            if (fromOverflow > 0) {
                int left = overflow.getAmount() - fromOverflow;
                overflow = left <= 0 ? MoltaFluidStack.EMPTY : overflow.copyWithAmount(left);
            }
            int fromMain = want - fromOverflow;
            if (fromMain > 0) {
                int left = fluid.getAmount() - fromMain;
                fluid = left <= 0 ? MoltaFluidStack.EMPTY : fluid.copyWithAmount(left);
            }
            notifyDirty();
            return drained;
        }

        @Override
        public Object captureSnapshot() {
            TankSnapshot snap = new TankSnapshot(fluid.copy(), overflow.copy(), txDepth, pendingDirty);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof TankSnapshot snap) {
                fluid = snap.fluid().isEmpty() ? MoltaFluidStack.EMPTY : snap.fluid().copy();
                overflow = snap.overflow().isEmpty() ? MoltaFluidStack.EMPTY : snap.overflow().copy();
                txDepth = Math.max(0, snap.previousDepth());
                pendingDirty = snap.previousDirty();
            }
        }

        @Override
        public void onFinalCommit() {
            boolean notify = txDepth > 0 && pendingDirty;
            txDepth = 0;
            pendingDirty = false;
            if (notify) {
                markDirtyInternal(true);
            }
        }
    }

    // ------------------------------------------------------------------
    // Persistence / client sync
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Width", width);
        output.putInt("Height", height);
        output.putInt("OffsetX", controllerOffset.getX());
        output.putInt("OffsetY", controllerOffset.getY());
        output.putInt("OffsetZ", controllerOffset.getZ());
        if (!fluid.isEmpty()) {
            output.store("Fluid", MoltaFluidStack.CODEC, fluid);
        }
        if (!overflow.isEmpty()) {
            output.store("Overflow", MoltaFluidStack.CODEC, overflow);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        width = Math.max(1, input.getIntOr("Width", 0));
        height = Math.max(1, input.getIntOr("Height", 0));
        controllerOffset = new Vec3i(input.getIntOr("OffsetX", 0), input.getIntOr("OffsetY", 0), input.getIntOr("OffsetZ", 0));
        if (width == 0 || height == 0) {
            width = 1;
            height = 1;
        }
        fluid = input.read("Fluid", MoltaFluidStack.CODEC).orElse(MoltaFluidStack.EMPTY);
        overflow = input.read("Overflow", MoltaFluidStack.CODEC).orElse(MoltaFluidStack.EMPTY);
        // Loaded over-capacity fluid is held safely in the overflow stack.
        int capacity = controllerCapacityMb();
        if (fluid.getAmount() > capacity) {
            int excess = fluid.getAmount() - capacity;
            MoltaFluidStack excessStack = fluid.copyWithAmount(excess);
            fluid = fluid.copyWithAmount(capacity);
            if (overflow.isEmpty()) {
                overflow = excessStack;
            } else if (overflow.isFluidEqual(excessStack)) {
                overflow = overflow.copyWithAmount(overflow.getAmount() + excess);
            }
        }
        normalizeOverflow();
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
