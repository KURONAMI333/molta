package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineFluidInteraction;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.ISteamPoolMember;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Fixed steam placer (1x1x1): counterpart to {@link SteamBreakerBlock}.
 * Places buffered {@link net.minecraft.world.item.BlockItem}s directly in front
 * of its facing while supplied with steam and not redstone-disabled.
 * Hammer cycles the facing.
 */
public class SteamPlacerBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<SteamPlacerBlock> CODEC = simpleCodec(SteamPlacerBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public SteamPlacerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<SteamPlacerBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape6Way("steam_placer", state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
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
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean sneaking = ctx.isSecondaryUseActive();
        Direction preferred = sneaking ? null : preferredSteamConnection(ctx);
        Direction facing;
        if (preferred != null) {
            facing = preferred.getOpposite();
        } else {
            Direction nearest = ctx.getNearestLookingDirection();
            facing = sneaking ? nearest : nearest.getOpposite();
        }
        return this.defaultBlockState().setValue(FACING, facing);
    }

    @Nullable
    private static Direction preferredSteamConnection(BlockPlaceContext ctx) {
        Direction preferred = null;
        for (Direction dir : ctx.getNearestLookingDirections()) {
            BlockPos neighborPos = ctx.getClickedPos().relative(dir);
            if (!isSteamConnection(neighborPos, ctx)) {
                continue;
            }
            if (preferred != null && dir.getAxis() != preferred.getAxis()) {
                return null;
            }
            preferred = dir;
        }
        return preferred;
    }

    private static boolean isSteamConnection(BlockPos neighborPos, BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos resolved = neighborPos;
        BlockState neighborState = level.getBlockState(neighborPos);
        Block block = neighborState.getBlock();
        if (block instanceof MachinePartBlock) {
            resolved = MachineFootprint.masterPos(neighborPos, neighborState);
            block = level.getBlockState(resolved).getBlock();
        }
        if (block instanceof CastIronFluidPipeBlock || block instanceof PressureRegulatorBlock) {
            return true;
        }
        return level.getBlockEntity(resolved) instanceof ISteamPoolMember;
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
        Direction[] values = Direction.values();
        Direction next = values[(state.getValue(FACING).ordinal() + 1) % values.length];
        level.setBlock(pos, state.setValue(FACING, next), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof SteamPlacerBlockEntity placer) {
            placer.setChanged();
            level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            if (!HammerPickupHelper.isSuppressingDrop(pos)
                    && level.getBlockEntity(pos) instanceof SteamPlacerBlockEntity placer) {
                placer.dropMachineContents(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SteamPlacerBlockEntity placer
                ? placer.getComparatorSignal() : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamPlacerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.STEAM_PLACER.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SteamPlacerBlockEntity) be).serverTick();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MachineFluidInteraction.tryInteract(stack, level, pos, player, hand, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
