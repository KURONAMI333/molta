package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Proxy cell of the heavy blast door. Carries the world offset from its
 * controller plus a synced {@code OPEN} value (so collision matches the
 * controller without a block entity), forwards right-clicks, hammer strikes
 * and redstone edges to the controller, and destroys the whole door when
 * broken.
 */
public class BlastDoorPartBlock extends Block implements IWrenchable {
    public static final MapCodec<BlastDoorPartBlock> CODEC = simpleCodec(BlastDoorPartBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    public BlastDoorPartBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(MachineFootprint.OFFSET_X, MachineFootprint.HORIZONTAL_BIAS)
                .setValue(MachineFootprint.OFFSET_Y, 0)
                .setValue(MachineFootprint.OFFSET_Z, MachineFootprint.HORIZONTAL_BIAS)
                .setValue(OPEN, false));
    }

    @Override
    public MapCodec<BlastDoorPartBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MachineFootprint.OFFSET_X, MachineFootprint.OFFSET_Y, MachineFootprint.OFFSET_Z, OPEN);
    }

    /** Decoded world offset (dx, dy, dz) from the controller. */
    public static Vec3i worldOffset(BlockState state) {
        return new Vec3i(
                state.getValue(MachineFootprint.OFFSET_X) - MachineFootprint.HORIZONTAL_BIAS,
                state.getValue(MachineFootprint.OFFSET_Y),
                state.getValue(MachineFootprint.OFFSET_Z) - MachineFootprint.HORIZONTAL_BIAS);
    }

    private static BlockState withWorldOffset(BlockState state, Vec3i offset) {
        return state
                .setValue(MachineFootprint.OFFSET_X, offset.getX() + MachineFootprint.HORIZONTAL_BIAS)
                .setValue(MachineFootprint.OFFSET_Y, offset.getY())
                .setValue(MachineFootprint.OFFSET_Z, offset.getZ() + MachineFootprint.HORIZONTAL_BIAS);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Vec3i o = worldOffset(state);
        int x = o.getX();
        int z = o.getZ();
        Vec3i rotated = switch (rotation) {
            case NONE -> o;
            case CLOCKWISE_90 -> new Vec3i(-z, o.getY(), x);
            case CLOCKWISE_180 -> new Vec3i(-x, o.getY(), -z);
            case COUNTERCLOCKWISE_90 -> new Vec3i(z, o.getY(), -x);
        };
        return withWorldOffset(state, rotated);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Vec3i o = worldOffset(state);
        Vec3i mirrored = switch (mirror) {
            case NONE -> o;
            case LEFT_RIGHT -> new Vec3i(-o.getX(), o.getY(), o.getZ());
            case FRONT_BACK -> new Vec3i(o.getX(), o.getY(), -o.getZ());
        };
        return withWorldOffset(state, mirrored);
    }

    private static HeavyBlastDoorBlockEntity controllerAt(Level level, BlockPos pos, BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        return level.getBlockEntity(masterPos) instanceof HeavyBlastDoorBlockEntity door ? door : null;
    }

    private static BlockPos masterPosOf(BlockPos pos, BlockState state) {
        return MachineFootprint.masterPos(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        HeavyBlastDoorBlockEntity door = controllerAt(level, pos, state);
        if (door != null) {
            door.toggleManually();
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return InteractionResult.PASS;
        }
        HeavyBlastDoorBlockEntity door = controllerAt(level, pos, state);
        if (door == null) {
            return InteractionResult.PASS;
        }
        return door.toggleAutoMode() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide()) {
            return;
        }
        HeavyBlastDoorBlockEntity door = controllerAt(level, pos, state);
        if (door != null) {
            door.onRedstoneUpdate(door.anyCellPowered());
        }
    }

    private static VoxelShape doorShape(BlockState state, BlockGetter level, BlockPos pos) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (level instanceof Level world && !world.isLoaded(masterPos)) {
            return Shapes.block();
        }
        BlockState masterState = level.getBlockState(masterPos);
        Direction facing = masterState.getBlock() instanceof HeavyBlastDoorBlock
                && masterState.hasProperty(HeavyBlastDoorBlock.FACING)
                ? masterState.getValue(HeavyBlastDoorBlock.FACING)
                : Direction.NORTH;
        Vec3i worldOff = worldOffset(state);
        Direction rightDir = facing.getClockWise();
        Direction backDir = facing.getOpposite();
        int right = worldOff.getX() * rightDir.getStepX() + worldOff.getZ() * rightDir.getStepZ();
        int up = worldOff.getY();
        int back = worldOff.getX() * backDir.getStepX() + worldOff.getZ() * backDir.getStepZ();
        return state.getValue(OPEN)
                ? GeoVoxelShapeLoader.geoCellShape("heavy_blast_door", "open",
                        HeavyBlastDoorBlock.OPEN_BONE_OFFSETS, facing, right, up, back)
                : GeoVoxelShapeLoader.geoCellShape("heavy_blast_door", facing, right, up, back);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return doorShape(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return doorShape(state, level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            BlockPos masterPos = masterPosOf(pos, state);
            if (level.isLoaded(masterPos)
                    && level.getBlockEntity(masterPos) instanceof HeavyBlastDoorBlockEntity) {
                level.destroyBlock(masterPos, true);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
