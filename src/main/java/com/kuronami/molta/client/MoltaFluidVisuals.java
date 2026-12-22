package com.kuronami.molta.client;

import com.kuronami.molta.platform.FluidVisual;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Loader-neutral fluid visual resolver. Molta's own fluids are resolved
 * directly from {@link MoltaFluidDef} (still/flowing textures and ARGB tint),
 * while vanilla and other mods' fluids fall back to the loader's
 * {@link MoltaClientPlatform#getFluidVisual(MoltaFluidStack)}.
 */
public final class MoltaFluidVisuals {

    private static volatile Map<Fluid, MoltaFluidDef> defByFluid;

    private MoltaFluidVisuals() {
    }

    public static FluidVisual resolve(MoltaFluidStack stack) {
        if (stack != null && !stack.isEmpty()) {
            FluidVisual own = ownVisual(stack.getFluid());
            if (own != null) {
                return own;
            }
        }
        return MoltaClientPlatform.get().getFluidVisual(stack == null ? MoltaFluidStack.EMPTY : stack);
    }

    public static FluidVisual resolve(Fluid fluid) {
        if (fluid != null) {
            FluidVisual own = ownVisual(fluid);
            if (own != null) {
                return own;
            }
        }
        Fluid target = fluid == null ? Fluids.EMPTY : fluid;
        return MoltaClientPlatform.get().getFluidVisual(new MoltaFluidStack(target, 1000));
    }

    private static FluidVisual ownVisual(Fluid fluid) {
        MoltaFluidDef def = defFor(fluid);
        if (def == null) {
            return null;
        }
        return new FluidVisual(def.stillTex(), def.flowTex(), def.tintArgb());
    }

    private static MoltaFluidDef defFor(Fluid fluid) {
        Map<Fluid, MoltaFluidDef> map = defByFluid;
        int expected = ModFluids.ALL_DEFS.size() * 2;
        if (map == null || map.size() < expected) {
            map = buildDefMap();
            if (map.size() >= expected) {
                defByFluid = map;
            }
        }
        return map.get(fluid);
    }

    private static Map<Fluid, MoltaFluidDef> buildDefMap() {
        Map<Fluid, MoltaFluidDef> map = new IdentityHashMap<>();
        for (MoltaFluidDef def : ModFluids.ALL_DEFS) {
            if (def.source().isBound()) {
                map.put(def.source().get(), def);
            }
            if (def.flowing().isBound()) {
                map.put(def.flowing().get(), def);
            }
        }
        return map;
    }
}
