package com.kuronami.molta.platform;

import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/**
 * Client-only loader SPI for Molta. Never referenced on dedicated servers.
 */
public interface MoltaClientPlatform {

    FluidVisual getFluidVisual(MoltaFluidStack stack);

    long toEmiFluidAmount(long millibuckets);

    /**
     * Converts millibuckets to the JEI platform fluid unit: droplets on
     * Fabric, millibuckets on NeoForge.
     */
    default long toJeiFluidAmount(long mb) {
        return toEmiFluidAmount(mb);
    }

    /** Hides the given fluids from JEI at runtime; no-op when JEI is absent. */
    void hideFluidsInJei(Object jeiRuntime, List<Fluid> fluids);

    void openGuideBook(String bookId);

    static MoltaClientPlatform get() {
        return MoltaServices.clientPlatform();
    }

    static void init(MoltaClientPlatform clientPlatform) {
        MoltaServices.initClientPlatform(clientPlatform);
    }
}
