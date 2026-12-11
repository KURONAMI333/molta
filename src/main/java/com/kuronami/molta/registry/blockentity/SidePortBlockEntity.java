package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.SidePortBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

public class SidePortBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    private final MachineAnimation<SidePortBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);
    private boolean active;

    public SidePortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIDE_PORT.get(), pos, state);
    }

    @Override
    public boolean isActive() {
        return resolveController() != null;
    }

    @Override
    public float fillRatio() {
        return 0.0F;
    }

    @Nullable
    public BlockPos resolveController() {
        if (level == null) {
            return null;
        }
        Direction facing = getBlockState().getValue(SidePortBlock.FACING);
        BlockPos target = worldPosition.relative(facing);
        return IMoltaMachine.controllerPosOf(level, target);
    }

    public static int countAttachedTo(Level level, BlockPos controllerPos) {
        if (level == null || controllerPos == null) {
            return 0;
        }
        int count = 0;
        for (BlockPos p : BlockPos.betweenClosed(
                controllerPos.offset(-2, -2, -2), controllerPos.offset(2, 2, 2))) {
            BlockState st = level.getBlockState(p);
            if (st.is(ModBlocks.SIDE_PORT.get())) {
                BlockPos target = p.relative(st.getValue(SidePortBlock.FACING));
                BlockPos c = IMoltaMachine.controllerPosOf(level, target);
                if (controllerPos.equals(c)) {
                    count++;
                }
            }
        }
        return count;
    }

    @Nullable
    private IFluidHandler resolveFluid(Set<BlockPos> visited) {
        if (level == null || visited.contains(worldPosition.immutable())) {
            return null;
        }
        BlockPos controller = resolveController();
        if (controller == null || !level.isLoaded(controller) || visited.contains(controller)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(controller);
        if (be == this) {
            return null;
        }
        if (be instanceof SidePortBlockEntity other) {
            Set<BlockPos> next = new HashSet<>(visited);
            next.add(worldPosition.immutable());
            return other.resolveFluid(next);
        }
        if (be instanceof IMoltaMachine machine) {
            return machine.externalFluidHandler();
        }
        return null;
    }

    @Nullable
    private IItemHandler resolveItem(Set<BlockPos> visited) {
        if (level == null || visited.contains(worldPosition.immutable())) {
            return null;
        }
        BlockPos controller = resolveController();
        if (controller == null || !level.isLoaded(controller) || visited.contains(controller)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(controller);
        if (be == this) {
            return null;
        }
        if (be instanceof SidePortBlockEntity other) {
            Set<BlockPos> next = new HashSet<>(visited);
            next.add(worldPosition.immutable());
            return other.resolveItem(next);
        }
        if (be instanceof IMoltaMachine machine) {
            return machine.externalItemHandler();
        }
        return null;
    }

    public IFluidHandler fluidHandler(@Nullable Direction side) {
        return new ProxyFluidHandler();
    }

    public IItemHandler itemHandler(@Nullable Direction side) {
        return new ProxyItemHandler();
    }

    @Override
    public IFluidHandler externalFluidHandler() {
        return fluidHandler(null);
    }

    @Override
    public IItemHandler externalItemHandler() {
        return itemHandler(null);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SidePortBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    private static final class EmptyFluid implements IFluidHandler {
        static final EmptyFluid INSTANCE = new EmptyFluid();

        @Override public int getTanks() { return 0; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    }

    private final class ProxyFluidHandler implements IFluidHandler {
        private IFluidHandler target() {
            IFluidHandler h = resolveFluid(new HashSet<>());
            return h != null ? h : EmptyFluid.INSTANCE;
        }

        @Override public int getTanks() { return target().getTanks(); }
        @Override public FluidStack getFluidInTank(int tank) { return target().getFluidInTank(tank); }
        @Override public int getTankCapacity(int tank) { return target().getTankCapacity(tank); }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return target().isFluidValid(tank, stack); }
        @Override public int fill(FluidStack resource, FluidAction action) { return target().fill(resource, action); }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return target().drain(resource, action); }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return target().drain(maxDrain, action); }
    }

    private final class ProxyItemHandler implements IItemHandler {
        private IItemHandler target() {
            IItemHandler h = resolveItem(new HashSet<>());
            return h;
        }

        @Override public int getSlots() { IItemHandler t = target(); return t != null ? t.getSlots() : 0; }
        @Override public ItemStack getStackInSlot(int slot) { IItemHandler t = target(); return t != null ? t.getStackInSlot(slot) : ItemStack.EMPTY; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { IItemHandler t = target(); return t != null ? t.insertItem(slot, stack, simulate) : stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { IItemHandler t = target(); return t != null ? t.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { IItemHandler t = target(); return t != null ? t.getSlotLimit(slot) : 0; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { IItemHandler t = target(); return t != null && t.isItemValid(slot, stack); }
    }
}
