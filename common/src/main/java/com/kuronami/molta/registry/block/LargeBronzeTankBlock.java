package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineAtmosphere;
import com.kuronami.molta.machine.MachineFluidInteraction;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import com.kuronami.molta.transfer.MoltaFluidHandler;

import javax.annotation.Nullable;

/**
 * Large Bronze Tank controller: the single block a player places to unfold
 * the 3x3x3 fluid monument (controller at the bottom centre, 26
 * {@link MachinePartBlock} proxies around it). The monument stores 256,000 mB
 * of any fluid and exposes the tank at every one of its 27 cells, so pipes can
 * connect to any face of the structure. Every cell is shaped from the real
 * cubes of {@code large_bronze_tank.geo.json}.
 */
public class LargeBronzeTankBlock extends HorizontalDirectionalBlock implements EntityBlock, IWrenchable {
    public static final MapCodec<LargeBronzeTankBlock> CODEC = simpleCodec(LargeBronzeTankBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /** Bottom centre controller plus 26 proxy cells: 3 wide, 3 deep, 3 tall. */
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(-1, 1, 0, 2, -1, 1);

    /** Set by {@link #playerWillDestroy} for creative breaks, consumed in onRemove. */
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public LargeBronzeTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<LargeBronzeTankBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("large_bronze_tank", state.getValue(FACING));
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
            return;
        }
        MoltaSimpleFluidContent saved = stack.get(ModDataComponents.TANK_FLUID.get());
        if (saved != null && !saved.isEmpty()
                && level.getBlockEntity(pos) instanceof LargeBronzeTankBlockEntity tank) {
            tank.getTank().fill(saved.copy(), MoltaFluidHandler.FluidAction.EXECUTE);
        }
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
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.isCreative()) {
            SUPPRESS_NEXT_DROP.set(Boolean.TRUE);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * Breaking any cell destroys the controller, so the whole 256,000 mB
     * contents ride out on the dropped controller item (the loot table is
     * empty) and are restored on placement, exactly like the cast iron tank.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            boolean pickupSuppressed = HammerPickupHelper.isSuppressingDrop(pos);
            boolean suppressed = false;
            try {
                MoltaFluidStack stored = MoltaFluidStack.EMPTY;
                if (level.getBlockEntity(pos) instanceof LargeBronzeTankBlockEntity tank) {
                    stored = tank.getFluid().copy();
                    if (!pickupSuppressed) {
                        tank.dropMachineContents(level, pos);
                    }
                }
                suppressed = pickupSuppressed || Boolean.TRUE.equals(SUPPRESS_NEXT_DROP.get());
                if (!suppressed && !level.isClientSide()) {
                    ItemStack drop = new ItemStack(ModItems.LARGE_BRONZE_TANK.get());
                    if (!stored.isEmpty()) {
                        drop.set(ModDataComponents.TANK_FLUID.get(), MoltaSimpleFluidContent.copyOf(stored));
                    }
                    Block.popResource(level, pos, drop);
                }
            } finally {
                SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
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
        if (level.getBlockEntity(pos) instanceof LargeBronzeTankBlockEntity tank) {
            return tank.comparatorOutput();
        }
        return 0;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean active = level.getBlockEntity(pos) instanceof LargeBronzeTankBlockEntity tank
                && tank.isActive();
        MachineAtmosphere.animateSteamMachine(level, pos, random, active, 2.90);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeBronzeTankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.LARGE_BRONZE_TANK.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((LargeBronzeTankBlockEntity) be).serverTick();
    }
}
