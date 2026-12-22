package com.kuronami.molta.neoforge.adapter;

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

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Unit-test bootstrap for the loader test source set. Vanilla registries are
 * frozen by {@link Bootstrap#bootStrap()}, and since 26.x item default
 * components are data-driven and normally bound during a server resource
 * load. The FML JUnit environment has no datapack, so the pending component
 * initializers get a tolerant registry view: unknown registries and tags
 * resolve to empty placeholders instead of failing.
 */
final class TestRegistryBootstrap {

    private static HolderLookup.Provider registries;

    private TestRegistryBootstrap() {
    }

    static synchronized HolderLookup.Provider registries() {
        if (registries == null) {
            SharedConstants.tryDetectVersion();
            disableIdeOnlyValidation();
            Bootstrap.bootStrap();
            HolderLookup.Provider provider =
                    RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(datapackTolerant(provider))
                    .forEach(DataComponentInitializers.PendingComponents::apply);
            registries = provider;
        }
        return registries;
    }

    /**
     * NeoForge validates component values for equals/hashCode only in dev runs; the
     * placeholder tag sets below exist for tests, so skip that IDE-only validation.
     * The flag moved from {@code SharedConstants} to {@code DevUtil} in 26.4.
     */
    private static void disableIdeOnlyValidation() {
        for (String className : new String[] {"net.minecraft.SharedConstants", "net.minecraft.util.DevUtil"}) {
            try {
                Class<?> clazz = Class.forName(className);
                clazz.getField("IS_RUNNING_IN_IDE").setBoolean(null, false);
            } catch (ReflectiveOperationException ignored) {
                // The class or field does not exist in this version.
            }
        }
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
                        .<HolderLookup.RegistryLookup<T>>map(TestRegistryBootstrap::withEmptyTags)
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
