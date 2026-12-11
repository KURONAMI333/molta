package com.kuronami.molta.machine;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;

/**
 * Common view of a Molta machine for external parts (bellows boost, gauge
 * dial readout). The boost aggregation lives here so every machine counts
 * facing bellows the same way.
 */
public interface IMoltaMachine {

    /** Maximum number of bellows that can boost one machine. */
    int MAX_BELLOWS = 2;

    /** True while the machine is processing / burning / running. */
    boolean isActive();

    /** Primary fluid fill ratio in [0, 1] shown by a gauge dial. */
    float fillRatio();

    /** Opens this machine's GUI for {@code player}. Default: no GUI. */
    default void openMenu(Player player) {
    }

    /** Drops this machine's contents at {@code pos} when it is broken. Default: nothing. */
    default void dropMachineContents(Level level, BlockPos pos) {
    }

    /** External fluid capability, or {@code null} when this machine exposes none. */
    @Nullable
    default IFluidHandler externalFluidHandler() {
        return null;
    }

    /** External item capability, or {@code null} when this machine exposes none. */
    @Nullable
    default IItemHandler externalItemHandler() {
        return null;
    }

    /**
     * Counts copper bellows (up to {@link #MAX_BELLOWS}) whose front cell is one
     * of this machine's footprint cells. A bellows boosts only the single
     * machine cell its own facing points at, so it can never feed two machines.
     */
    static int countFacingBellows(Level level, BlockPos masterPos, Direction facing, MachineFootprint footprint) {
        int count = 0;
        for (BlockPos cell : MachinePlacementSupport.occupiedPositions(masterPos, facing, footprint)) {
            for (Direction dir : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
                BlockPos neighborPos = cell.relative(dir);
                BlockState neighbor = level.getBlockState(neighborPos);
                if (neighbor.is(ModBlocks.COPPER_BELLOWS.get())
                        && neighbor.getValue(CopperBellowsBlock.FACING) == dir.getOpposite()) {
                    count++;
                }
            }
        }
        return Math.min(MAX_BELLOWS, count);
    }
}
