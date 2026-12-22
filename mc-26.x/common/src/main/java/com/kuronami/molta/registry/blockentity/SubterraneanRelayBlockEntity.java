package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.RelayMode;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.SubterraneanRelayBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
/**
 * Subterranean relay: one half of a hammer-paired underground link. While fed
 * superheated steam and linked to a loaded partner relay, it forwards its
 * fluid and item buffers to the partner; the receiving end pushes its buffers
 * into neighbouring pipes and containers.
 */
public class SubterraneanRelayBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity {
    public static final int STEAM_CAPACITY_MB = 8000;
    public static final int STEAM_PER_TICK = 40;
    public static final int BUFFER_CAPACITY_MB = 8000;
    public static final int BUFFER_SLOTS = 9;

    private final MachineAnimation<SubterraneanRelayBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    private final MoltaFluidTank steamTank = new MoltaFluidTank(STEAM_CAPACITY_MB,
            stack -> !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final MoltaFluidTank fluidBuffer = new MoltaFluidTank(BUFFER_CAPACITY_MB);
    private final MoltaItemInventory itemBuffer = new MoltaItemInventory(BUFFER_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final MoltaFluidHandler externalFluidHandler = new FillOnlyBufferHandler();

    @Nullable
    private BlockPos linkedPos;
    private RelayMode mode = RelayMode.SEND;
    private boolean active;

    public SubterraneanRelayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUBTERRANEAN_RELAY.get(), pos, state);
    }

    public MoltaFluidTank getSteamTank() {
        return steamTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public MoltaFluidTank getFluidBuffer() {
        return fluidBuffer;
    }

    public MoltaItemInventory getItemBuffer() {
        return itemBuffer;
    }

    public MoltaItemHandler getExternalItemHandler() {
        return itemBuffer;
    }

    @Nullable
    public BlockPos getLinkedPos() {
        return linkedPos;
    }

    public boolean isLinked() {
        return linkedPos != null;
    }

    public void setLinkedPos(@Nullable BlockPos linkedPos) {
        this.linkedPos = linkedPos;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public RelayMode getRelayMode() {
        return mode;
    }

    public void setRelayMode(RelayMode mode) {
        this.mode = mode == null ? RelayMode.SEND : mode;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public RelayMode toggleRelayMode() {
        setRelayMode(mode.toggled());
        return mode;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, steamTank.getFluidAmount() / (float) STEAM_CAPACITY_MB));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
        return itemBuffer;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        for (int i = 0; i < itemBuffer.getSlots(); i++) {
            ItemStack stack = itemBuffer.getStackInSlot(i);
            if (!stack.isEmpty()) {
                net.minecraft.world.entity.item.ItemEntity entity = new net.minecraft.world.entity.item.ItemEntity(
                        level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                itemBuffer.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (IMoltaMachine.shouldDropOnRemoval(pos)) {
            dropMachineContents(level, pos);
        }
    }

    public void serverTick() {
        if (level == null || level.isClientSide()) {
            return;
        }
        SubterraneanRelayBlockEntity partner = linkedPartner();
        if (partner == null) {
            syncActive(false);
            return;
        }
        boolean hasCargo = !fluidBuffer.isEmpty() || hasBufferedItems();
        boolean working = mode.transfersToPartner(hasCargo) || mode.ejectsToNeighbors(hasCargo);
        if (!working || steamTank.getFluidAmount() < STEAM_PER_TICK) {
            syncActive(false);
            return;
        }
        if (steamTank.drain(STEAM_PER_TICK, MoltaFluidHandler.FluidAction.EXECUTE).getAmount() < STEAM_PER_TICK) {
            syncActive(false);
            return;
        }
        if (mode.transfersToPartner(hasCargo)) {
            transferTo(partner);
        } else {
            ejectToNeighbors(partner);
        }
        syncActive(true);
        setChanged();
    }

    private boolean hasBufferedItems() {
        for (int slot = 0; slot < itemBuffer.getSlots(); slot++) {
            if (!itemBuffer.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void syncActive(boolean now) {
        if (now != active) {
            active = now;
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    @Nullable
    private SubterraneanRelayBlockEntity linkedPartner() {
        if (linkedPos == null || level == null || !level.isLoaded(linkedPos)) {
            return null;
        }
        if (level.getBlockEntity(linkedPos) instanceof SubterraneanRelayBlockEntity partner
                && !partner.worldPosition.equals(worldPosition)) {
            return partner;
        }
        return null;
    }

    private void transferTo(SubterraneanRelayBlockEntity partner) {
        MoltaFluidStack available = fluidBuffer.getFluid();
        if (!available.isEmpty()) {
            int accepted = partner.fluidBuffer.fill(available, MoltaFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0) {
                MoltaFluidStack moved = fluidBuffer.drain(accepted, MoltaFluidHandler.FluidAction.EXECUTE);
                partner.fluidBuffer.fill(moved, MoltaFluidHandler.FluidAction.EXECUTE);
            }
        }
        for (int slot = 0; slot < itemBuffer.getSlots(); slot++) {
            ItemStack stack = itemBuffer.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (int target = 0; target < partner.itemBuffer.getSlots() && !remaining.isEmpty(); target++) {
                remaining = partner.itemBuffer.insertItem(target, remaining, false);
            }
            itemBuffer.setStackInSlot(slot, remaining);
        }
    }

    private void ejectToNeighbors(SubterraneanRelayBlockEntity partner) {
        if (level == null) {
            return;
        }
        Direction facing = getBlockState().getValue(SubterraneanRelayBlock.FACING);
        Set<BlockPos> ownCells = new HashSet<>(
                MachinePlacementSupport.occupiedPositions(worldPosition, facing, SubterraneanRelayBlock.FOOTPRINT));
        Direction partnerFacing = partner.getBlockState().getValue(SubterraneanRelayBlock.FACING);
        Set<BlockPos> partnerCells = new HashSet<>(MachinePlacementSupport.occupiedPositions(
                partner.worldPosition, partnerFacing, SubterraneanRelayBlock.FOOTPRINT));
        for (BlockPos cell : ownCells) {
            for (Direction dir : Direction.values()) {
                BlockPos neighborPos = cell.relative(dir);
                if (ownCells.contains(neighborPos) || partnerCells.contains(neighborPos)) {
                    // Never eject back into the paired relay: that is the
                    // ping-pong the send/receive split exists to prevent.
                    continue;
                }
                ejectFluidTo(neighborPos, dir.getOpposite());
                ejectItemsTo(neighborPos, dir.getOpposite());
            }
        }
    }

    private void ejectFluidTo(BlockPos neighborPos, Direction side) {
        if (level == null || !level.isLoaded(neighborPos)) {
            return;
        }
        MoltaFluidStack available = fluidBuffer.getFluid();
        if (available.isEmpty()) {
            return;
        }
        MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, neighborPos, side);
        if (handler == null) {
            return;
        }
        int accepted = handler.fill(available, MoltaFluidHandler.FluidAction.SIMULATE);
        if (accepted > 0) {
            MoltaFluidStack moved = fluidBuffer.drain(accepted, MoltaFluidHandler.FluidAction.EXECUTE);
            handler.fill(moved, MoltaFluidHandler.FluidAction.EXECUTE);
        }
    }

    private void ejectItemsTo(BlockPos neighborPos, Direction side) {
        if (level == null || !level.isLoaded(neighborPos)) {
            return;
        }
        MoltaItemHandler handler = MoltaTransfer.get().findBlockItem(level, neighborPos, side);
        if (handler == null) {
            return;
        }
        for (int slot = 0; slot < itemBuffer.getSlots(); slot++) {
            ItemStack stack = itemBuffer.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (int target = 0; target < handler.getSlots() && !remaining.isEmpty(); target++) {
                remaining = handler.insertItem(target, remaining, false);
            }
            itemBuffer.setStackInSlot(slot, remaining);
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        steamTank.save(tag.child("SteamTank"));
        fluidBuffer.save(tag.child("FluidBuffer"));
        itemBuffer.save(tag.child("ItemBuffer"));
        if (linkedPos != null) {
            tag.putInt("LinkedX", linkedPos.getX());
            tag.putInt("LinkedY", linkedPos.getY());
            tag.putInt("LinkedZ", linkedPos.getZ());
        }
        tag.putString("RelayMode", mode.name());
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("SteamTank").ifPresent(steamTank::load);
        tag.child("FluidBuffer").ifPresent(fluidBuffer::load);
        tag.child("ItemBuffer").ifPresent(itemBuffer::load);
        if (tag.child("LinkedX").isPresent()) {
            linkedPos = new BlockPos(tag.getIntOr("LinkedX", 0),
                    tag.getIntOr("LinkedY", 0), tag.getIntOr("LinkedZ", 0));
        }
        mode = RelayMode.valueOf(tag.getStringOr("RelayMode", mode.name()));
        active = tag.getBooleanOr("Active", false);
        if (tag.getBooleanOr("Deployed", false)) {
            CompoundTag deployedTag = new CompoundTag();
            deployedTag.putBoolean("Deployed", true);
            animation.loadDeployTag(deployedTag);
        }
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SubterraneanRelayBlockEntity> animation() {
        return animation;
    }

    /** Fill-only view of the transfer fluid buffer for pipes. */
    private class FillOnlyBufferHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return fluidBuffer.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return fluidBuffer.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return fluidBuffer.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            return fluidBuffer.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return fluidBuffer.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            fluidBuffer.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            fluidBuffer.onFinalCommit();
        }
    }
}
