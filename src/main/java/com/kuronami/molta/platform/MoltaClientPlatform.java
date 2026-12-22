package com.kuronami.molta.platform;

import com.kuronami.molta.transfer.MoltaFluidStack;

/**
 * Client-only loader SPI for Molta. Never referenced on dedicated servers.
 */
public interface MoltaClientPlatform {

    FluidVisual getFluidVisual(MoltaFluidStack stack);

    long toEmiFluidAmount(int millibuckets);

    void openGuideBook(String bookId);

    static MoltaClientPlatform get() {
        return MoltaServices.clientPlatform();
    }

    static void init(MoltaClientPlatform clientPlatform) {
        MoltaServices.initClientPlatform(clientPlatform);
    }
}
