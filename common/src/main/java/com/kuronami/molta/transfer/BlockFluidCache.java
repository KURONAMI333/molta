package com.kuronami.molta.transfer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Cached view of a fluid handler exposed at a block position. Mirrors the
 * Level#getCapability contract behind a loader-specific cache.
 */
public interface BlockFluidCache {
    @Nullable
    MoltaFluidHandler getCapability();

    ServerLevel level();

    BlockPos pos();

    @Nullable
    Object context();
}
