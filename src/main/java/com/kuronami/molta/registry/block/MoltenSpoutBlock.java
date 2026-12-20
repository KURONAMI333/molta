package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Batch pouring spout. FACING is the pour direction; the back face
 * (facing opposite) draws fluid from a trough or machine behind it.
 */
public class MoltenSpoutBlock extends Block implements EntityBlock, IWrenchable {

    public static final MapCodec<MoltenSpoutBlock> CODEC = simpleCodec(MoltenSpoutBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POURING = BooleanProperty.create("pouring");

    /** North-facing solid elements of the flush trough-mating model, in pixels. */
    private static final double[][] ELEMENTS = {
            {0, 0, 12, 16, 2, 16},
            {0, 2, 12, 3, 8, 16},
            {13, 2, 12, 16, 8, 16},
            {3, 2, 4, 13, 3.5, 12},
            {3, 3.5, 4, 5, 8, 12},
            {11, 3.5, 4, 13, 8, 12},
            {5, 3.5, 4, 11, 7.5, 5},
            {13, 3.5, 6.5, 14.5, 7, 10},
            {4.5, 1, 4.5, 11.5, 2, 11.5},
            {5.5, 0, 5.5, 10.5, 1, 10.5},
    };

    private static final Map<Direction, VoxelShape> SHAPE_CACHE = new ConcurrentHashMap<>();

    public MoltenSpoutBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POURING, false));
    }

    @Override
    public MapCodec<MoltenSpoutBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POURING);
    }

    static VoxelShape shapeFor(Direction facing) {
        return SHAPE_CACHE.computeIfAbsent(facing, MoltenSpoutBlock::buildShape);
    }

    private static VoxelShape buildShape(Direction facing) {
        List<VoxelShape> parts = new java.util.ArrayList<>();
        for (double[] e : ELEMENTS) {
            double x0 = e[0] / 16.0;
            double y0 = e[1] / 16.0;
            double z0 = e[2] / 16.0;
            double x1 = e[3] / 16.0;
            double z1 = e[5] / 16.0;
            double rx0 = x0;
            double rz0 = z0;
            double rx1 = x1;
            double rz1 = z1;
            switch (facing) {
                case EAST -> {
                    rx0 = 1.0 - z1;
                    rx1 = 1.0 - z0;
                    rz0 = x0;
                    rz1 = x1;
                }
                case SOUTH -> {
                    rx0 = 1.0 - x1;
                    rx1 = 1.0 - x0;
                    rz0 = 1.0 - z1;
                    rz1 = 1.0 - z0;
                }
                case WEST -> {
                    rx0 = z0;
                    rx1 = z1;
                    rz0 = 1.0 - x1;
                    rz1 = 1.0 - x0;
                }
                default -> {
                }
            }
            parts.add(Block.box(rx0 * 16.0, y0 * 16.0, rz0 * 16.0, rx1 * 16.0, e[4], rz1 * 16.0));
        }
        VoxelShape combined = parts.get(0);
        for (int i = 1; i < parts.size(); i++) {
            combined = Shapes.or(combined, parts.get(i));
        }
        return combined;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction clickedFace = ctx.getClickedFace();
        if (clickedFace.getAxis().isHorizontal()) {
            return this.defaultBlockState().setValue(FACING, clickedFace);
        }
        Direction playerHorizontal = ctx.getHorizontalDirection();
        Direction preferred = resolveHorizontalSourceDirection(ctx.getLevel(), ctx.getClickedPos(), playerHorizontal);
        return this.defaultBlockState().setValue(FACING, preferred);
    }

    private static Direction resolveHorizontalSourceDirection(Level level, BlockPos pos, Direction playerHorizontal) {
        List<Direction> order = new ArrayList<>(4);
        Direction behindPlayer = playerHorizontal.getOpposite();
        order.add(behindPlayer);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (dir != behindPlayer) {
                order.add(dir);
            }
        }
        for (Direction dir : order) {
            BlockPos neighborPos = pos.relative(dir);
            if (!level.isLoaded(neighborPos)) {
                continue;
            }
            if (level.getBlockState(neighborPos).getBlock() instanceof MoltenTroughBlock) {
                return dir.getOpposite();
            }
        }
        for (Direction dir : order) {
            BlockPos neighborPos = pos.relative(dir);
            if (!level.isLoaded(neighborPos)) {
                continue;
            }
            if (level.getBlockState(neighborPos).getBlock() instanceof MoltenSpoutBlock) {
                continue;
            }
            if (level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, dir.getOpposite()) != null) {
                return dir.getOpposite();
            }
        }
        return playerHorizontal;
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return InteractionResult.PASS;
        }
        Direction next = state.getValue(FACING).getClockWise();
        level.setBlock(pos, state.setValue(FACING, next), Block.UPDATE_ALL);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && (!oldState.is(this) || oldState.getValue(FACING) != state.getValue(FACING))) {
            notifyNeighborTroughs(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !newState.is(this)) {
            notifyNeighborTroughs(level, pos);
        }
    }

    private static void notifyNeighborTroughs(Level level, BlockPos pos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = pos.relative(dir);
            if (level.isLoaded(neighborPos)
                    && level.getBlockEntity(neighborPos) instanceof MoltenTroughBlockEntity trough) {
                trough.updateConnections();
            }
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (FluidUtil.interactWithFluidHandler(player, InteractionHand.MAIN_HAND, level, pos,
                hitResult.getDirection())) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(POURING) && random.nextInt(3) == 0) {
            level.addParticle(ModParticles.MOLTEN_DROP.get(),
                    pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5,
                    0.0, -0.08, 0.0);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MoltenSpoutBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.MOLTEN_SPOUT.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((MoltenSpoutBlockEntity) be).serverTick();
    }
}
