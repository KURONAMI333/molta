package com.kuronami.molta.fabric.client;

import com.kuronami.molta.fabric.adapter.FabricFluidConverters;
import com.kuronami.molta.platform.FluidVisual;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.FluidUnits;
import com.kuronami.molta.transfer.MoltaFluidStack;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.runtime.IJeiRuntime;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/**
 * Client-only Fabric 1.21.1 implementation of {@link MoltaClientPlatform}.
 */
public final class FabricMoltaClientPlatform implements MoltaClientPlatform {

    public static final FabricMoltaClientPlatform INSTANCE = new FabricMoltaClientPlatform();

    private static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation WATER_FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");

    private FabricMoltaClientPlatform() {
    }

    @Override
    public FluidVisual getFluidVisual(MoltaFluidStack stack) {
        FluidVariant variant = FabricFluidConverters.toVariant(stack);
        TextureAtlasSprite[] sprites = FluidVariantRendering.getSprites(variant);
        ResourceLocation still = (sprites != null && sprites.length > 0 && sprites[0] != null)
                ? sprites[0].contents().name()
                : WATER_STILL;
        ResourceLocation flow = (sprites != null && sprites.length > 1 && sprites[1] != null)
                ? sprites[1].contents().name()
                : (sprites != null && sprites.length > 0 && sprites[0] != null ? still : WATER_FLOW);
        int color = FluidVariantRendering.getColor(variant);
        int argb = (color & 0xFF000000) == 0 ? (0xFF000000 | color) : color;
        return new FluidVisual(still, flow, argb);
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
