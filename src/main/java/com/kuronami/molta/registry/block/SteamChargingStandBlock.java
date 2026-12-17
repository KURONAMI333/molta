package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Steam charging stand (1x2x1): the bottom cell is the controller and the cell
 * above is a {@link MachinePartBlock} proxy. Right-click with a backtank to
 * dock it, right-click with an empty hand to take it back. While docked (or
 * while a player wearing a backtank stands beside it) steam flows in at 200 mB/tick.
 */
public class SteamChargingStandBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<SteamChargingStandBlock> CODEC = simpleCodec(SteamChargingStandBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /** 1x2x1 footprint: controller plus the proxy cell directly above. */
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(0, 0, 0, 1, 0, 0);

    public SteamChargingStandBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<SteamChargingStandBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("steam_charging_stand", state.getValue(FACING));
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

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        if (!FOOTPRINT.canPlace(ctx.getLevel(), ctx.getClickedPos(), facing, ctx)) {
            MachinePlacementSupport.notifyBlocked(ctx.getLevel(), ctx.getPlayer());
            return null;
        }
        return this.defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        Direction facing = state.getValue(FACING);
        if (!FOOTPRINT.placeParts(level, pos, facing, ModBlocks.MACHINE_PART.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            MachinePlacementSupport.notifyBlocked(level, placer instanceof Player player ? player : null);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        InteractionResult result = interactDock(level, pos, player, hand);
        if (result == InteractionResult.SUCCESS) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        return interactDock(level, pos, player, InteractionHand.MAIN_HAND);
    }

    /**
     * Shared docking/retrieval for the controller and the upper proxy cell:
     * a held backtank (or overpressure chestplate, which extends it) docks into
     * an empty stand, and an empty hand takes a docked one back.
     */
    public InteractionResult interactDock(Level level, BlockPos masterPos, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(masterPos) instanceof SteamChargingStandBlockEntity stand)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof SteamBacktankItem && !stand.hasDocked()) {
            ItemStack docked = held.copyWithCount(1);
            held.shrink(1);
            stand.setDocked(docked);
            return InteractionResult.SUCCESS;
        }
        if (held.isEmpty() && stand.hasDocked()) {
            ItemStack docked = stand.getDocked().copy();
            stand.setDocked(ItemStack.EMPTY);
            if (!player.getInventory().add(docked)) {
                player.drop(docked, false);
            }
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
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Direction oldFacing = state.getValue(FACING);
        Direction newFacing = oldFacing.getClockWise();
        BlockState rotated = state.setValue(FACING, newFacing);
        boolean ok = FOOTPRINT.tryRotate(level, pos, oldFacing, rotated, newFacing, ModBlocks.MACHINE_PART.get());
        return ok ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            if (!HammerPickupHelper.isSuppressingDrop(pos)
                    && level.getBlockEntity(pos) instanceof SteamChargingStandBlockEntity stand) {
                stand.dropMachineContents(level, pos);
            }
            FOOTPRINT.removeParts(level, pos, state.getValue(FACING), ModBlocks.MACHINE_PART.get());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamChargingStandBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.STEAM_CHARGING_STAND.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SteamChargingStandBlockEntity) be).serverTick();
    }
}
