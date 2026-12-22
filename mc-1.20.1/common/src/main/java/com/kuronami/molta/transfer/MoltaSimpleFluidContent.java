package com.kuronami.molta.transfer;

import com.mojang.serialization.Codec;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

/**
 * 1.20.1 NBT-friendly wrapper holding a single fluid stack. Codecs and NBT
 * helpers delegate to the optional fluid stack codecs so stack metadata
 * persists with the item or block entity.
 */
public class MoltaSimpleFluidContent {
    public static final MoltaSimpleFluidContent EMPTY = new MoltaSimpleFluidContent(MoltaFluidStack.EMPTY);
    public static final Codec<MoltaSimpleFluidContent> CODEC = MoltaFluidStack.OPTIONAL_CODEC
            .xmap(MoltaSimpleFluidContent::new, content -> content.fluidStack);

    private final MoltaFluidStack fluidStack;

    private MoltaSimpleFluidContent(MoltaFluidStack fluidStack) {
        this.fluidStack = fluidStack;
    }

    public static MoltaSimpleFluidContent copyOf(MoltaFluidStack fluidStack) {
        return fluidStack.isEmpty() ? EMPTY : new MoltaSimpleFluidContent(fluidStack.copy());
    }

    public static MoltaSimpleFluidContent load(CompoundTag nbt) {
        MoltaFluidStack stack = MoltaFluidStack.loadFluidStackFromNBT(nbt);
        return stack.isEmpty() ? EMPTY : new MoltaSimpleFluidContent(stack);
    }

    public static MoltaSimpleFluidContent parseOptional(CompoundTag nbt) {
        MoltaFluidStack stack = MoltaFluidStack.parseOptional(nbt);
        return stack.isEmpty() ? EMPTY : new MoltaSimpleFluidContent(stack);
    }

    public CompoundTag writeToNBT(CompoundTag nbt) {
        return this.fluidStack.writeToNBT(nbt);
    }

    public CompoundTag save() {
        return this.fluidStack.save();
    }

    public MoltaFluidStack copy() {
        return this.fluidStack.copy();
    }

    public boolean isEmpty() {
        return this.fluidStack.isEmpty();
    }

    public Fluid getFluid() {
        return this.fluidStack.getFluid();
    }

    public Holder<Fluid> getFluidHolder() {
        return this.fluidStack.getFluidHolder();
    }

    public boolean is(TagKey<Fluid> tag) {
        return this.fluidStack.is(tag);
    }

    public boolean is(Fluid fluid) {
        return this.fluidStack.is(fluid);
    }

    public boolean is(Predicate<Holder<Fluid>> predicate) {
        return this.fluidStack.is(predicate);
    }

    public boolean is(Holder<Fluid> holder) {
        return this.fluidStack.is(holder);
    }

    public boolean is(HolderSet<Fluid> holders) {
        return this.fluidStack.is(holders);
    }

    public int getAmount() {
        return this.fluidStack.getAmount();
    }

    public boolean matches(MoltaFluidStack other) {
        return MoltaFluidStack.matches(this.fluidStack, other);
    }

    public boolean isSameFluid(MoltaFluidStack other) {
        return MoltaFluidStack.isSameFluid(this.fluidStack, other);
    }

    public boolean isSameFluidSameComponents(MoltaFluidStack other) {
        return MoltaFluidStack.isSameFluidSameComponents(this.fluidStack, other);
    }

    public boolean isSameFluidSameComponents(MoltaSimpleFluidContent content) {
        return isSameFluidSameComponents(content.fluidStack);
    }

    public boolean isSameFluidSameTags(MoltaFluidStack other) {
        return MoltaFluidStack.isSameFluidSameTags(this.fluidStack, other);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MoltaSimpleFluidContent other)) {
            return false;
        }
        return MoltaFluidStack.matches(this.fluidStack, other.fluidStack);
    }

    @Override
    public int hashCode() {
        return this.fluidStack.getAmount() * 31 + MoltaFluidStack.hashFluidAndComponents(this.fluidStack);
    }
}
