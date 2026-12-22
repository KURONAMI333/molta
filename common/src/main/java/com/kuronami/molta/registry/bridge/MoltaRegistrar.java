package com.kuronami.molta.registry.bridge;

import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/**
 * Loader-provided registration sink passed into {@link MoltaRegistry#registerAll}.
 */
@FunctionalInterface
public interface MoltaRegistrar<R> {

    /** Registers one entry and binds the resulting loader holder into {@code target}. */
    <T extends R> void register(ResourceLocation id, Supplier<T> factory, MoltaReg<T> target);

    /** Registers a legacy save-migration alias when supported by the loader. */
    default void addAlias(ResourceLocation from, ResourceLocation to) {
    }
}
