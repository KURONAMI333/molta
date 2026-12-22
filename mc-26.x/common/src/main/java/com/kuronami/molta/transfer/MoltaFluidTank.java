package com.kuronami.molta.transfer;

import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Single-tank fluid handler. API and NBT format match the 1.21.1 baseline.
 * Change notifications are deferred while a snapshot transaction is open and
 * are flushed once by {@link #onFinalCommit()}. Restoring a snapshot never
 * fires {@link #onContentsChanged()}.
 */
public class MoltaFluidTank implements MoltaFluidHandler {
    protected Predicate<MoltaFluidStack> validator;
    protected MoltaFluidStack fluid = MoltaFluidStack.EMPTY;
    protected int capacity;

    private int transactionDepth = 0;
    private boolean pendingChange = false;

    private record TankSnapshot(MoltaFluidStack fluid, int previousDepth, boolean previousPending) {
    }

    public MoltaFluidTank(int capacity) {
        this(capacity, stack -> true);
    }

    public MoltaFluidTank(int capacity, Predicate<MoltaFluidStack> validator) {
        this.capacity = capacity;
        this.validator = validator;
    }

    public MoltaFluidTank setCapacity(int capacity) {
        this.capacity = capacity;
        return this;
    }

    public MoltaFluidTank setValidator(Predicate<MoltaFluidStack> validator) {
        if (validator != null) {
            this.validator = validator;
        }
        return this;
    }

    public boolean isFluidValid(MoltaFluidStack stack) {
        return this.validator.test(stack);
    }

    public int getCapacity() {
        return this.capacity;
    }

    public MoltaFluidStack getFluid() {
        return this.fluid;
    }

    public int getFluidAmount() {
        return this.fluid.getAmount();
    }

    public MoltaFluidTank readFromNBT(HolderLookup.Provider lookup, CompoundTag nbt) {
        this.fluid = MoltaFluidStack.parseOptional(lookup, nbt.getCompoundOrEmpty("Fluid"));
        return this;
    }

    public CompoundTag writeToNBT(HolderLookup.Provider lookup, CompoundTag nbt) {
        if (!this.fluid.isEmpty()) {
            nbt.put("Fluid", this.fluid.save(lookup));
        }
        return nbt;
    }

    public void save(ValueOutput output) {
        if (!this.fluid.isEmpty()) {
            output.store("Fluid", MoltaFluidStack.OPTIONAL_CODEC, this.fluid);
        }
    }

    public void load(ValueInput input) {
        this.fluid = input.read("Fluid", MoltaFluidStack.OPTIONAL_CODEC).orElse(MoltaFluidStack.EMPTY);
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public MoltaFluidStack getFluidInTank(int tank) {
        return this.getFluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, MoltaFluidStack stack) {
        return this.isFluidValid(stack);
    }

    @Override
    public int fill(MoltaFluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !this.isFluidValid(resource)) {
            return 0;
        }
        if (action.simulate()) {
            if (this.fluid.isEmpty()) {
                return Math.min(this.capacity, resource.getAmount());
            }
            if (!MoltaFluidStack.isSameFluidSameComponents(this.fluid, resource)) {
                return 0;
            }
            return Math.min(this.capacity - this.fluid.getAmount(), resource.getAmount());
        }
        if (this.fluid.isEmpty()) {
            this.fluid = resource.copyWithAmount(Math.min(this.capacity, resource.getAmount()));
            this.markContentsChanged();
            return this.fluid.getAmount();
        }
        if (!MoltaFluidStack.isSameFluidSameComponents(this.fluid, resource)) {
            return 0;
        }
        int filled = this.capacity - this.fluid.getAmount();
        if (resource.getAmount() < filled) {
            this.fluid.grow(resource.getAmount());
            filled = resource.getAmount();
        } else {
            this.fluid.setAmount(this.capacity);
        }
        if (filled > 0) {
            this.markContentsChanged();
        }
        return filled;
    }

    @Override
    public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !MoltaFluidStack.isSameFluidSameComponents(resource, this.fluid)) {
            return MoltaFluidStack.EMPTY;
        }
        return this.drain(resource.getAmount(), action);
    }

    @Override
    public MoltaFluidStack drain(int maxDrain, FluidAction action) {
        int drained = Math.min(maxDrain, this.fluid.getAmount());
        MoltaFluidStack stack = this.fluid.copyWithAmount(drained);
        if (action.execute() && drained > 0) {
            this.fluid.shrink(drained);
            this.markContentsChanged();
        }
        return stack;
    }

    public void setFluid(MoltaFluidStack stack) {
        this.fluid = stack;
    }

    void setFluidWithoutNotification(MoltaFluidStack stack) {
        this.fluid = stack == null ? MoltaFluidStack.EMPTY : stack.copy();
    }

    public boolean isEmpty() {
        return this.fluid.isEmpty();
    }

    public int getSpace() {
        return Math.max(0, this.capacity - this.fluid.getAmount());
    }

    protected void onContentsChanged() {
    }

    private void markContentsChanged() {
        if (this.transactionDepth > 0) {
            this.pendingChange = true;
        } else {
            this.onContentsChanged();
        }
    }

    @Override
    public Object captureSnapshot() {
        TankSnapshot snap = new TankSnapshot(this.fluid.copy(), this.transactionDepth, this.pendingChange);
        this.transactionDepth++;
        return snap;
    }

    @Override
    public void restoreSnapshot(Object snapshot) {
        if (snapshot instanceof TankSnapshot snap) {
            this.fluid = snap.fluid() == null ? MoltaFluidStack.EMPTY : snap.fluid().copy();
            this.transactionDepth = Math.max(0, snap.previousDepth());
            this.pendingChange = snap.previousPending();
        } else if (snapshot instanceof MoltaFluidStack[] tanks && tanks.length > 0) {
            this.fluid = tanks[0] == null ? MoltaFluidStack.EMPTY : tanks[0].copy();
            this.transactionDepth = Math.max(0, this.transactionDepth - 1);
            this.pendingChange = false;
        }
    }

    @Override
    public void onFinalCommit() {
        boolean notify = this.transactionDepth > 0 && this.pendingChange;
        this.pendingChange = false;
        this.transactionDepth = 0;
        if (notify) {
            this.onContentsChanged();
        }
    }
}
