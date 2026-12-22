package com.kuronami.molta.transfer;

import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Clean-room mutable fluid stack for 1.20.1. Fluid metadata is carried in a
 * plain NBT tag ({@code tag}) alongside the fluid id and amount.
 */
public final class MoltaFluidStack {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final MoltaFluidStack EMPTY = new MoltaFluidStack((Void) null);

    public static final Codec<Holder<Fluid>> FLUID_NON_EMPTY_CODEC = BuiltInRegistries.FLUID.holderByNameCodec()
            .flatXmap(holder -> holder.value() == Fluids.EMPTY
                    ? DataResult.error(() -> "Fluid must not be minecraft:empty")
                    : DataResult.success(holder), DataResult::success);

    public static final Codec<MoltaFluidStack> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FLUID_NON_EMPTY_CODEC.fieldOf("id").forGetter(MoltaFluidStack::getFluidHolder),
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(MoltaFluidStack::getAmount),
            CompoundTag.CODEC.optionalFieldOf("tag").forGetter(stack -> Optional.ofNullable(stack.tag)))
            .apply(instance, (holder, amount, tag) -> new MoltaFluidStack(holder, amount, tag.orElse(null))));

    public static final Codec<MoltaFluidStack> OPTIONAL_CODEC = Codec.either(CODEC, Codec.unit(() -> EMPTY))
            .xmap(either -> either.map(stack -> stack, stack -> EMPTY),
                    stack -> stack.isEmpty() ? Either.right(EMPTY) : Either.left(stack));

    private int amount;
    private final Fluid fluid;
    @Nullable
    private CompoundTag tag;

    public MoltaFluidStack(Holder<Fluid> fluid, int amount, @Nullable CompoundTag tag) {
        this(fluid.value(), amount, tag);
    }

    public MoltaFluidStack(Holder<Fluid> fluid, int amount) {
        this(fluid.value(), amount, null);
    }

    public MoltaFluidStack(Fluid fluid, int amount) {
        this(fluid, amount, null);
    }

    public MoltaFluidStack(Fluid fluid, int amount, @Nullable CompoundTag tag) {
        this.fluid = fluid;
        this.amount = amount;
        this.tag = normalizeTag(tag);
    }

    private MoltaFluidStack(@Nullable Void unused) {
        this.fluid = null;
        this.amount = 0;
        this.tag = null;
    }

    @Nullable
    private static CompoundTag normalizeTag(@Nullable CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return null;
        }
        return tag.copy();
    }

    /** Codec that always decodes with a fixed amount and rejects empty stacks. */
    public static Codec<MoltaFluidStack> fixedAmountCodec(int amount) {
        return RecordCodecBuilder.create(instance -> instance.group(
                FLUID_NON_EMPTY_CODEC.fieldOf("id").forGetter(MoltaFluidStack::getFluidHolder),
                CompoundTag.CODEC.optionalFieldOf("tag").forGetter(stack -> Optional.ofNullable(stack.tag)))
                .apply(instance, (holder, tag) -> new MoltaFluidStack(holder, amount, tag.orElse(null))));
    }

    public static MoltaFluidStack loadFluidStackFromNBT(@Nullable CompoundTag nbt) {
        if (nbt == null || nbt.isEmpty() || !nbt.contains("id", Tag.TAG_STRING)) {
            return EMPTY;
        }
        ResourceLocation id = ResourceLocation.tryParse(nbt.getString("id"));
        if (id == null) {
            LOGGER.warn("Tried to load fluid stack with invalid id '{}'", nbt.getString("id"));
            return EMPTY;
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(id);
        int amount = nbt.getInt("amount");
        if (fluid == Fluids.EMPTY || amount <= 0) {
            return EMPTY;
        }
        CompoundTag tag = nbt.contains("tag", Tag.TAG_COMPOUND) ? nbt.getCompound("tag") : null;
        return new MoltaFluidStack(fluid, amount, tag);
    }

    public static MoltaFluidStack parseOptional(@Nullable CompoundTag nbt) {
        return nbt == null || nbt.isEmpty() ? EMPTY : loadFluidStackFromNBT(nbt);
    }

    public CompoundTag writeToNBT(CompoundTag nbt) {
        if (this.isEmpty()) {
            return nbt;
        }
        nbt.putString("id", BuiltInRegistries.FLUID.getKey(this.fluid).toString());
        nbt.putInt("amount", this.amount);
        if (this.tag != null) {
            nbt.put("tag", this.tag.copy());
        }
        return nbt;
    }

    public CompoundTag save() {
        return this.writeToNBT(new CompoundTag());
    }

    public CompoundTag saveOptional() {
        return this.isEmpty() ? new CompoundTag() : this.save();
    }

    public void writeToPacket(FriendlyByteBuf buf) {
        if (this.isEmpty()) {
            buf.writeVarInt(0);
            return;
        }
        buf.writeVarInt(this.amount);
        buf.writeVarInt(BuiltInRegistries.FLUID.getId(this.fluid));
        buf.writeNbt(this.tag);
    }

    public static MoltaFluidStack readFromPacket(FriendlyByteBuf buf) {
        int amount = buf.readVarInt();
        if (amount <= 0) {
            return EMPTY;
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(buf.readVarInt());
        CompoundTag tag = buf.readNbt();
        return new MoltaFluidStack(fluid, amount, tag);
    }

    public boolean isEmpty() {
        return this == EMPTY || this.fluid == null || this.fluid == Fluids.EMPTY || this.amount <= 0;
    }

    public MoltaFluidStack split(int amount) {
        int taken = Math.min(amount, this.amount);
        MoltaFluidStack stack = this.copyWithAmount(taken);
        this.shrink(taken);
        return stack;
    }

    public MoltaFluidStack copyAndClear() {
        if (this.isEmpty()) {
            return EMPTY;
        }
        MoltaFluidStack stack = this.copy();
        this.setAmount(0);
        return stack;
    }

    public Fluid getFluid() {
        return this.isEmpty() ? Fluids.EMPTY : this.fluid;
    }

    public Holder<Fluid> getFluidHolder() {
        return this.getFluid().builtInRegistryHolder();
    }

    @Nullable
    public CompoundTag getTag() {
        return this.tag;
    }

    public CompoundTag getOrCreateTag() {
        if (this.tag == null) {
            this.tag = new CompoundTag();
        }
        return this.tag;
    }

    public boolean hasTag() {
        return this.tag != null && !this.tag.isEmpty();
    }

    public void setTag(@Nullable CompoundTag tag) {
        this.tag = normalizeTag(tag);
    }

    public boolean is(TagKey<Fluid> tag) {
        return this.getFluid().builtInRegistryHolder().is(tag);
    }

    public boolean is(Fluid fluid) {
        return this.getFluid() == fluid;
    }

    public boolean is(Predicate<Holder<Fluid>> holderPredicate) {
        return holderPredicate.test(this.getFluidHolder());
    }

    public boolean is(Holder<Fluid> holder) {
        return this.is(holder.value());
    }

    public boolean is(HolderSet<Fluid> holderSet) {
        return holderSet.contains(this.getFluidHolder());
    }

    public Stream<TagKey<Fluid>> getTags() {
        return this.getFluid().builtInRegistryHolder().tags();
    }

    public MoltaFluidStack copy() {
        if (this.isEmpty()) {
            return EMPTY;
        }
        return new MoltaFluidStack(this.fluid, this.amount, this.tag);
    }

    public MoltaFluidStack copyWithAmount(int amount) {
        if (this.isEmpty()) {
            return EMPTY;
        }
        MoltaFluidStack stack = this.copy();
        stack.setAmount(amount);
        return stack;
    }

    public static boolean matches(MoltaFluidStack first, MoltaFluidStack second) {
        if (first == second) {
            return true;
        }
        if (first.getAmount() != second.getAmount()) {
            return false;
        }
        return isSameFluidSameTags(first, second);
    }

    public static boolean isSameFluid(MoltaFluidStack first, MoltaFluidStack second) {
        return first.is(second.getFluid());
    }

    public static boolean isSameFluidSameComponents(MoltaFluidStack first, MoltaFluidStack second) {
        return isSameFluidSameTags(first, second);
    }

    public static boolean isSameFluidSameTags(MoltaFluidStack first, MoltaFluidStack second) {
        if (!first.is(second.getFluid())) {
            return false;
        }
        if (first.isEmpty() && second.isEmpty()) {
            return true;
        }
        return Objects.equals(first.tag, second.tag);
    }

    public static int hashFluidAndComponents(@Nullable MoltaFluidStack stack) {
        if (stack == null) {
            return 0;
        }
        int hash = 31 + stack.getFluid().hashCode();
        hash = 31 * hash + Objects.hashCode(stack.tag);
        return 31 * hash + stack.getAmount();
    }

    public MapCodec<MoltaFluidStack> lenientOptionalFieldOf(String fieldName) {
        return CODEC.optionalFieldOf(fieldName, EMPTY);
    }

    public int getAmount() {
        return this.isEmpty() ? 0 : this.amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }

    public void limitSize(int amount) {
        if (!this.isEmpty() && this.getAmount() > amount) {
            this.setAmount(amount);
        }
    }

    public void grow(int addedAmount) {
        this.setAmount(this.getAmount() + addedAmount);
    }

    public void shrink(int removedAmount) {
        this.grow(-removedAmount);
    }

    public boolean isFluidEqual(MoltaFluidStack other) {
        return isSameFluidSameTags(this, other);
    }

    public boolean isFluidStackIdentical(MoltaFluidStack other) {
        return matches(this, other);
    }

    public Component getHoverName() {
        if (this.isEmpty()) {
            return Component.empty();
        }
        MoltaTransfer transfer = MoltaTransfer.get();
        if (transfer != null) {
            return transfer.getFluidDisplayName(this);
        }
        ResourceLocation key = BuiltInRegistries.FLUID.getKey(this.getFluid());
        return Component.translatable("fluid_type." + key.getNamespace() + "." + key.getPath());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MoltaFluidStack other)) {
            return false;
        }
        if (this.isEmpty() && other.isEmpty()) {
            return true;
        }
        return this.getFluid() == other.getFluid()
                && this.getAmount() == other.getAmount()
                && Objects.equals(this.tag, other.tag);
    }

    @Override
    public int hashCode() {
        if (this.isEmpty()) {
            return 0;
        }
        int result = this.getFluid().hashCode();
        result = 31 * result + this.amount;
        result = 31 * result + Objects.hashCode(this.tag);
        return result;
    }

    @Override
    public String toString() {
        return this.getAmount() + " " + this.getFluid();
    }
}
