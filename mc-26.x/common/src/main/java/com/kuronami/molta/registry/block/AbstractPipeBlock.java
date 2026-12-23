package com.kuronami.molta.registry.block;

import javax.annotation.Nullable;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.LevelReader;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.IPipeBlockedFaces;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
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

    /** Glass window on straight runs (default) versus the opaque barrel. Sneak + centred hammer click toggles it. */
    public static final BooleanProperty WINDOWED = BooleanProperty.create("windowed");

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
        BlockState state = this.stateDefinition.any().setValue(SHAPE, PipeVisual.JOINT).setValue(WINDOWED, true);
        for (EnumProperty<PipeConnection> prop : BY_DIRECTION.values()) {
            state = state.setValue(prop, PipeConnection.NONE);
        }
        this.registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN, SHAPE, WINDOWED);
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
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        return withComputedShape(state);
    }

    protected boolean canConnectToward(Level level, BlockPos pos, Direction dir) {
        BlockPos targetPos = pos.relative(dir);
        Block neighbor = level.getBlockState(targetPos).getBlock();
        return autoConnectsTo(neighbor) || isConnectionTarget(level, targetPos, dir);
    }

    private static IPipeBlockedFaces blockedFaces(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof IPipeBlockedFaces faces ? faces : null;
    }

    private static boolean faceBlocked(Level level, BlockPos pos, Direction dir) {
        IPipeBlockedFaces faces = blockedFaces(level, pos);
        return faces != null && faces.isFaceBlocked(dir);
    }

    private static void setFaceBlocked(Level level, BlockPos pos, Direction dir, boolean blocked) {
        IPipeBlockedFaces faces = blockedFaces(level, pos);
        if (faces != null) {
            faces.setFaceBlocked(dir, blocked);
        }
    }

    /** Resolves the face to toggle from click position, or null to not grow a branch into air. */
    private Direction resolveHammerTarget(Level level, BlockPos pos, BlockState state, UseOnContext ctx) {
        Vec3 click = ctx.getClickLocation();
        double lx = click.x - pos.getX();
        double ly = click.y - pos.getY();
        double lz = click.z - pos.getZ();
        Direction.Axis faceAxis = ctx.getClickedFace().getAxis();
        double bestOffset = -1.0;
        Direction bestDir = null;
        if (faceAxis != Direction.Axis.X) {
            double offset = Math.abs(lx - 0.5);
            if (offset > bestOffset) {
                bestOffset = offset;
                bestDir = lx < 0.5 ? Direction.WEST : Direction.EAST;
            }
        }
        if (faceAxis != Direction.Axis.Y) {
            double offset = Math.abs(ly - 0.5);
            if (offset > bestOffset) {
                bestOffset = offset;
                bestDir = ly < 0.5 ? Direction.DOWN : Direction.UP;
            }
        }
        if (faceAxis != Direction.Axis.Z) {
            double offset = Math.abs(lz - 0.5);
            if (offset > bestOffset) {
                bestOffset = offset;
                bestDir = lz < 0.5 ? Direction.NORTH : Direction.SOUTH;
            }
        }
        if (bestDir != null && bestOffset >= 0.25
                && state.getValue(property(bestDir)) != PipeConnection.NONE) {
            return bestDir;
        }
        Direction face = ctx.getClickedFace();
        if (canConnectToward(level, pos, face)
                || state.getValue(property(face)) != PipeConnection.NONE) {
            return face;
        }
        Direction found = null;
        int count = 0;
        for (Direction dir : Direction.values()) {
            BlockPos targetPos = pos.relative(dir);
            Block neighbor = level.getBlockState(targetPos).getBlock();
            if (!autoConnectsTo(neighbor) && isConnectionTarget(level, targetPos, dir)) {
                found = dir;
                count++;
            }
        }
        return count == 1 ? found : null;
    }

    /** True when the click sits in the centred region of the clicked face (not near any edge arm). */
    private static boolean isCentredClick(BlockPos pos, UseOnContext ctx) {
        Vec3 click = ctx.getClickLocation();
        double lx = click.x - pos.getX();
        double ly = click.y - pos.getY();
        double lz = click.z - pos.getZ();
        Direction.Axis faceAxis = ctx.getClickedFace().getAxis();
        double maxOffset = 0.0;
        if (faceAxis != Direction.Axis.X) {
            maxOffset = Math.max(maxOffset, Math.abs(lx - 0.5));
        }
        if (faceAxis != Direction.Axis.Y) {
            maxOffset = Math.max(maxOffset, Math.abs(ly - 0.5));
        }
        if (faceAxis != Direction.Axis.Z) {
            maxOffset = Math.max(maxOffset, Math.abs(lz - 0.5));
        }
        return maxOffset < 0.25;
    }

    private InteractionResult toggleWindowed(Level level, BlockPos pos, BlockState state) {
        if (!level.isClientSide()) {
            boolean next = !state.getValue(WINDOWED);
            level.setBlock(pos, withComputedShape(state.setValue(WINDOWED, next)), Block.UPDATE_ALL);
            MoltaSoundCues.playHammerStrike(level, pos, SoundSource.BLOCKS, 0.50F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Toggles round-robin routing on an item pipe's EXTRACT face (sneak + hammer). */
    private InteractionResult toggleRoundRobin(Level level, BlockPos pos, ItemPipeBlockEntity pipe, Direction face) {
        if (!level.isClientSide()) {
            boolean on = pipe.toggleRoundRobin();
            MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.5F, on ? 1.12F : 0.92F);
            if (level instanceof ServerLevel serverLevel) {
                double cx = pos.getX() + 0.5 + face.getStepX() * 0.55;
                double cy = pos.getY() + 0.5 + face.getStepY() * 0.55;
                double cz = pos.getZ() + 0.5 + face.getStepZ() * 0.55;
                serverLevel.sendParticles(on ? ParticleTypes.CRIT : ParticleTypes.SMOKE,
                        cx, cy, cz, on ? 6 : 4, 0.12, 0.12, 0.12, 0.01);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos().immutable();
        BlockState state = level.getBlockState(pos);
        Direction targetDir = resolveHammerTarget(level, pos, state, ctx);
        boolean sneaking = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
        // Sneak on an already-EXTRACT item pipe face toggles round-robin routing.
        if (sneaking && targetDir != null
                && state.getValue(property(targetDir)) == PipeConnection.EXTRACT
                && level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipe) {
            return toggleRoundRobin(level, pos, pipe, targetDir);
        }
        // Sneak + centred click (or sneak on a face with no arm target) flips the
        // glass window; every other click keeps the NORMAL / EXTRACT cycling below.
        if (sneaking && (isCentredClick(pos, ctx) || targetDir == null)) {
            return toggleWindowed(level, pos, state);
        }
        if (targetDir == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            EnumProperty<PipeConnection> prop = property(targetDir);
            PipeConnection current = state.getValue(prop);
            BlockPos neighborPos = pos.relative(targetDir).immutable();
            BlockState neighborState = level.getBlockState(neighborPos);
            float pitch;
            if (!canConnectToward(level, pos, targetDir)) {
                // Stale branch with no endpoint left: clear it, never keep it floating.
                setFaceBlocked(level, pos, targetDir, false);
                level.setBlock(pos, withComputedShape(state.setValue(prop, PipeConnection.NONE)),
                        Block.UPDATE_ALL);
                pitch = 0.90F;
            } else if (neighborState.getBlock() instanceof AbstractPipeBlock) {
                Direction opposite = targetDir.getOpposite();
                boolean reconnect = current == PipeConnection.NONE;
                // Set blocked flags first so neighbourChanged from the first setBlock keeps them.
                setFaceBlocked(level, pos, targetDir, !reconnect);
                setFaceBlocked(level, neighborPos, opposite, !reconnect);
                PipeConnection nextHere = reconnect ? PipeConnection.NORMAL : PipeConnection.NONE;
                level.setBlock(pos, withComputedShape(state.setValue(prop, nextHere)), Block.UPDATE_ALL);
                BlockState nState = level.getBlockState(neighborPos);
                level.setBlock(neighborPos,
                        withComputedShape(nState.setValue(property(opposite), nextHere)), Block.UPDATE_ALL);
                pitch = reconnect ? 1.0F : 0.90F;
            } else {
                // Non-pipe endpoint: NORMAL -> EXTRACT -> NONE(blocked) -> NORMAL.
                PipeConnection next;
                boolean blocked;
                switch (current) {
                    case NORMAL -> {
                        next = PipeConnection.EXTRACT;
                        blocked = false;
                        pitch = 1.08F;
                    }
                    case EXTRACT -> {
                        next = PipeConnection.NONE;
                        blocked = true;
                        pitch = 0.90F;
                    }
                    default -> {
                        next = PipeConnection.NORMAL;
                        blocked = false;
                        pitch = 1.0F;
                    }
                }
                setFaceBlocked(level, pos, targetDir, blocked);
                level.setBlock(pos, withComputedShape(state.setValue(prop, next)), Block.UPDATE_ALL);
            }
            MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.5F, pitch);
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                SteamNetworkManager.get(serverLevel).markTopologyChanged(serverLevel, pos);
            }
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
            @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide()) {
            return;
        }
        BlockState updated = state;
        IPipeBlockedFaces faces = blockedFaces(level, pos);
        for (Direction dir : Direction.values()) {
            EnumProperty<PipeConnection> prop = property(dir);
            PipeConnection current = updated.getValue(prop);
            BlockPos targetPos = pos.relative(dir);
            boolean connectable = autoConnectsTo(level.getBlockState(targetPos).getBlock())
                    || isConnectionTarget(level, targetPos, dir);
            if (!connectable) {
                if (faces != null && faces.isFaceBlocked(dir)) {
                    faces.setFaceBlocked(dir, false);
                }
                updated = updated.setValue(prop, PipeConnection.NONE);
            } else if (current == PipeConnection.EXTRACT) {
                // Keep EXTRACT while its endpoint is still there.
            } else if (faces != null && faces.isFaceBlocked(dir)) {
                updated = updated.setValue(prop, PipeConnection.NONE);
            } else {
                updated = updated.setValue(prop, PipeConnection.NORMAL);
            }
        }
        updated = withComputedShape(updated);
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                SteamNetworkManager.get(serverLevel).markTopologyChanged(serverLevel, pos);
            }
        }
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
    }
}
