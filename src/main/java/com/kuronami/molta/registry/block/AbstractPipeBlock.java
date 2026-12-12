package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
 * A seamless continuous pipe block with one {@link PipeConnection} per direction
 * and a derived {@link PipeVisual} shape so straight runs render unbroken across
 * block boundaries. The smithing hammer toggles a face between NORMAL and EXTRACT.
 */
public abstract class AbstractPipeBlock extends Block implements IWrenchable {
    public static final EnumProperty<PipeConnection> NORTH = EnumProperty.create("north", PipeConnection.class);
    public static final EnumProperty<PipeConnection> SOUTH = EnumProperty.create("south", PipeConnection.class);
    public static final EnumProperty<PipeConnection> EAST = EnumProperty.create("east", PipeConnection.class);
    public static final EnumProperty<PipeConnection> WEST = EnumProperty.create("west", PipeConnection.class);
    public static final EnumProperty<PipeConnection> UP = EnumProperty.create("up", PipeConnection.class);
    public static final EnumProperty<PipeConnection> DOWN = EnumProperty.create("down", PipeConnection.class);
    public static final EnumProperty<PipeVisual> SHAPE = EnumProperty.create("shape", PipeVisual.class);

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

    public static BlockState withComputedShape(BlockState state) {
        boolean n = state.getValue(NORTH) != PipeConnection.NONE;
        boolean s = state.getValue(SOUTH) != PipeConnection.NONE;
        boolean e = state.getValue(EAST) != PipeConnection.NONE;
        boolean w = state.getValue(WEST) != PipeConnection.NONE;
        boolean u = state.getValue(UP) != PipeConnection.NONE;
        boolean d = state.getValue(DOWN) != PipeConnection.NONE;
        PipeVisual visual;
        if (w && e && !n && !s && !u && !d) {
            visual = PipeVisual.STRAIGHT_X;
        } else if (n && s && !w && !e && !u && !d) {
            visual = PipeVisual.STRAIGHT_Z;
        } else if (u && d && !n && !s && !w && !e) {
            visual = PipeVisual.STRAIGHT_Y;
        } else {
            visual = PipeVisual.JOINT;
        }
        return state.setValue(SHAPE, visual);
    }

    protected AbstractPipeBlock(Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(SHAPE, PipeVisual.JOINT);
        for (EnumProperty<PipeConnection> prop : BY_DIRECTION.values()) {
            state = state.setValue(prop, PipeConnection.NONE);
        }
        this.registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN, SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = this.defaultBlockState();
        for (Direction dir : Direction.values()) {
            BlockPos targetPos = pos.relative(dir);
            Block neighbor = level.getBlockState(targetPos).getBlock();
            if (autoConnectsTo(neighbor) || isConnectionTarget(level, targetPos, dir)) {
                state = state.setValue(property(dir), PipeConnection.NORMAL);
            }
        }
        return withComputedShape(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return withComputedShape(state);
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Direction face = ctx.getClickedFace();
        EnumProperty<PipeConnection> prop = property(face);
        PipeConnection current = state.getValue(prop);
        PipeConnection next = current == PipeConnection.NONE ? PipeConnection.NORMAL : current.toggled();
        if (!level.isClientSide()) {
            level.setBlock(pos, withComputedShape(state.setValue(prop, next)), Block.UPDATE_ALL);
            level.playSound(null, pos, ModSounds.VALVE_TURN.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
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
                case NORTH -> Block.box(4.0, 4.0, 0.0, 12.0, 12.0, 4.0);
                case SOUTH -> Block.box(4.0, 4.0, 12.0, 12.0, 12.0, 16.0);
                case WEST -> Block.box(0.0, 4.0, 4.0, 4.0, 12.0, 12.0);
                case EAST -> Block.box(12.0, 4.0, 4.0, 16.0, 12.0, 12.0);
                case DOWN -> Block.box(4.0, 0.0, 4.0, 12.0, 4.0, 12.0);
                case UP -> Block.box(4.0, 12.0, 4.0, 12.0, 16.0, 12.0);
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
            if (autoConnectsTo(neighbor) || isConnectionTarget(level, targetPos, dir)) {
                updated = updated.setValue(prop, PipeConnection.NORMAL);
            } else if (current == PipeConnection.NORMAL) {
                updated = updated.setValue(prop, PipeConnection.NONE);
            }
        }
        updated = withComputedShape(updated);
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
    }
}
