package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

/**
 * Fluid tags declared in {@code ModFluidTagsProvider}: the boiler feed-water
 * family.
 */
public final class ModFluidTags {
    /** Boiler feed water. */
    public static final TagKey<Fluid> BOILER_WATER = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "boiler_water"));

    private ModFluidTags() {
    }
}
