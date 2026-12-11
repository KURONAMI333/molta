package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A pipe block with one {@link PipeConnection} property per direction.
 * The smithing hammer toggles the clicked face: NONE -> NORMAL, then
 * NORMAL &lt;-&gt; EXTRACT.
 */
public abstract class AbstractPipeBlock extends Block implements IWrenchable {
    public static final EnumProperty<PipeConnection> NORTH = EnumProperty.create("north", PipeConnection.class);
    public static final EnumProperty<PipeConnection> SOUTH = EnumProperty.create("south", PipeConnection.class);
    public static final EnumProperty<PipeConnection> EAST = EnumProperty.create("east", PipeConnection.class);
    public static final EnumProperty<PipeConnection> WEST = EnumProperty.create("west", PipeConnection.class);
    public static final EnumProperty<PipeConnection> UP = EnumProperty.create("up", PipeConnection.class);
    public static final EnumProperty<PipeConnection> DOWN = EnumProperty.create("down", PipeConnection.class);

    private static final Map<Direction, EnumProperty<PipeConnection>> BY_DIRECTION = buildProperties();

    private static Map<Direction, EnumProperty<PipeConnection>> buildProperties() {
        Map<Direction, EnumProperty<PipeConnection>> map = new EnumMap<>(Direction.class);
        map.put(Direction.NORTH, NORTH);
        map.put(Direction.SOUTH, SOUTH);
        map.put(Direction.EAST, EAST);
        map.put(Direction.WEST, WEST);
        map.put(Direction.UP, UP);
        map.put(Direction.DOWN, DOWN);
        return map;
    }

    public static EnumProperty<PipeConnection> property(Direction direction) {
        return BY_DIRECTION.get(direction);
    }

    protected AbstractPipeBlock(Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any();
        for (EnumProperty<PipeConnection> prop : BY_DIRECTION.values()) {
            state = state.setValue(prop, PipeConnection.NONE);
        }
        this.registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Direction face = ctx.getClickedFace();
        EnumProperty<PipeConnection> prop = property(face);
        PipeConnection current = state.getValue(prop);
        boolean sneaking = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
        if (state.hasProperty(CastIronFluidPipeBlock.WINDOWED)
                && (sneaking || current == PipeConnection.NONE)) {
            if (!level.isClientSide()) {
                boolean windowed = state.getValue(CastIronFluidPipeBlock.WINDOWED);
                level.setBlock(pos, state.setValue(CastIronFluidPipeBlock.WINDOWED, !windowed), Block.UPDATE_ALL);
                level.playSound(null, pos, ModSounds.VALVE_TURN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        PipeConnection next = current == PipeConnection.NONE ? PipeConnection.NORMAL : current.toggled();
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(prop, next), Block.UPDATE_ALL);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Block.box(4.0, 4.0, 4.0, 12.0, 12.0, 12.0);
        for (Direction dir : Direction.values()) {
            if (state.getValue(property(dir)) == PipeConnection.NONE) {
                continue;
            }
            VoxelShape arm = switch (dir) {
                case NORTH -> Block.box(4.2, 4.2, 0.0, 11.8, 11.8, 4.0);
                case SOUTH -> Block.box(4.2, 4.2, 12.0, 11.8, 11.8, 16.0);
                case WEST -> Block.box(0.0, 4.2, 4.2, 4.0, 11.8, 11.8);
                case EAST -> Block.box(12.0, 4.2, 4.2, 16.0, 11.8, 11.8);
                case DOWN -> Block.box(4.2, 0.0, 4.2, 11.8, 4.0, 11.8);
                case UP -> Block.box(4.2, 12.0, 4.2, 11.8, 16.0, 11.8);
            };
            shape = Shapes.or(shape, arm);
        }
        return shape;
    }

    /** Whether this pipe type auto-connects (NORMAL) toward the given neighbour block. */
    protected abstract boolean autoConnectsTo(Block neighbor);

    /**
     * Whether the neighbour is a live endpoint for this pipe's medium
     * (a block exposing the matching capability). A manually set NORMAL face
     * toward such an endpoint (machine, tank, chest) is kept; a NORMAL face
     * whose neighbour no longer qualifies is cleared.
     */
    protected boolean isConnectionTarget(Level level, BlockPos neighborPos, Direction towardNeighbor) {
        return false;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        if (level.isClientSide()) {
            return;
        }
        BlockState updated = state;
        for (Direction dir : Direction.values()) {
            EnumProperty<PipeConnection> prop = property(dir);
            PipeConnection current = updated.getValue(prop);
            if (current == PipeConnection.EXTRACT) {
                continue;
            }
            BlockPos targetPos = pos.relative(dir);
            BlockState neighborState = level.getBlockState(targetPos);
            Block neighbor = neighborState.getBlock();
            if (autoConnectsTo(neighbor)) {
                updated = updated.setValue(prop, PipeConnection.NORMAL);
            } else if (current == PipeConnection.NORMAL
                    && !isConnectionTarget(level, targetPos, dir)) {
                updated = updated.setValue(prop, PipeConnection.NONE);
            }
        }
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
    }
}
