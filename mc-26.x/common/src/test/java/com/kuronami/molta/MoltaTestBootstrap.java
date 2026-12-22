package com.kuronami.molta;

import java.util.Optional;
import java.util.stream.Stream;

import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;

/**
 * Shared unit-test bootstrap. Vanilla registries are frozen by
 * {@link Bootstrap#bootStrap()}, but since 26.x item default components are
 * data-driven and normally bound when server resources load. Unit tests have
 * no resource reload, so the pending component initializers are applied here
 * once; otherwise {@code new ItemStack(...)} fails with
 * "Components not bound yet".
 *
 * <p>The view handed to the initializers answers registries and tags that only
 * exist in a datapack (damage types, jukebox songs, ...) with placeholders, so
 * the vanilla initializers run without a full server resource load.</p>
 */
public final class MoltaTestBootstrap {

    private static HolderLookup.Provider registries;

    private MoltaTestBootstrap() {
    }

    /** Bootstraps registries and item components, returning the registry lookup. */
    public static synchronized HolderLookup.Provider registries() {
        if (registries == null) {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            HolderLookup.Provider provider =
                    RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(datapackTolerant(provider))
                    .forEach(DataComponentInitializers.PendingComponents::apply);
            registries = provider;
        }
        return registries;
    }

    private static HolderLookup.Provider datapackTolerant(HolderLookup.Provider delegate) {
        return new HolderLookup.Provider() {
            @Override
            public Stream<ResourceKey<? extends Registry<?>>> listRegistryKeys() {
                return delegate.listRegistryKeys();
            }

            @Override
            public <T> Optional<? extends HolderLookup.RegistryLookup<T>> lookup(
                    ResourceKey<? extends Registry<? extends T>> key) {
                return Optional.of(delegate.lookup(key)
                        .<HolderLookup.RegistryLookup<T>>map(MoltaTestBootstrap::withEmptyTags)
                        .orElseGet(() -> placeholder(key)));
            }
        };
    }

    private static <T> HolderLookup.RegistryLookup<T> withEmptyTags(HolderLookup.RegistryLookup<T> parent) {
        return new HolderLookup.RegistryLookup.Delegate<T>() {
            @Override
            public HolderLookup.RegistryLookup<T> parent() {
                return parent;
            }

            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> id) {
                return Optional.of(this.parent().get(id)
                        .orElseGet(() -> HolderSet.emptyNamed(this, id)));
            }
        };
    }

    /** Lookup for a datapack-only registry: empty tags and key-only element holders. */
    private static <T> HolderLookup.RegistryLookup<T> placeholder(
            ResourceKey<? extends Registry<? extends T>> registryKey) {
        return new HolderLookup.RegistryLookup<T>() {
            @Override
            public ResourceKey<? extends Registry<? extends T>> key() {
                return registryKey;
            }

            @Override
            public Lifecycle registryLifecycle() {
                return Lifecycle.stable();
            }

            @Override
            public Stream<Holder.Reference<T>> listElements() {
                return Stream.empty();
            }

            @Override
            public Stream<HolderSet.Named<T>> listTags() {
                return Stream.empty();
            }

            @Override
            public Optional<Holder.Reference<T>> get(ResourceKey<T> id) {
                return Optional.of(Holder.Reference.createStandAlone(this, id));
            }

            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> id) {
                return Optional.of(HolderSet.emptyNamed(this, id));
            }
        };
    }
}
