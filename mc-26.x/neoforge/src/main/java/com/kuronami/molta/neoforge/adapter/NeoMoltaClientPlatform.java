package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.platform.FluidVisual;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidStack;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Client-only NeoForge 1.21.1 implementation of {@link MoltaClientPlatform}.
 */
public final class NeoMoltaClientPlatform implements MoltaClientPlatform {

    public static final NeoMoltaClientPlatform INSTANCE = new NeoMoltaClientPlatform();

    private NeoMoltaClientPlatform() {
    }

    @Override
    public FluidVisual getFluidVisual(MoltaFluidStack stack) {
        var def = NeoFluidRegistrar.findDef(stack.getFluid());
        if (def == null) {
            return new FluidVisual(
                    Identifier.withDefaultNamespace("block/water_still"),
                    Identifier.withDefaultNamespace("block/water_flow"),
                    0xFFFFFFFF);
        }
        return new FluidVisual(def.stillTex(), def.flowTex(), def.tintArgb());
    }

    @Override
    public long toEmiFluidAmount(long millibuckets) {
        return millibuckets;
    }

    @Override
    public void hideFluidsInJei(Object jeiRuntime, List<Fluid> fluids) {
        if (jeiRuntime == null || fluids == null || fluids.isEmpty()) {
            return;
        }
        if (!MoltaPlatform.get().isModLoaded("jei")) {
            return;
        }
        JeiFluidHider.hide(jeiRuntime, fluids);
    }

    /** Isolates JEI class references so this adapter loads safely without JEI. */
    private static final class JeiFluidHider {
        private JeiFluidHider() {
        }

        static void hide(Object jeiRuntime, List<Fluid> fluids) {
            if (!(jeiRuntime instanceof IJeiRuntime runtime)) {
                return;
            }
            List<FluidStack> hiddenFluids = fluids.stream()
                    .map(fluid -> new FluidStack(fluid, 1000))
                    .toList();
            if (hiddenFluids.isEmpty()) {
                return;
            }
            runtime.getIngredientManager().getIngredientTypeChecked(hiddenFluids.get(0))
                    .ifPresent(type -> runtime.getIngredientManager()
                            .removeIngredientsAtRuntime(type, hiddenFluids));
        }
    }

    @Override
    public void openGuideBook(String bookId) {
        if (MoltaPlatform.get().isModLoaded("kuronami_guide")) {
            com.kuronami.guide.api.client.GuideClientApi.openBook(bookId);
        }
    }
}
