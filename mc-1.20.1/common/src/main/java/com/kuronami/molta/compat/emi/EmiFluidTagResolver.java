package com.kuronami.molta.compat.emi;

import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;

import java.util.LinkedHashMap;
import java.util.List;

/** Resolves a fluid tag to one representative fluid per fluid type (source preferred). */
public final class EmiFluidTagResolver {
    private EmiFluidTagResolver() {
    }

    public static List<Fluid> resolve(TagKey<Fluid> tag) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft == null ? null : minecraft.level;
        if (level == null) {
            return List.of();
        }
        try {
            var holderSet = level.registryAccess().registryOrThrow(Registries.FLUID).getTag(tag);
            if (holderSet.isEmpty()) {
                return List.of();
            }
            var byType = new LinkedHashMap<ResourceLocation, Fluid>();
            for (Holder<Fluid> holder : holderSet.get()) {
                Fluid fluid = holder.value();
                byType.merge(groupKey(fluid), fluid,
                        (existing, incoming) -> isSourceFluid(existing) ? existing : incoming);
            }
            return List.copyOf(byType.values());
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private static ResourceLocation groupKey(Fluid fluid) {
        MoltaFluidDef def = moltaDef(fluid);
        if (def != null) {
            return def.source().id();
        }
        if (fluid instanceof FlowingFluid flowing) {
            return BuiltInRegistries.FLUID.getKey(flowing.getSource());
        }
        return BuiltInRegistries.FLUID.getKey(fluid);
    }

    private static MoltaFluidDef moltaDef(Fluid fluid) {
        for (MoltaFluidDef def : ModFluids.ALL_DEFS) {
            if ((def.source().isBound() && def.source().get() == fluid)
                    || (def.flowing().isBound() && def.flowing().get() == fluid)) {
                return def;
            }
        }
        return null;
    }

    private static boolean isSourceFluid(Fluid fluid) {
        for (MoltaFluidDef def : ModFluids.ALL_DEFS) {
            if (def.source().isBound() && def.source().get() == fluid) {
                return true;
            }
            if (def.flowing().isBound() && def.flowing().get() == fluid) {
                return false;
            }
        }
        if (fluid instanceof FlowingFluid flowing) {
            return flowing.getSource() == fluid;
        }
        return true;
    }
}
