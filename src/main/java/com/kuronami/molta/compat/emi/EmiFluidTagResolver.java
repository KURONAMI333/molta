package com.kuronami.molta.compat.emi;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.LinkedHashMap;
import java.util.List;

/** Resolves a fluid tag to one representative fluid per fluid type (source preferred). */
public final class EmiFluidTagResolver {
    private EmiFluidTagResolver() {
    }

    public static List<Fluid> resolve(TagKey<Fluid> tag) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return List.of();
        }
        try {
            var holderSet = level.registryAccess().lookupOrThrow(Registries.FLUID).getOrThrow(tag);
            var byType = new LinkedHashMap<FluidType, Fluid>();
            holderSet.stream().map(Holder::value).forEach(fluid -> byType.merge(
                    fluid.getFluidType(), fluid,
                    (a, b) -> a instanceof BaseFlowingFluid.Source ? a : b));
            return List.copyOf(byType.values());
        } catch (RuntimeException e) {
            return List.of();
        }
    }
}
