package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.menu.FluidFilterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
public class FluidFilterBlockEntity extends BlockEntity {
    public static final int MAX_FLOW_MB_PER_TICK = 200;

    private final MoltaItemInventory inventory = new MoltaItemInventory(FluidFilterBlock.TEMPLATE_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !MoltaTransfer.get().getFluidContained(stack).isEmpty();
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);
    private boolean whitelist = true;

    public FluidFilterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_FILTER.get(), pos, state);
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public boolean isWhitelist() {
        return whitelist;
    }

    public void toggleMode() {
        whitelist = !whitelist;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean passes(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        boolean hasTemplate = false;
        boolean matches = false;
        for (int i = 0; i < FluidFilterBlock.TEMPLATE_SLOTS; i++) {
            ItemStack t = inventory.getStackInSlot(i);
            if (!t.isEmpty()) {
                MoltaFluidStack contained = MoltaTransfer.get().getFluidContained(t);
                if (!contained.isEmpty()) {
                    hasTemplate = true;
                    if (contained.isFluidEqual(stack)) {
                        matches = true;
                    }
                }
            }
        }
        if (!hasTemplate) {
            return true;
        }
        return whitelist ? matches : !matches;
    }

    public MoltaFluidHandler handler(@Nullable Direction side) {
        return new FilterHandler(side);
    }

    public void openMenu(Player player) {
        if (level == null || level.isClientSide()) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new FluidFilterMenu(windowId, playerInventory, FluidFilterBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!HammerPickupHelper.isSuppressingDrop(pos)) {
            dropContents(level, pos);
        }
    }

    private boolean onAxis(@Nullable Direction side) {
        if (side == null) {
            return true;
        }
        Direction facing = getBlockState().getValue(FluidFilterBlock.FACING);
        return side == facing || side == facing.getOpposite();
    }

    private MoltaFluidHandler exitHandler(Direction entrySide) {
        if (level == null || !(level instanceof ServerLevel serverLevel) || !onAxis(entrySide)) {
            return null;
        }
        Direction facing = getBlockState().getValue(FluidFilterBlock.FACING);
        BlockFluidCache cache = caches.computeIfAbsent(entrySide,
                side -> MoltaTransfer.get().createFluidCache( serverLevel,
                        worldPosition.relative(facing), facing.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.save(output.child("Inventory"));
        output.putBoolean("Whitelist", whitelist);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::load);
        whitelist = input.getBooleanOr("Whitelist", true);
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

    private final class FilterHandler implements MoltaFluidHandler {
        private final Direction side;
        @Nullable
        private MoltaFluidHandler txExit;
        private int txDepth;

        private record FilterSnapshot(@Nullable MoltaFluidHandler exit, @Nullable Object exitSnap,
                @Nullable MoltaFluidHandler previousExit, int previousDepth) {
        }

        private FilterHandler(@Nullable Direction side) {
            this.side = side;
        }

        private MoltaFluidHandler through() {
            if (!onAxis(side)) {
                return null;
            }
            Direction facing = getBlockState().getValue(FluidFilterBlock.FACING);
            Direction entry = side != null ? side : facing.getOpposite();
            return exitHandler(entry);
        }

        @Override
        public int getTanks() {
            MoltaFluidHandler exit = through();
            return exit != null ? exit.getTanks() : 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack fluid = exit.getFluidInTank(tank);
            return passes(fluid) ? fluid : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            MoltaFluidHandler exit = through();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            MoltaFluidHandler exit = through();
            return exit != null && passes(stack) && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            MoltaFluidHandler exit = through();
            if (exit == null || !passes(resource)) {
                return 0;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.fill(capped, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            MoltaFluidHandler exit = through();
            if (exit == null || !passes(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.drain(capped, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack drained = exit.drain(maxDrain, FluidAction.SIMULATE);
            if (!passes(drained)) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack capped = drained.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.drain(capped, action);
        }

        @Override
        public Object captureSnapshot() {
            MoltaFluidHandler previous = txExit;
            MoltaFluidHandler exit = through();
            txExit = exit;
            Object exitSnap = exit != null ? exit.captureSnapshot() : null;
            FilterSnapshot snap = new FilterSnapshot(exit, exitSnap, previous, txDepth);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof FilterSnapshot snap) {
                if (snap.exit() != null && snap.exitSnap() != null) {
                    snap.exit().restoreSnapshot(snap.exitSnap());
                }
                txDepth = Math.max(0, snap.previousDepth());
                txExit = txDepth == 0 ? null : snap.previousExit();
            }
        }

        @Override
        public void onFinalCommit() {
            MoltaFluidHandler exit = txExit;
            txDepth = 0;
            txExit = null;
            if (exit != null) {
                exit.onFinalCommit();
            }
        }
    }
}
