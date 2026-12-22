package com.kuronami.molta.fabric.client;

import com.kuronami.molta.fabric.adapter.FabricFluidRegistrar;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.platform.FluidVisual;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.FluidUnits;
import com.kuronami.molta.transfer.MoltaFluidStack;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/**
 * Client-only Fabric 26.3 implementation of {@link MoltaClientPlatform}.
 */
public final class FabricMoltaClientPlatform implements MoltaClientPlatform {

    public static final FabricMoltaClientPlatform INSTANCE = new FabricMoltaClientPlatform();

    private static final Identifier WATER_STILL = Identifier.withDefaultNamespace("block/water_still");
    private static final Identifier WATER_FLOW = Identifier.withDefaultNamespace("block/water_flow");

    private FabricMoltaClientPlatform() {
    }

    @Override
    public FluidVisual getFluidVisual(MoltaFluidStack stack) {
        MoltaFluidDef def = FabricFluidRegistrar.findDef(stack.getFluid());
        if (def == null) {
            return new FluidVisual(WATER_STILL, WATER_FLOW, 0xFFFFFFFF);
        }
        return new FluidVisual(def.stillTex(), def.flowTex(), def.tintArgb());
    }

    @Override
    public long toEmiFluidAmount(long millibuckets) {
        return FluidUnits.mbToDroplets(millibuckets);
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

    /** Isolates JEI API class references so this adapter loads safely without JEI. */
    private static final class JeiFluidHider {
        private JeiFluidHider() {
        }

        static void hide(Object jeiRuntime, List<Fluid> fluids) {
            if (!(jeiRuntime instanceof IJeiRuntime runtime)) {
                return;
            }
            removeWithHelper(runtime, runtime.getJeiHelpers().getPlatformFluidHelper(), fluids);
        }

        private static <T> void removeWithHelper(IJeiRuntime runtime,
                IPlatformFluidHelper<T> helper, List<Fluid> fluids) {
            long bucket = helper.bucketVolume();
            List<T> hidden = fluids.stream()
                    .map(fluid -> helper.create(fluid.builtInRegistryHolder(), bucket))
                    .toList();
            if (!hidden.isEmpty()) {
                runtime.getIngredientManager().removeIngredientsAtRuntime(
                        helper.getFluidIngredientType(), hidden);
            }
        }
    }

    @Override
    public void openGuideBook(String bookId) {
        if (MoltaPlatform.get().isModLoaded("kuronami_guide")) {
            com.kuronami.guide.api.client.GuideClientApi.openBook(bookId);
        }
    }
}
