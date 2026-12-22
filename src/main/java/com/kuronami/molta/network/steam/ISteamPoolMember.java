package com.kuronami.molta.network.steam;

import net.minecraft.core.Direction;
import com.kuronami.molta.transfer.MoltaFluidStack;

/**
 * A block entity whose rated volume joins one {@link SteamSegment} pool.
 * Pipes always participate; an open valve participates only along its
 * facing axis, a closed valve and the pressure regulator are pool
 * boundaries and never participate.
 */
public interface ISteamPoolMember {

    /** Rated volume this block contributes to its segment (pipe 1,000 mB). */
    int getPoolRatedVolumeMb();

    /** Whether this member links to a neighbour through {@code side}. */
    boolean canConnectPool(Direction side);

    /** Share saved to NBT while unloaded or outside the segment. */
    MoltaFluidStack getSavedPoolShare();

    /** Restores the share saved while unloaded or outside the segment. */
    void setSavedPoolShare(MoltaFluidStack stack);

    /** Client visual sync hook: display fluid and this member share amount. */
    void onPoolVisualSync(MoltaFluidStack displayFluid, int shareAmountMb);

    /**
     * Pulls this member share from its segment pool onto the member.
     * Implementations call {@code setChanged()} when the share changed,
     * so a pool-only change still marks the member chunk for saving.
     */
    default void syncMirrorFromPool() {
    }
}
