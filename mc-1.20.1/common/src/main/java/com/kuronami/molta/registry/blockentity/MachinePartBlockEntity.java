package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lightweight placeholder cell for {@code MachinePartBlock} proxy cells.
 * Carries no tick, no NBT and no per-cell state: the proxy's world offset
 * and the controller's machine already define the cell.
 */
public class MachinePartBlockEntity extends BlockEntity {
    public MachinePartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE_PART.get(), pos, state);
    }
}
