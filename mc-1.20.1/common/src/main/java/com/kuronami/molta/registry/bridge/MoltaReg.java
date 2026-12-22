package com.kuronami.molta.registry.bridge;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Loader-neutral registry reference implementing {@link Supplier}, {@link Holder}
 * and {@link ItemLike}.
 *
 * <p>On NeoForge 1.21.1 each instance is bound during mod construction to the
 * corresponding {@code DeferredHolder} (which is itself a {@link Holder} and
 * {@link Supplier}). On Fabric each instance is bound at registration time to
 * the {@link Holder.Reference} returned by {@code Registry.registerForHolder}.
 * Implementing {@link Holder} directly lets armour items and sound references
 * pass registry constants without loader-specific wrapper types.</p>
 */
public final class MoltaReg<T> implements Supplier<T>, Holder<T>, ItemLike {

    private final ResourceLocation id;
    @Nullable
    private volatile Supplier<? extends T> valueSupplier;
    @Nullable
    private volatile Holder<?> holderDelegate;

    private MoltaReg(ResourceLocation id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    /** Creates an unbound handle to be bound by a loader registrar during bootstrap. */
    public static <T> MoltaReg<T> deferred(ResourceLocation id) {
        return new MoltaReg<>(id);
    }

    /** Creates a handle already bound to a {@link Holder} (useful in unit tests). */
    public static <T> MoltaReg<T> bound(ResourceLocation id, Holder<T> holder) {
        MoltaReg<T> reg = new MoltaReg<>(id);
        reg.bind(holder);
        return reg;
    }

    /** Binds this handle to a {@link Holder} whose value is of type {@code T}. */
    public void bind(Holder<T> holder) {
        Objects.requireNonNull(holder, "holder");
        this.holderDelegate = holder;
        this.valueSupplier = holder::value;
    }

    /**
     * Binds this handle when the underlying registry holder is typed on a
     * supertype {@code R} (e.g. {@code DeferredHolder<Block, SteamBoilerBlock>}
     * where {@code Holder<Block>} and {@code Supplier<SteamBoilerBlock>} coexist).
     */
    public void bindHolder(Holder<?> holder, Supplier<? extends T> supplier) {
        this.holderDelegate = Objects.requireNonNull(holder, "holder");
        this.valueSupplier = Objects.requireNonNull(supplier, "supplier");
    }

    /** Returns the registry identifier for this entry. */
    public ResourceLocation id() {
        return id;
    }

    /** Alias for {@link #id()} matching {@code DeferredHolder#getId()}. */
    public ResourceLocation getId() {
        return id;
    }

    /** Builds a {@link ResourceKey} for this entry in the given registry. */
    public ResourceKey<T> key(ResourceKey<? extends Registry<T>> registryKey) {
        return ResourceKey.create(registryKey, id);
    }

    /**
     * Returns an explicit {@link Holder} view. When bound to a holder whose
     * registry type matches {@code T}, returns the underlying holder directly;
     * otherwise returns {@code this}.
     */
    @SuppressWarnings("unchecked")
    public Holder<T> holder() {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null ? (Holder<T>) delegate : this;
    }

    @Override
    public T get() {
        Supplier<? extends T> supplier = this.valueSupplier;
        if (supplier == null) {
            throw new IllegalStateException("MoltaReg is not bound yet: " + id);
        }
        return supplier.get();
    }

    @Override
    public T value() {
        return get();
    }

    @Override
    public Item asItem() {
        T val = get();
        if (val instanceof ItemLike itemLike) {
            return itemLike.asItem();
        }
        throw new UnsupportedOperationException("MoltaReg " + id + " does not hold an ItemLike value: " + val);
    }

    @Override
    public boolean isBound() {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null && delegate.isBound();
    }

    @Override
    public boolean is(ResourceLocation location) {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null ? delegate.is(location) : this.id.equals(location);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean is(ResourceKey<T> resourceKey) {
        Holder<?> delegate = this.holderDelegate;
        if (delegate != null) {
            return ((Holder) delegate).is(resourceKey);
        }
        return resourceKey != null && this.id.equals(resourceKey.location());
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean is(Predicate<ResourceKey<T>> predicate) {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null && ((Holder) delegate).is(predicate);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean is(TagKey<T> tagKey) {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null && ((Holder) delegate).is(tagKey);
    }

    @Deprecated
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean is(Holder<T> other) {
        if (other == this) {
            return true;
        }
        if (other == null) {
            return false;
        }
        Holder<?> target = other instanceof MoltaReg<?> otherReg && otherReg.holderDelegate != null
                ? otherReg.holderDelegate
                : other;
        Holder<?> delegate = this.holderDelegate;
        if (delegate == null) {
            if (target instanceof MoltaReg<?> reg && reg.holderDelegate == null) {
                return this.id.equals(reg.id);
            }
            Optional<ResourceKey<T>> key = (Optional<ResourceKey<T>>) (Optional<?>) target.unwrapKey();
            return key.map(resourceKey -> this.id.equals(resourceKey.location())).orElse(false);
        }
        if (delegate == target || delegate.equals(target)) {
            return true;
        }
        Optional<? extends ResourceKey<?>> mine = delegate.unwrapKey();
        Optional<? extends ResourceKey<?>> theirs = target.unwrapKey();
        return mine.isPresent() && theirs.isPresent() && mine.get().equals(theirs.get());
    }

    @Override
    @SuppressWarnings("unchecked")
    public Stream<TagKey<T>> tags() {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null ? ((Holder<T>) delegate).tags() : Stream.empty();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Either<ResourceKey<T>, T> unwrap() {
        Holder<?> delegate = this.holderDelegate;
        if (delegate != null) {
            return ((Holder<T>) delegate).unwrap();
        }
        throw new IllegalStateException("MoltaReg is not bound yet: " + id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<ResourceKey<T>> unwrapKey() {
        Holder<?> delegate = this.holderDelegate;
        if (delegate != null) {
            return (Optional<ResourceKey<T>>) (Optional<?>) delegate.unwrapKey();
        }
        return Optional.empty();
    }

    @Override
    public Kind kind() {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null ? delegate.kind() : Kind.REFERENCE;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean canSerializeIn(HolderOwner<T> owner) {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null && ((Holder) delegate).canSerializeIn(owner);
    }

    public String getRegisteredName() {
        Holder<?> delegate = this.holderDelegate;
        if (delegate == null) {
            return id.toString();
        }
        return delegate.unwrapKey()
                .map(key -> key.location().toString())
                .orElse(id.toString());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof MoltaReg<?> other) {
            if (this.holderDelegate != null && other.holderDelegate != null) {
                return this.holderDelegate.equals(other.holderDelegate);
            }
            return this.id.equals(other.id) && Objects.equals(this.unwrapKey(), other.unwrapKey());
        }
        if (obj instanceof Holder<?> otherHolder) {
            Holder<?> delegate = this.holderDelegate;
            if (delegate != null && delegate.equals(otherHolder)) {
                return true;
            }
            Optional<ResourceKey<T>> myKey = this.unwrapKey();
            return myKey.isPresent() && myKey.equals(otherHolder.unwrapKey());
        }
        return false;
    }

    @Override
    public int hashCode() {
        Holder<?> delegate = this.holderDelegate;
        return delegate != null ? delegate.hashCode() : id.hashCode();
    }

    @Override
    public String toString() {
        return "MoltaReg[" + id + "]";
    }
}
