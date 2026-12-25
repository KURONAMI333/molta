package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.phys.AABB;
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
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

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
    private MoltaFluidHandler resolveFluid(Set<BlockPos> visited) {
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
    private MoltaItemHandler resolveItem(Set<BlockPos> visited) {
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

    public MoltaFluidHandler fluidHandler(@Nullable Direction side) {
        return new ProxyFluidHandler();
    }

    public MoltaItemHandler itemHandler(@Nullable Direction side) {
        return new ProxyItemHandler();
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return fluidHandler(null);
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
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
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Deployed", true);
    }

    @Override
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    private static final class EmptyFluid implements MoltaFluidHandler {
        static final EmptyFluid INSTANCE = new EmptyFluid();

        @Override public int getTanks() { return 0; }
        @Override public MoltaFluidStack getFluidInTank(int tank) { return MoltaFluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 0; }
        @Override public boolean isFluidValid(int tank, MoltaFluidStack stack) { return false; }
        @Override public int fill(MoltaFluidStack resource, FluidAction action) { return 0; }
        @Override public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) { return MoltaFluidStack.EMPTY; }
        @Override public MoltaFluidStack drain(int maxDrain, FluidAction action) { return MoltaFluidStack.EMPTY; }
    }

    private final class ProxyFluidHandler implements MoltaFluidHandler {
        @Nullable
        private MoltaFluidHandler txTarget;
        private int txDepth;

        private record ProxySnapshot(@Nullable MoltaFluidHandler target, @Nullable Object targetSnap,
                @Nullable MoltaFluidHandler previousTarget, int previousDepth) {
        }

        private MoltaFluidHandler target() {
            MoltaFluidHandler h = resolveFluid(new HashSet<>());
            return h != null ? h : EmptyFluid.INSTANCE;
        }

        @Override public int getTanks() { return target().getTanks(); }
        @Override public MoltaFluidStack getFluidInTank(int tank) { return target().getFluidInTank(tank); }
        @Override public int getTankCapacity(int tank) { return target().getTankCapacity(tank); }
        @Override public boolean isFluidValid(int tank, MoltaFluidStack stack) { return target().isFluidValid(tank, stack); }
        @Override public int fill(MoltaFluidStack resource, FluidAction action) { return target().fill(resource, action); }
        @Override public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) { return target().drain(resource, action); }
        @Override public MoltaFluidStack drain(int maxDrain, FluidAction action) { return target().drain(maxDrain, action); }

        @Override
        public Object captureSnapshot() {
            MoltaFluidHandler previous = txTarget;
            MoltaFluidHandler t = target();
            txTarget = t;
            Object targetSnap = t != null ? t.captureSnapshot() : null;
            ProxySnapshot snap = new ProxySnapshot(t, targetSnap, previous, txDepth);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof ProxySnapshot snap) {
                if (snap.target() != null && snap.targetSnap() != null) {
                    snap.target().restoreSnapshot(snap.targetSnap());
                }
                txDepth = Math.max(0, snap.previousDepth());
                txTarget = txDepth == 0 ? null : snap.previousTarget();
            }
        }

        @Override
        public void onFinalCommit() {
            MoltaFluidHandler t = txTarget;
            txDepth = 0;
            txTarget = null;
            if (t != null) {
                t.onFinalCommit();
            }
        }
    }

    private final class ProxyItemHandler implements MoltaItemHandler {
        @Nullable
        private MoltaItemHandler txTarget;
        private int txDepth;

        private record ProxyItemSnapshot(@Nullable MoltaItemHandler target, @Nullable Object targetSnap,
                @Nullable MoltaItemHandler previousTarget, int previousDepth) {
        }

        private MoltaItemHandler target() {
            MoltaItemHandler h = resolveItem(new HashSet<>());
            return h;
        }

        @Override public int getSlots() { MoltaItemHandler t = target(); return t != null ? t.getSlots() : 0; }
        @Override public ItemStack getStackInSlot(int slot) { MoltaItemHandler t = target(); return t != null ? t.getStackInSlot(slot) : ItemStack.EMPTY; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { MoltaItemHandler t = target(); return t != null ? t.insertItem(slot, stack, simulate) : stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { MoltaItemHandler t = target(); return t != null ? t.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { MoltaItemHandler t = target(); return t != null ? t.getSlotLimit(slot) : 0; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { MoltaItemHandler t = target(); return t != null && t.isItemValid(slot, stack); }

        @Override
        public Object captureSnapshot() {
            MoltaItemHandler previous = txTarget;
            MoltaItemHandler t = target();
            txTarget = t;
            Object targetSnap = t != null ? t.captureSnapshot() : null;
            ProxyItemSnapshot snap = new ProxyItemSnapshot(t, targetSnap, previous, txDepth);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof ProxyItemSnapshot snap) {
                if (snap.target() != null && snap.targetSnap() != null) {
                    snap.target().restoreSnapshot(snap.targetSnap());
                }
                txDepth = Math.max(0, snap.previousDepth());
                txTarget = txDepth == 0 ? null : snap.previousTarget();
            }
        }

        @Override
        public void onFinalCommit() {
            MoltaItemHandler t = txTarget;
            txDepth = 0;
            txTarget = null;
            if (t != null) {
                t.onFinalCommit();
            }
        }
    }

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1).inflate(1.0);
    }
}
