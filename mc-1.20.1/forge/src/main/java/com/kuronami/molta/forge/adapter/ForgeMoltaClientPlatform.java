package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.platform.FluidVisual;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidStack;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;

import java.util.List;

/**
 * Client-only Forge 1.20.1 implementation of {@link MoltaClientPlatform}.
 */
public final class ForgeMoltaClientPlatform implements MoltaClientPlatform {

    public static final ForgeMoltaClientPlatform INSTANCE = new ForgeMoltaClientPlatform();

    private ForgeMoltaClientPlatform() {
    }

    @Override
    public FluidVisual getFluidVisual(MoltaFluidStack stack) {
        FluidStack forgeStack = stack.isEmpty()
                ? FluidStack.EMPTY
                : new FluidStack(stack.getFluid(), Math.max(1, stack.getAmount()), stack.getTag());
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(stack.getFluid());
        ResourceLocation still = ext.getStillTexture(forgeStack);
        ResourceLocation flow = ext.getFlowingTexture(forgeStack);
        int tint = ext.getTintColor(forgeStack);
        return new FluidVisual(still, flow, tint);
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
