package com.kuronami.molta.registry.blockentity;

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
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public class FluidFilterBlockEntity extends BlockEntity {
    public static final int MAX_FLOW_MB_PER_TICK = 200;

    private final ItemStackHandler inventory = new ItemStackHandler(FluidFilterBlock.TEMPLATE_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return FluidUtil.getFluidContained(stack).isPresent();
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);
    private boolean whitelist = true;

    public FluidFilterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_FILTER.get(), pos, state);
    }

    public ItemStackHandler getInventory() {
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

    public boolean passes(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        boolean hasTemplate = false;
        boolean matches = false;
        for (int i = 0; i < FluidFilterBlock.TEMPLATE_SLOTS; i++) {
            ItemStack t = inventory.getStackInSlot(i);
            if (!t.isEmpty()) {
                Optional<FluidStack> contained = FluidUtil.getFluidContained(t);
                if (contained.isPresent()) {
                    hasTemplate = true;
                    if (contained.get().isFluidEqual(stack)) {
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

    public IFluidHandler handler(@Nullable Direction side) {
        return new FilterHandler(side);
    }

    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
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
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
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

    private boolean onAxis(@Nullable Direction side) {
        if (side == null) {
            return true;
        }
        Direction facing = getBlockState().getValue(FluidFilterBlock.FACING);
        return side == facing || side == facing.getOpposite();
    }

    private IFluidHandler exitHandler(Direction entrySide) {
        if (level == null || !(level instanceof ServerLevel serverLevel) || !onAxis(entrySide)) {
            return null;
        }
        Direction facing = getBlockState().getValue(FluidFilterBlock.FACING);
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(entrySide,
                side -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(facing), facing.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.putBoolean("Whitelist", whitelist);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        whitelist = tag.contains("Whitelist") ? tag.getBoolean("Whitelist") : true;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class FilterHandler implements IFluidHandler {
        private final Direction side;

        private FilterHandler(@Nullable Direction side) {
            this.side = side;
        }

        private IFluidHandler through() {
            if (!onAxis(side)) {
                return null;
            }
            Direction facing = getBlockState().getValue(FluidFilterBlock.FACING);
            Direction entry = side != null ? side : facing.getOpposite();
            return exitHandler(entry);
        }

        @Override
        public int getTanks() {
            IFluidHandler exit = through();
            return exit != null ? exit.getTanks() : 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler exit = through();
            if (exit == null) {
                return FluidStack.EMPTY;
            }
            FluidStack fluid = exit.getFluidInTank(tank);
            return passes(fluid) ? fluid : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler exit = through();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler exit = through();
            return exit != null && passes(stack) && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler exit = through();
            if (exit == null || !passes(resource)) {
                return 0;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.fill(capped, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler exit = through();
            if (exit == null || !passes(resource)) {
                return FluidStack.EMPTY;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.drain(capped, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler exit = through();
            if (exit == null) {
                return FluidStack.EMPTY;
            }
            FluidStack drained = exit.drain(maxDrain, FluidAction.SIMULATE);
            if (!passes(drained)) {
                return FluidStack.EMPTY;
            }
            FluidStack capped = drained.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.drain(capped, action);
        }
    }
}
