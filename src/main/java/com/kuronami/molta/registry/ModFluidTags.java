package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

/**
 * Fluid tags declared in {@code ModFluidTagsProvider}: spent steam that must
 * stay out of live-steam lines, and the boiler feed-water family.
 */
public final class ModFluidTags {
    /** Spent steam: gaseous, deliberately never in {@code c:steam}. */
    public static final TagKey<Fluid> EXHAUST_STEAM = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "exhaust_steam"));
    /** Boiler feed water: plain water and preheated condensate are interchangeable. */
    public static final TagKey<Fluid> BOILER_WATER = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "boiler_water"));

    private ModFluidTags() {
    }
}
