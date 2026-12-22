package com.kuronami.molta.machine.client.render;

import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Decides whether the block next to a machine cell counts as a pipe for socket drawing, and
 * which textures its socket tube and flange use. This is the one place where a mod plugs its own
 * pipe blocks into {@link MachineSocketRenderer}; everything else about sockets is generic.
 *
 * <p>Example for vanilla-style pipe blocks whose connection toward the machine is a boolean
 * property:
 * <pre>{@code
 * MachinePipeDetector detector = (neighborState, towardMachine) -> {
 *     if (!(neighborState.getBlock() instanceof PipeBlock)) {
 *         return Optional.empty();
 *     }
 *     BooleanProperty prop = PipeBlock.PROPERTY_BY_DIRECTION.get(towardMachine);
 *     if (prop == null || !neighborState.getValue(prop)) {
 *         return Optional.empty();
 *     }
 *     return Optional.of(new MachinePipeDetector.PipeKind(
 *             ResourceLocation.fromNamespaceAndPath(MODID, "textures/block/my_pipe_tube.png"),
 *             ResourceLocation.fromNamespaceAndPath(MODID, "textures/block/my_pipe_flange.png")));
 * };
 * }</pre>
 */
@FunctionalInterface
public interface MachinePipeDetector {

    /** Tube and flange textures of one pipe kind. */
    record PipeKind(ResourceLocation tube, ResourceLocation flange) {
    }

    /**
     * The pipe joining through the neighbour, or empty when the neighbour is not an open pipe
     * toward the machine.
     *
     * @param neighborState the block state next to the machine cell
     * @param towardMachine the direction from the neighbour back toward the machine cell
     *                      (the opposite of the machine face that looks outside)
     */
    Optional<PipeKind> detect(BlockState neighborState, Direction towardMachine);
}
