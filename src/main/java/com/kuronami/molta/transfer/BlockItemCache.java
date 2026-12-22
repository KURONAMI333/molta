package com.kuronami.molta.transfer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Cached view of an item handler exposed at a block position.
 */
public interface BlockItemCache {
    @Nullable
    MoltaItemHandler getCapability();

    ServerLevel level();

    BlockPos pos();

    @Nullable
    Object context();
}
