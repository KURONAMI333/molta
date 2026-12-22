package com.kuronami.molta.transfer;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Clean-room mutable fluid stack. The serialized shape (id / amount /
 * components), the mutable operation API and the codecs intentionally match
 * the 1.21.1 NeoForge fluid stack contract so existing callers and saved data
 * remain compatible.
 */
public final class MoltaFluidStack implements DataComponentHolder {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final MoltaFluidStack EMPTY = new MoltaFluidStack((Void) null);

    public static final Codec<Holder<Fluid>> FLUID_NON_EMPTY_CODEC = BuiltInRegistries.FLUID.holderByNameCodec()
            .validate(holder -> holder.is(Fluids.EMPTY.builtInRegistryHolder())
                    ? DataResult.error(() -> "Fluid must not be minecraft:empty")
                    : DataResult.success(holder));

    public static final Codec<MoltaFluidStack> CODEC = Codec.lazyInitialized(
            () -> RecordCodecBuilder.create(instance -> instance.group(
                    FLUID_NON_EMPTY_CODEC.fieldOf("id").forGetter(MoltaFluidStack::getFluidHolder),
                    ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(MoltaFluidStack::getAmount),
                    DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
                            .forGetter(stack -> stack.components.asPatch()))
                    .apply(instance, MoltaFluidStack::new)));

    public static final Codec<MoltaFluidStack> OPTIONAL_CODEC = ExtraCodecs.optionalEmptyMap(CODEC)
            .xmap(optional -> optional.orElse(EMPTY),
                    stack -> stack.isEmpty() ? Optional.empty() : Optional.of(stack));

    private static final StreamCodec<RegistryFriendlyByteBuf, Holder<Fluid>> FLUID_STREAM_CODEC =
            ByteBufCodecs.holderRegistry(Registries.FLUID);

    public static final StreamCodec<RegistryFriendlyByteBuf, MoltaFluidStack> OPTIONAL_STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MoltaFluidStack decode(RegistryFriendlyByteBuf buf) {
            int amount = buf.readVarInt();
            if (amount <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            Holder<Fluid> holder = FLUID_STREAM_CODEC.decode(buf);
            DataComponentPatch patch = DataComponentPatch.STREAM_CODEC.decode(buf);
            return new MoltaFluidStack(holder, amount, patch);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, MoltaFluidStack stack) {
            if (stack.isEmpty()) {
                buf.writeVarInt(0);
                return;
            }
            buf.writeVarInt(stack.getAmount());
            FLUID_STREAM_CODEC.encode(buf, stack.getFluidHolder());
            DataComponentPatch.STREAM_CODEC.encode(buf, stack.components.asPatch());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, MoltaFluidStack> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MoltaFluidStack decode(RegistryFriendlyByteBuf buf) {
            MoltaFluidStack stack = OPTIONAL_STREAM_CODEC.decode(buf);
            if (stack.isEmpty()) {
                throw new DecoderException("Empty MoltaFluidStack not allowed");
            }
            return stack;
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, MoltaFluidStack stack) {
            if (stack.isEmpty()) {
                throw new EncoderException("Empty MoltaFluidStack not allowed");
            }
            OPTIONAL_STREAM_CODEC.encode(buf, stack);
        }
    };

    private int amount;
    private final Fluid fluid;
    private final PatchedDataComponentMap components;

    public MoltaFluidStack(Holder<Fluid> fluid, int amount, DataComponentPatch patch) {
        this(fluid.value(), amount, PatchedDataComponentMap.fromPatch(DataComponentMap.EMPTY, patch));
    }

    public MoltaFluidStack(Holder<Fluid> fluid, int amount) {
        this(fluid.value(), amount, new PatchedDataComponentMap(DataComponentMap.EMPTY));
    }

    public MoltaFluidStack(Fluid fluid, int amount) {
        this(fluid, amount, new PatchedDataComponentMap(DataComponentMap.EMPTY));
    }

    private MoltaFluidStack(Fluid fluid, int amount, PatchedDataComponentMap components) {
        this.fluid = fluid;
        this.amount = amount;
        this.components = components;
    }

    private MoltaFluidStack(@Nullable Void unused) {
        this.fluid = null;
        this.amount = 0;
        this.components = new PatchedDataComponentMap(DataComponentMap.EMPTY);
    }

    /** Codec that always decodes with a fixed amount and rejects empty stacks. */
    public static Codec<MoltaFluidStack> fixedAmountCodec(int amount) {
        return Codec.lazyInitialized(
                () -> RecordCodecBuilder.create(instance -> instance.group(
                        FLUID_NON_EMPTY_CODEC.fieldOf("id").forGetter(MoltaFluidStack::getFluidHolder),
                        DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY)
                                .forGetter(stack -> stack.components.asPatch()))
                        .apply(instance, (holder, patch) -> new MoltaFluidStack(holder, amount, patch))));
    }

    public static Optional<MoltaFluidStack> parse(HolderLookup.Provider lookupProvider, Tag tag) {
        return CODEC.parse(lookupProvider.createSerializationContext(NbtOps.INSTANCE), tag)
                .resultOrPartial(error -> LOGGER.error("Tried to load invalid fluid: '{}'", error));
    }

    public static MoltaFluidStack parseOptional(HolderLookup.Provider lookupProvider, CompoundTag tag) {
        return tag.isEmpty() ? EMPTY : parse(lookupProvider, tag).orElse(EMPTY);
    }

    public boolean isEmpty() {
        return this == EMPTY || this.fluid == Fluids.EMPTY || this.amount <= 0;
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

    public Tag save(HolderLookup.Provider lookupProvider, Tag prefix) {
        if (this.isEmpty()) {
            throw new IllegalStateException("Cannot encode empty MoltaFluidStack");
        }
        Tag encoded = encode(lookupProvider, this);
        if (prefix instanceof CompoundTag dst && encoded instanceof CompoundTag src) {
            for (String key : src.keySet()) {
                Tag value = src.get(key);
                if (value != null) {
                    dst.put(key, value.copy());
                }
            }
            return dst;
        }
        return encoded;
    }

    public Tag save(HolderLookup.Provider lookupProvider) {
        if (this.isEmpty()) {
            throw new IllegalStateException("Cannot encode empty MoltaFluidStack");
        }
        return encode(lookupProvider, this);
    }

    public Tag saveOptional(HolderLookup.Provider lookupProvider) {
        return this.isEmpty() ? new CompoundTag() : this.save(lookupProvider, new CompoundTag());
    }

    private static Tag encode(HolderLookup.Provider lookupProvider, MoltaFluidStack stack) {
        return CODEC.encodeStart(lookupProvider.createSerializationContext(NbtOps.INSTANCE), stack)
                .getOrThrow(message -> new IllegalStateException("Unable to save fluid stack: " + message));
    }

    public MoltaFluidStack copy() {
        if (this.isEmpty()) {
            return EMPTY;
        }
        return new MoltaFluidStack(this.fluid, this.amount, this.components.copy());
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
        return isSameFluidSameComponents(first, second);
    }

    public static boolean isSameFluid(MoltaFluidStack first, MoltaFluidStack second) {
        return first.is(second.getFluid());
    }

    public static boolean isSameFluidSameComponents(MoltaFluidStack first, MoltaFluidStack second) {
        if (!first.is(second.getFluid())) {
            return false;
        }
        if (first.isEmpty() && second.isEmpty()) {
            return true;
        }
        return Objects.equals(first.components, second.components);
    }

    public static int hashFluidAndComponents(@Nullable MoltaFluidStack stack) {
        if (stack == null) {
            return 0;
        }
        int hash = 31 + stack.getFluid().hashCode();
        return 31 * hash + stack.getComponents().hashCode();
    }

    public MapCodec<MoltaFluidStack> lenientOptionalFieldOf(String fieldName) {
        return CODEC.lenientOptionalFieldOf(fieldName)
                .xmap(optional -> optional.orElse(EMPTY),
                        stack -> stack.isEmpty() ? Optional.empty() : Optional.of(stack));
    }

    @Override
    public PatchedDataComponentMap getComponents() {
        return this.components;
    }

    public DataComponentPatch getComponentsPatch() {
        return this.isEmpty() ? DataComponentPatch.EMPTY : this.components.asPatch();
    }

    public boolean isComponentsPatchEmpty() {
        return this.isEmpty() || this.components.asPatch().isEmpty();
    }

    @Nullable
    public <T> T set(DataComponentType<T> type, @Nullable T component) {
        return this.components.set(type, component);
    }

    @Nullable
    public <T> T remove(DataComponentType<? extends T> type) {
        return this.components.remove(type);
    }

    public void applyComponents(DataComponentPatch patch) {
        this.components.applyPatch(patch);
    }

    public void applyComponents(DataComponentMap components) {
        this.components.setAll(components);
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
        return isSameFluidSameComponents(this, other);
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
        Identifier key = BuiltInRegistries.FLUID.getKey(this.getFluid());
        return Component.translatable("fluid_type." + key.getNamespace() + "." + key.getPath());
    }

    @Override
    public String toString() {
        return this.getAmount() + " " + this.getFluid();
    }
}
