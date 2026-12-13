package com.kuronami.molta.registry.block;

import com.kuronami.molta.machine.MachineFluidInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.entity.LiftCabinEntity;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.SteamLiftControllerBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Steam lift controller (1x1x1): owns the lift's steam tank, scans the
 * vertical rail column in its own x/z column and manages the single cabin.
 */
public class SteamLiftControllerBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<SteamLiftControllerBlock> CODEC = simpleCodec(SteamLiftControllerBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(0, 0, 0, 0, 0, 0);

    public SteamLiftControllerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<SteamLiftControllerBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("steam_lift_controller", state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // The cabin spawns inside this cell and travels up the rail column
        // (rails have no collision), so it must pass through the model
        // boxes instead of catching on them. Everyone else collides with
        // the geo shape as usual.
        if (context instanceof EntityCollisionContext entityContext
                && entityContext.getEntity() instanceof LiftCabinEntity) {
            return Shapes.empty();
        }
        return getShape(state, level, pos, context);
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
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public net.minecraft.world.InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide()) {
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        Direction next = state.getValue(FACING).getClockWise();
        level.setBlock(pos, state.setValue(FACING, next), Block.UPDATE_ALL);
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !newState.is(state.getBlock())) {
            if (level.getBlockEntity(pos) instanceof SteamLiftControllerBlockEntity controller) {
                controller.removeOwnedCabin();
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamLiftControllerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.STEAM_LIFT_CONTROLLER.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SteamLiftControllerBlockEntity) be).serverTick();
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
