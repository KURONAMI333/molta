package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.CastIronItemPipeBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Detects Molta's own logistics blocks (the {@code molta:pipe_connectable}
 * tag) next to a machine cell so {@link MachineSocketRenderer} draws a
 * socket tube in the matching pipe stock texture.
 */
public final class MoltaPipeDetector implements MachinePipeDetector {
    public static final MoltaPipeDetector INSTANCE = new MoltaPipeDetector();

    private static final ResourceLocation FLUID_PIPE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Molta.MODID, "textures/block/cast_iron_fluid_pipe.png");
    private static final ResourceLocation ITEM_PIPE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Molta.MODID, "textures/block/cast_iron_item_pipe.png");

    @Override
    public Optional<PipeKind> detect(BlockState neighborState, Direction towardMachine) {
        if (!(neighborState.getBlock() instanceof AbstractPipeBlock)) {
            return Optional.empty();
        }
        PipeConnection opposing = neighborState.getValue(
                AbstractPipeBlock.property(towardMachine.getOpposite()));
        if (opposing == PipeConnection.NONE) {
            return Optional.empty();
        }
        ResourceLocation texture = neighborState.getBlock() instanceof CastIronItemPipeBlock
                ? ITEM_PIPE_TEXTURE
                : FLUID_PIPE_TEXTURE;
        return Optional.of(new PipeKind(texture, texture));
    }
}
