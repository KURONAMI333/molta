package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.MoltenTroughLogic;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.MoltaFluids;
import com.kuronami.molta.registry.block.MoltenSpoutBlock;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;

import javax.annotation.Nullable;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Open trough segment: holds one hot fluid, equalizes with neighbouring
 * troughs, drains into a backing spout first, and pulls from upstream
 * machines and tanks. A gated side never transfers in either direction.
 */
public class MoltenTroughBlockEntity extends BlockEntity {

    public static final TagKey<Fluid> TROUGH_FLUIDS = TagKey.create(Registries.FLUID,
            net.minecraft.resources.Identifier.fromNamespaceAndPath("molta", "trough_fluids"));

    private final MoltaFluidTank tank = new MoltaFluidTank(MoltenTroughLogic.TROUGH_CAPACITY_MB,
            stack -> isHotFluid(stack)) {
        @Override
        protected void onContentsChanged() {
            super.onContentsChanged();
            onTankChanged();
        }
    };

    private MoltaFluidStack renderFluid = MoltaFluidStack.EMPTY;
    private int flowHold = -1;
    private int ticksSinceHot = Integer.MAX_VALUE / 2;
    private long tickCounter;

    public MoltenTroughBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MOLTEN_TROUGH.get(), pos, state);
    }

    public static boolean isHotFluid(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(TROUGH_FLUIDS)
                || MoltaTransfer.get().getFluidTemperature(stack) >= MoltenTroughLogic.MIN_HOT_TEMPERATURE;
    }

    public MoltaFluidTank getTank() {
        return tank;
    }

    public int getAmount() {
        return tank.getFluidAmount();
    }

    public MoltaFluidStack getRenderFluid() {
        return renderFluid;
    }

    public boolean isFlowHoldActive() {
        return flowHold > 0;
    }

    public boolean isGateClosed(Direction side) {
        if (side == null || !side.getAxis().isHorizontal()) {
            return false;
        }
        return getBlockState().getValue(MoltenTroughBlock.propertyFor(side))
                == MoltenTroughBlock.TroughSide.GATE;
    }

    public MoltenTroughLogic.TankState snapshot() {
        MoltaFluidStack fluid = tank.getFluidInTank(0);
        String id = "";
        if (!fluid.isEmpty()) {
            var key = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
            id = key != null ? key.toString() : "";
        }
        return new MoltenTroughLogic.TankState(id, fluid.getAmount(),
                MoltenTroughLogic.TROUGH_CAPACITY_MB, true);
    }

    public void markFlow() {
        flowHold = MoltenTroughLogic.FLOW_HOLD_TICKS;
    }

    /** Returns true when {@code dir} faces a trough, a backing spout, or a fluid handler. */
    public boolean canConnectTo(Direction dir) {
        Level lvl = level;
        if (lvl == null || dir == null || !dir.getAxis().isHorizontal()) {
            return false;
        }
        BlockPos neighborPos = worldPosition.relative(dir);
        if (!lvl.isLoaded(neighborPos)) {
            return false;
        }
        BlockState neighborState = lvl.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof MoltenTroughBlock) {
            return true;
        }
        if (neighborState.getBlock() instanceof MoltenSpoutBlock) {
            return neighborState.getValue(MoltenSpoutBlock.FACING) == dir;
        }
        return MoltaTransfer.get().findBlockFluid(lvl, neighborPos, dir.getOpposite()) != null;
    }

    /**
     * Toggles a connected side between OPEN and a gated state. Unconnected outer
     * walls stay WALL so hammering an open-air wall never opens briefly and snaps
     * shut. Adjacent troughs toggle both matching faces together so opening from
     * either side stays open across connection ticks. A gated face is GATE_OPEN
     * while a redstone signal is present on it (or on the shared neighbouring
     * trough) and GATE otherwise, so unpowered use stays identical to before.
     */
    public boolean toggleGate(Direction side) {
        Level lvl = level;
        if (lvl == null || lvl.isClientSide() || side == null || !side.getAxis().isHorizontal()) {
            return false;
        }
        if (!canConnectTo(side)) {
            return false;
        }
        BlockState state = getBlockState();
        var property = MoltenTroughBlock.propertyFor(side);
        BlockPos neighborPos = worldPosition.relative(side);
        boolean selfPowered = lvl.hasNeighborSignal(worldPosition);
        if (lvl.getBlockEntity(neighborPos) instanceof MoltenTroughBlockEntity other) {
            Direction opposite = side.getOpposite();
            var otherProperty = MoltenTroughBlock.propertyFor(opposite);
            BlockState otherState = other.getBlockState();
            boolean currentlyClosed = state.getValue(property).isGated()
                    || otherState.getValue(otherProperty).isGated();
            MoltenTroughBlock.TroughSide next;
            if (currentlyClosed) {
                next = MoltenTroughBlock.TroughSide.OPEN;
            } else {
                boolean open = MoltenTroughLogic.isRedstoneGateOpen(selfPowered,
                        lvl.hasNeighborSignal(neighborPos));
                next = open ? MoltenTroughBlock.TroughSide.GATE_OPEN : MoltenTroughBlock.TroughSide.GATE;
            }
            lvl.setBlock(worldPosition, state.setValue(property, next),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
            BlockState latestOther = other.getBlockState();
            if (latestOther.getBlock() instanceof MoltenTroughBlock) {
                lvl.setBlock(neighborPos, latestOther.setValue(otherProperty, next),
                        net.minecraft.world.level.block.Block.UPDATE_ALL);
            }
        } else {
            var current = state.getValue(property);
            MoltenTroughBlock.TroughSide next;
            if (current.isGated()) {
                next = MoltenTroughBlock.TroughSide.OPEN;
            } else {
                boolean open = MoltenTroughLogic.isRedstoneGateOpen(selfPowered, false);
                next = open ? MoltenTroughBlock.TroughSide.GATE_OPEN : MoltenTroughBlock.TroughSide.GATE;
            }
            lvl.setBlock(worldPosition, state.setValue(property, next),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
        MoltaSoundCues.playHammerStrike(lvl, worldPosition, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.05F);
        return true;
    }

    /**
     * Aligns this trough's gated sides with the current redstone signal.
     * A gate shared with an adjacent trough opens while either trough is
     * powered; a gate facing a spout, machine or tank opens on this trough's
     * own signal. OPEN and WALL sides are never changed by redstone. Only a
     * GATE to GATE_OPEN (or back) transition triggers a block update and a
     * soft metallic slide cue.
     */
    public void syncRedstoneGates() {
        Level lvl = level;
        if (lvl == null || lvl.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        BlockState updated = state;
        boolean selfPowered = lvl.hasNeighborSignal(worldPosition);
        boolean changed = false;
        boolean opened = false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var property = MoltenTroughBlock.propertyFor(dir);
            var side = state.getValue(property);
            if (!side.isGated()) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            boolean open;
            if (lvl.getBlockEntity(neighborPos) instanceof MoltenTroughBlockEntity) {
                open = MoltenTroughLogic.isRedstoneGateOpen(selfPowered, lvl.hasNeighborSignal(neighborPos));
            } else if (isSideConnected(lvl, worldPosition, dir)) {
                open = MoltenTroughLogic.isRedstoneGateOpen(selfPowered, false);
            } else {
                continue;
            }
            var next = open ? MoltenTroughBlock.TroughSide.GATE_OPEN : MoltenTroughBlock.TroughSide.GATE;
            if (side != next) {
                updated = updated.setValue(property, next);
                changed = true;
                opened = open;
            }
        }
        if (changed) {
            lvl.setBlock(worldPosition, updated, net.minecraft.world.level.block.Block.UPDATE_ALL);
            MoltaSoundCues.playHammerStrike(lvl, worldPosition, net.minecraft.sounds.SoundSource.BLOCKS,
                    0.35F, opened ? 1.25F : 0.90F);
        }
    }

    /** True when {@code dir} faces a trough, a backing spout, or a fluid handler. */
    private static boolean isSideConnected(Level lvl, BlockPos pos, Direction dir) {
        BlockPos neighborPos = pos.relative(dir);
        if (!lvl.isLoaded(neighborPos)) {
            return false;
        }
        BlockState neighborState = lvl.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof MoltenTroughBlock) {
            return true;
        }
        if (neighborState.getBlock() instanceof MoltenSpoutBlock) {
            return neighborState.getValue(MoltenSpoutBlock.FACING) == dir;
        }
        return MoltaTransfer.get().findBlockFluid(lvl, neighborPos, dir.getOpposite()) != null;
    }

    public void serverTick() {
        Level lvl = level;
        if (lvl == null || lvl.isClientSide()) {
            return;
        }
        tickCounter++;
        boolean flowed = false;

        if (lvl.getGameTime() % 2L == 0L) {
            flowed |= pullUpstream();
            flowed |= pushToSpouts();
            flowed |= pushToTroughs();
            flowed |= pushToMachines();
        }

        flowHold = MoltenTroughLogic.tickFlowHold(flowHold, flowed);
        updateVisualState();

        if (tickCounter % 20L == 0L) {
            updateConnections();
            damageEntitiesOnFluid();
        }
    }

    private boolean pullUpstream() {
        Level lvl = level;
        boolean flowed = false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (isGateClosed(dir)) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!lvl.isLoaded(neighborPos)) {
                continue;
            }
            BlockState neighborState = lvl.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof MoltenSpoutBlock) {
                continue; // The spout pulls from this trough itself.
            }
            BlockEntity neighborBe = lvl.getBlockEntity(neighborPos);
            if (neighborBe instanceof MoltenTroughBlockEntity other) {
                if (other.isGateClosed(dir.getOpposite())) {
                    continue;
                }
                var result = MoltenTroughLogic.stepEqualize(other.snapshot(), snapshot());
                if (result.moved() > 0) {
                    MoltaFluidStack drained = other.tank.drain(result.moved(), MoltaFluidHandler.FluidAction.EXECUTE);
                    int filled = tank.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE);
                    if (filled > 0) {
                        other.markFlow();
                        flowed = true;
                    }
                }
                continue;
            }
            MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(lvl, neighborPos, dir.getOpposite());
            if (handler == null) {
                continue;
            }
            // A neighbour with room for our fluid is a downstream target: the
            // push pass owns it, and pulling from it too would just loop.
            if (!tank.isEmpty() && handler.fill(tank.getFluid().copy(),
                    MoltaFluidHandler.FluidAction.SIMULATE) > 0) {
                continue;
            }
            MoltaFluidStack sim = handler.drain(MoltenTroughLogic.TRANSFER_PER_STEP_MB,
                    MoltaFluidHandler.FluidAction.SIMULATE);
            if (sim.isEmpty() || !isHotFluid(sim)) {
                continue;
            }
            int accepted = tank.fill(sim, MoltaFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            MoltaFluidStack drained = handler.drain(sim.copyWithAmount(accepted),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty() && tank.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE) > 0) {
                flowed = true;
            }
        }
        return flowed;
    }

    /**
     * Pushes trough fluid into adjacent accepting handlers (alloy mixer,
     * casting stamper, tanks...). {@link #pullUpstream()} leaves a neighbour
     * with room alone, so the same tank is never drained and refilled in a
     * loop.
     */
    private boolean pushToMachines() {
        Level lvl = level;
        if (lvl == null || tank.getFluidAmount() <= 0) {
            return false;
        }
        boolean flowed = false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (isGateClosed(dir) || tank.getFluidAmount() <= 0) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!lvl.isLoaded(neighborPos)) {
                continue;
            }
            BlockState neighborState = lvl.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof MoltenTroughBlock
                    || neighborState.getBlock() instanceof MoltenSpoutBlock) {
                continue; // Handled by the trough and spout passes.
            }
            MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(lvl, neighborPos, dir.getOpposite());
            if (handler == null) {
                continue;
            }
            MoltaFluidStack available = tank.getFluidInTank(0);
            if (available.isEmpty()) {
                continue;
            }
            MoltaFluidStack offer = available.copyWithAmount(
                    Math.min(MoltenTroughLogic.TRANSFER_PER_STEP_MB, available.getAmount()));
            int accepted = handler.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            MoltaFluidStack drained = tank.drain(accepted, MoltaFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty() && handler.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE) > 0) {
                flowed = true;
            }
        }
        return flowed;
    }

    private boolean pushToSpouts() {
        Level lvl = level;
        boolean flowed = false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (isGateClosed(dir) || tank.getFluidAmount() <= 0) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!lvl.isLoaded(neighborPos)) {
                continue;
            }
            BlockState neighborState = lvl.getBlockState(neighborPos);
            if (!(neighborState.getBlock() instanceof MoltenSpoutBlock)) {
                continue;
            }
            if (neighborState.getValue(MoltenSpoutBlock.FACING) != dir) {
                continue; // Spout back must face this trough.
            }
            if (!(lvl.getBlockEntity(neighborPos) instanceof MoltenSpoutBlockEntity spout)) {
                continue;
            }
            var result = MoltenTroughLogic.stepToSpout(snapshot(), spout.snapshot());
            if (result.moved() > 0) {
                MoltaFluidStack drained = tank.drain(result.moved(), MoltaFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty() && spout.getTank().fill(drained, MoltaFluidHandler.FluidAction.EXECUTE) > 0) {
                    spout.onExternalInflow();
                    flowed = true;
                }
            }
        }
        return flowed;
    }

    private boolean pushToTroughs() {
        Level lvl = level;
        boolean flowed = false;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (isGateClosed(dir) || tank.getFluidAmount() <= 0) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!lvl.isLoaded(neighborPos)) {
                continue;
            }
            BlockState neighborState = lvl.getBlockState(neighborPos);
            if (!(neighborState.getBlock() instanceof MoltenTroughBlock)) {
                continue;
            }
            if (!(lvl.getBlockEntity(neighborPos) instanceof MoltenTroughBlockEntity other)) {
                continue;
            }
            if (other.isGateClosed(dir.getOpposite())) {
                continue;
            }
            var result = MoltenTroughLogic.stepEqualize(snapshot(), other.snapshot());
            if (result.moved() > 0) {
                MoltaFluidStack drained = tank.drain(result.moved(), MoltaFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty() && other.tank.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE) > 0) {
                    other.markFlow();
                    flowed = true;
                }
            }
        }
        return flowed;
    }

    private void updateVisualState() {
        Level lvl = level;
        if (lvl == null) {
            return;
        }
        MoltaFluidStack fluid = tank.getFluidInTank(0);
        if (!fluid.isEmpty()) {
            renderFluid = fluid.copy();
        }
        boolean hotNow = !fluid.isEmpty();
        ticksSinceHot = MoltenTroughLogic.nextTicksSinceHot(hotNow, ticksSinceHot);
        BlockState state = getBlockState();
        boolean newLit = MoltenTroughLogic.updateLit(state.getValue(MoltenTroughBlock.LIT), hotNow, ticksSinceHot);
        MoltenTroughBlock.FluidVisual visual;
        if (fluid.isEmpty()) {
            visual = MoltenTroughBlock.FluidVisual.EMPTY;
        } else if (MoltaFluids.isLava(fluid.getFluid())) {
            visual = MoltenTroughBlock.FluidVisual.LAVA;
        } else {
            visual = MoltenTroughBlock.FluidVisual.MOLTEN;
        }
        if (newLit != state.getValue(MoltenTroughBlock.LIT)
                || visual != state.getValue(MoltenTroughBlock.FLUID_VISUAL)) {
            lvl.setBlock(worldPosition, state.setValue(MoltenTroughBlock.LIT, newLit)
                    .setValue(MoltenTroughBlock.FLUID_VISUAL, visual),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    /** Computes the connected block state without mutating {@code GATE} sides. */
    public static BlockState computeConnectedState(Level lvl, BlockPos pos, BlockState state) {
        BlockState updated = state;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            var property = MoltenTroughBlock.propertyFor(dir);
            var side = state.getValue(property);
            if (side.isGated()) {
                continue;
            }
            BlockPos neighborPos = pos.relative(dir);
            MoltenTroughBlock.TroughSide desired = MoltenTroughBlock.TroughSide.WALL;
            if (lvl.isLoaded(neighborPos)) {
                BlockState neighborState = lvl.getBlockState(neighborPos);
                if (neighborState.getBlock() instanceof MoltenTroughBlock) {
                    BlockEntity neighborBe = lvl.getBlockEntity(neighborPos);
                    boolean otherGate = neighborBe instanceof MoltenTroughBlockEntity other
                            && other.isGateClosed(dir.getOpposite());
                    if (!otherGate) {
                        desired = MoltenTroughBlock.TroughSide.OPEN;
                    }
                } else if (neighborState.getBlock() instanceof MoltenSpoutBlock) {
                    if (neighborState.getValue(MoltenSpoutBlock.FACING) == dir) {
                        desired = MoltenTroughBlock.TroughSide.OPEN;
                    }
                } else if (MoltaTransfer.get().findBlockFluid(lvl, neighborPos,
                        dir.getOpposite()) != null) {
                    desired = MoltenTroughBlock.TroughSide.OPEN;
                }
            }
            updated = updated.setValue(property, desired);
        }
        return updated;
    }

    /** Opens sides toward connected troughs, backing spouts and fluid handlers; gates stay shut. */
    public void updateConnections() {
        Level lvl = level;
        if (lvl == null || lvl.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        BlockState updated = computeConnectedState(lvl, worldPosition, state);
        if (!updated.equals(state)) {
            lvl.setBlock(worldPosition, updated, net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
        syncRedstoneGates();
    }

    private void damageEntitiesOnFluid() {
        Level lvl = level;
        if (!(lvl instanceof ServerLevel serverLevel)) {
            return;
        }
        if (tank.getFluidAmount() <= 0 && flowHold <= 0) {
            return;
        }
        AABB box = new AABB(worldPosition.getX(), worldPosition.getY(),
                worldPosition.getZ(), worldPosition.getX() + 1.0, worldPosition.getY() + 1.25,
                worldPosition.getZ() + 1.0);
        for (LivingEntity entity : lvl.getEntitiesOfClass(LivingEntity.class, box)) {
            if (entity.isSpectator() || !entity.isAlive()) {
                continue;
            }
            ItemStack feet = entity.getItemBySlot(EquipmentSlot.FEET);
            if (feet.is(ModItems.DWARVEN_BOOTS.get())
                    || feet.getItem() instanceof com.kuronami.molta.item.OverpressureBootsItem) {
                continue;
            }
            entity.hurt(lvl.damageSources().hotFloor(), 1.0F);
        }
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.35, worldPosition.getZ() + 0.5,
                2, 0.28, 0.08, 0.28, 0.02);
    }

    private void onTankChanged() {
        Level lvl = level;
        if (lvl == null) {
            return;
        }
        markFlow();
        setChanged();
        if (!lvl.isClientSide()) {
            MoltaFluidStack fluid = tank.getFluidInTank(0);
            if (!fluid.isEmpty()) {
                renderFluid = fluid.copy();
            }
            lvl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /**
     * External view: always returns a wrapper so cached fluid capabilities
     * stay live across redstone/hammer gate toggles, while enforcing
     * {@link #isGateClosed(Direction)} dynamically on every fill/drain call.
     */
    public MoltaFluidHandler externalHandler(@Nullable Direction side) {
        return new MoltaFluidHandler() {
            private boolean blocked() {
                return side != null && side.getAxis().isHorizontal() && isGateClosed(side);
            }

            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public MoltaFluidStack getFluidInTank(int t) {
                return t == 0 ? tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
            }

            @Override
            public int getTankCapacity(int t) {
                return t == 0 ? MoltenTroughLogic.TROUGH_CAPACITY_MB : 0;
            }

            @Override
            public boolean isFluidValid(int t, MoltaFluidStack stack) {
                return t == 0 && !blocked() && isHotFluid(stack) && tank.isFluidValid(t, stack);
            }

            @Override
            public int fill(MoltaFluidStack resource, FluidAction action) {
                if (blocked() || !isFluidValid(0, resource)) {
                    return 0;
                }
                return tank.fill(resource, action);
            }

            @Override
            public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
                if (blocked()) {
                    return MoltaFluidStack.EMPTY;
                }
                return tank.drain(resource, action);
            }

            @Override
            public MoltaFluidStack drain(int maxDrain, FluidAction action) {
                if (blocked()) {
                    return MoltaFluidStack.EMPTY;
                }
                return tank.drain(maxDrain, action);
            }

            @Override
            public Object captureSnapshot() {
                return tank.captureSnapshot();
            }

            @Override
            public void restoreSnapshot(Object snapshot) {
                tank.restoreSnapshot(snapshot);
            }

            @Override
            public void onFinalCommit() {
                tank.onFinalCommit();
            }
        };
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!tank.isEmpty()) {
            output.store("Fluid", MoltaFluidStack.CODEC, tank.getFluid());
        }
        output.putInt("FlowHold", flowHold);
        output.putInt("TicksSinceHot", Math.min(ticksSinceHot, 100000));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tank.setFluid(input.read("Fluid", MoltaFluidStack.CODEC).orElse(MoltaFluidStack.EMPTY));
        flowHold = input.getIntOr("FlowHold", 0);
        ticksSinceHot = input.getIntOr("TicksSinceHot", Integer.MAX_VALUE / 2);
        if (!tank.isEmpty()) {
            renderFluid = tank.getFluid().copy();
        } else if (flowHold <= 0) {
            renderFluid = MoltaFluidStack.EMPTY;
        }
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
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
