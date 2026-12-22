package com.kuronami.molta.machine;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemHandler;
import javax.annotation.Nullable;

/**
 * Common view of a Molta machine for external parts (bellows boost, gauge
 * readout). The boost aggregation lives here so every machine counts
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

    /** True when removing the block at {@code pos} may drop its live block-entity contents. */
    static boolean shouldDropOnRemoval(BlockPos pos) {
        return !MachineFootprint.isCascadeSuppressed() && !HammerPickupHelper.isSuppressingDrop(pos);
    }

    /** External fluid capability, or {@code null} when this machine exposes none. */
    @Nullable
    default MoltaFluidHandler externalFluidHandler() {
        return null;
    }

    /** External item capability, or {@code null} when this machine exposes none. */
    @Nullable
    default MoltaItemHandler externalItemHandler() {
        return null;
    }

    /** True when this machine is a waste-heat source (steam consumers only, never boilers). */
    default boolean isWasteHeatSource() {
        return false;
    }

    /** Steam consumed per tick while active, or 0 when inactive / not a source. */
    default int consumingSteamPerTick() {
        return 0;
    }

    /** Resolves any machine cell (controller or part) to its controller position, or null. */
    @Nullable
    static BlockPos controllerPosOf(Level level, BlockPos pos) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachinePartBlock) {
            BlockPos master = MachineFootprint.masterPos(pos, state);
            return level.isLoaded(master) ? master : null;
        }
        return pos;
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
