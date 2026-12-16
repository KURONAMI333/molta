package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.logic.TankMultiblockLogic;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import javax.annotation.Nullable;

/**
 * One block of the variable cuboid tank. Placing it restores any fluid saved
 * on the item and tries to merge with connected neighbours; removing it
 * dissolves the old structure and saves the broken block's fluid share on
 * the dropped item (the loot table is empty, so exactly one item drops).
 * The smithing hammer toggles the glass window side.
 */
public class CastIronTankBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<CastIronTankBlock> CODEC = simpleCodec(CastIronTankBlock::new);
    public static final BooleanProperty WINDOW = BooleanProperty.create("window");
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    /** Outer wall present on each horizontal side (false when the neighbour is another tank cell). */
    public static final BooleanProperty WALL_NORTH = BooleanProperty.create("wall_north");
    public static final BooleanProperty WALL_EAST = BooleanProperty.create("wall_east");
    public static final BooleanProperty WALL_SOUTH = BooleanProperty.create("wall_south");
    public static final BooleanProperty WALL_WEST = BooleanProperty.create("wall_west");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    /** Set by {@link #playerWillDestroy} for creative breaks, consumed in onRemove. */
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /** Guards the isolated-stub collapse in {@link #onRemove} against re-entry. */
    private static final ThreadLocal<Boolean> COLLAPSING_STUB = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public CastIronTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(WINDOW, true)
                .setValue(TOP, true)
                .setValue(BOTTOM, true)
                .setValue(WALL_NORTH, true)
                .setValue(WALL_EAST, true)
                .setValue(WALL_SOUTH, true)
                .setValue(WALL_WEST, true));
    }

    @Override
    public MapCodec<CastIronTankBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WINDOW, TOP, BOTTOM, WALL_NORTH, WALL_EAST, WALL_SOUTH, WALL_WEST);
    }

    /** Wall property of one horizontal side. */
    public static BooleanProperty wallProperty(Direction dir) {
        return switch (dir) {
            case NORTH -> WALL_NORTH;
            case EAST -> WALL_EAST;
            case SOUTH -> WALL_SOUTH;
            case WEST -> WALL_WEST;
            default -> throw new IllegalArgumentException("not horizontal: " + dir);
        };
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!ctx.getLevel().getBlockState(ctx.getClickedPos().below()).is(this)
                && !ctx.getLevel().getBlockState(ctx.getClickedPos().above()).canBeReplaced()) {
            return null;
        }
        return this.defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CastIronTankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.CAST_IRON_TANK.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((CastIronTankBlockEntity) be).serverTick();
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!level.isClientSide()) {
            BlockPos pos = ctx.getClickedPos();
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, state.setValue(WINDOW, !state.getValue(WINDOW)), Block.UPDATE_ALL);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!player.isShiftKeyDown() && stack.is(ModItems.CAST_IRON_TANK.get())) {
            BlockPos bottom = pos;
            while (level.getBlockState(bottom.below()).is(this)) {
                bottom = bottom.below();
            }
            int height = 0;
            BlockPos cursor = bottom;
            while (level.getBlockState(cursor).is(this)) {
                height++;
                cursor = cursor.above();
            }
            if (height >= TankMultiblockLogic.MAX_HEIGHT || !level.isInWorldBounds(cursor)
                    || !level.getBlockState(cursor).canBeReplaced()) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!player.mayUseItemAt(cursor, Direction.UP, stack)
                    || !level.isUnobstructed(this.defaultBlockState(), cursor, CollisionContext.of(player))) {
                return ItemInteractionResult.FAIL;
            }
            SimpleFluidContent savedFluid = stack.get(ModDataComponents.TANK_FLUID.get());
            if (savedFluid != null && !savedFluid.isEmpty()
                    && level.getBlockEntity(pos) instanceof CastIronTankBlockEntity existing) {
                var controllerPos = existing.getControllerPos();
                if (level.getBlockEntity(controllerPos) instanceof CastIronTankBlockEntity controller) {
                    FluidStack current = controller.getCombinedFluid();
                    FluidStack savedStack = savedFluid.copy();
                    if (!current.isEmpty() && !current.isFluidEqual(savedStack)) {
                        return ItemInteractionResult.FAIL;
                    }
                    if (current.getAmount() + savedStack.getAmount()
                            > controller.getCapacityMb() + TankMultiblockLogic.PER_BLOCK_MB) {
                        return ItemInteractionResult.FAIL;
                    }
                }
            }
            if (level.isClientSide()) {
                return ItemInteractionResult.SUCCESS;
            }
            level.setBlock(cursor, this.defaultBlockState(), Block.UPDATE_ALL);
            SimpleFluidContent saved = stack.get(ModDataComponents.TANK_FLUID.get());
            if (saved != null && !saved.isEmpty()
                    && level.getBlockEntity(cursor) instanceof CastIronTankBlockEntity tank) {
                var controllerPos = tank.getControllerPos();
                if (level.getBlockEntity(controllerPos) instanceof CastIronTankBlockEntity controller) {
                    FluidStack current = controller.getCombinedFluid();
                    FluidStack add = saved.copy();
                    if (current.isEmpty()) {
                        controller.getFluidHandler().fill(add,
                                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    } else if (current.isFluidEqual(add)) {
                        add.setAmount(Math.min(add.getAmount(),
                                controller.getCapacityMb() - current.getAmount()));
                        if (add.getAmount() > 0) {
                            controller.getFluidHandler().fill(add,
                                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        }
                    }
                }
            }
            CastIronTankBlockEntity.tryMergeAt(level, cursor);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, cursor,
                    this.defaultBlockState().getSoundType(level, cursor, player).getPlaceSound(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
            return ItemInteractionResult.CONSUME;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hitResult.getDirection())) {
            return ItemInteractionResult.SUCCESS;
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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        SimpleFluidContent saved = stack.get(ModDataComponents.TANK_FLUID.get());
        if (saved != null && !saved.isEmpty() && level.getBlockEntity(pos) instanceof CastIronTankBlockEntity tank) {
            // onPlace may already have merged this block; then the fluid
            // belongs to the resolved controller.
            var controllerPos = tank.getControllerPos();
            if (level.getBlockEntity(controllerPos) instanceof CastIronTankBlockEntity controller) {
                FluidStack current = controller.getCombinedFluid();
                FluidStack add = saved.copy();
                if (current.isEmpty()) {
                    controller.getFluidHandler().fill(add, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                } else if (current.isFluidEqual(add)) {
                    add.setAmount(Math.min(add.getAmount(),
                            controller.getCapacityMb() - current.getAmount()));
                    if (add.getAmount() > 0) {
                        controller.getFluidHandler().fill(add, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        } else if (placer instanceof Player player && !level.getBlockState(pos.below()).is(this)) {
            // Default 1x2 placement on non-tank ground: auto-stack a second segment when space
            // and item count allow (extending above an existing tank adds +1 segment -> 1x3, 1x4...).
            BlockPos above = pos.above();
            boolean creative = player.getAbilities().instabuild;
            if (level.getBlockState(above).canBeReplaced() && (creative || stack.getCount() >= 2)) {
                level.setBlock(above, this.defaultBlockState(), Block.UPDATE_ALL);
                if (!creative) {
                    stack.shrink(1);
                }
                CastIronTankBlockEntity.tryMergeAt(level, above);
                return;
            }
        }
        CastIronTankBlockEntity.tryMergeAt(level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !movedByPiston && !oldState.is(this)) {
            serverLevel.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (level.getBlockState(pos).is(this)) {
            if (!CastIronTankBlockEntity.tryMergeAt(level, pos)) {
                CastIronTankBlockEntity.refreshWallStates(level, pos);
            }
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.isCreative()) {
            SUPPRESS_NEXT_DROP.set(Boolean.TRUE);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide() && !isMoving && state.is(this) && !newState.is(state.getBlock())) {
            boolean suppressed = false;
            try {
                FluidStack brokenShare = CastIronTankBlockEntity.dissolveOnBreak(level, pos);
                suppressed = Boolean.TRUE.equals(SUPPRESS_NEXT_DROP.get());
                if (!suppressed) {
                    ItemStack drop = new ItemStack(ModItems.CAST_IRON_TANK.get());
                    if (!brokenShare.isEmpty()) {
                        drop.set(ModDataComponents.TANK_FLUID.get(), SimpleFluidContent.copyOf(brokenShare));
                    }
                    Block.popResource(level, pos, drop);
                }
                if (!Boolean.TRUE.equals(COLLAPSING_STUB.get())) {
                    java.util.List<BlockPos> stubs = new java.util.ArrayList<>();
                    for (BlockPos neighbor : new BlockPos[] {pos.above(), pos.below()}) {
                        if (level.getBlockState(neighbor).is(this)
                                && !level.getBlockState(neighbor.above()).is(this)
                                && !level.getBlockState(neighbor.below()).is(this)
                                && isHorizontallyIsolated(level, neighbor)) {
                            stubs.add(neighbor.immutable());
                        }
                    }
                    if (!stubs.isEmpty()) {
                        COLLAPSING_STUB.set(Boolean.TRUE);
                        try {
                            for (BlockPos stub : stubs) {
                                if (!level.getBlockState(stub).is(this)) {
                                    continue;
                                }
                                if (suppressed) {
                                    SUPPRESS_NEXT_DROP.set(Boolean.TRUE);
                                }
                                level.removeBlock(stub, false);
                            }
                        } finally {
                            COLLAPSING_STUB.set(Boolean.FALSE);
                        }
                    }
                }
            } finally {
                SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
            }
            CastIronTankBlockEntity.refreshWallStates(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** True when no tank block touches {@code pos} on its four horizontal sides. */
    private static boolean isHorizontallyIsolated(Level level, BlockPos pos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(dir)).is(ModBlocks.CAST_IRON_TANK.get())) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CastIronTankBlockEntity tank) {
            int capacity = tank.getCapacityMb();
            if (capacity <= 0) {
                return 0;
            }
            double ratio = (double) tank.getFluidAmountMb() / (double) capacity;
            return Math.max(0, Math.min(15, (int) Math.round(ratio * 15.0)));
        }
        return 0;
    }
}
