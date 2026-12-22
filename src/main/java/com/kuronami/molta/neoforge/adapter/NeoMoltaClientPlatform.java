package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.platform.FluidVisual;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/**
 * Client-only NeoForge 1.21.1 implementation of {@link MoltaClientPlatform}.
 */
public final class NeoMoltaClientPlatform implements MoltaClientPlatform {

    public static final NeoMoltaClientPlatform INSTANCE = new NeoMoltaClientPlatform();

    private NeoMoltaClientPlatform() {
    }

    @Override
    public FluidVisual getFluidVisual(MoltaFluidStack stack) {
        var neoStack = NeoFluidConverters.toNeo(stack);
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(stack.getFluid());
        ResourceLocation still = ext.getStillTexture(neoStack);
        ResourceLocation flow = ext.getFlowingTexture(neoStack);
        int tint = ext.getTintColor(neoStack);
        return new FluidVisual(still, flow, tint);
    }

    @Override
    public long toEmiFluidAmount(int millibuckets) {
        return millibuckets;
    }

    @Override
    public void openGuideBook(String bookId) {
        if (MoltaPlatform.get().isModLoaded("kuronamiguide")) {
            com.kuronami.guide.api.client.GuideClientApi.openBook(bookId);
        }
    }
}
