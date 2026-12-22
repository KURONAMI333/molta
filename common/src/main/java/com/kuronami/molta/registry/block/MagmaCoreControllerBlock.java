package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.MachineAtmosphere;
import com.kuronami.molta.machine.MachineFluidInteraction;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Magma Core controller: the single block a player places to unfold the
 * 3x3x3 crust-melting monument (controller at the bottom centre, 26
 * {@link MachinePartBlock} proxies around it). Every cell is shaped from the
 * real cubes of {@code magma_core_controller.geo.json}, so the collision box
 * matches the visible monument.
 */
public class MagmaCoreControllerBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<MagmaCoreControllerBlock> CODEC =
            simpleCodec(MagmaCoreControllerBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** Bottom centre controller plus 26 proxy cells: 3 wide, 3 deep, 3 tall. */
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(-1, 1, 0, 2, -1, 1);

    public MagmaCoreControllerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    public MapCodec<MagmaCoreControllerBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("magma_core_controller", state.getValue(FACING));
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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof MagmaCoreBlockEntity core) {
            core.openMenu(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MachineFluidInteraction.tryInteract(stack, level, pos, player, hand, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return InteractionResult.PASS;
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
                    && level.getBlockEntity(pos) instanceof MagmaCoreBlockEntity core) {
                core.dropMachineContents(level, pos);
            }
            FOOTPRINT.removeParts(level, pos, state.getValue(FACING), ModBlocks.MACHINE_PART.get());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof MagmaCoreBlockEntity core) {
            return MagmaCoreThermalLogic.comparatorOutput(core.getTemperatureK());
        }
        return 0;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean active = level.getBlockEntity(pos) instanceof MagmaCoreBlockEntity core && core.isActive();
        MachineAtmosphere.animateSteamMachine(level, pos, random, active, 2.90);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MagmaCoreBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.MAGMA_CORE_CONTROLLER.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((MagmaCoreBlockEntity) be).serverTick();
    }
}
