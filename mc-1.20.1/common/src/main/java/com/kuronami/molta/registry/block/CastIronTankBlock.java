package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.logic.TankMultiblockLogic;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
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
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;

import javax.annotation.Nullable;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * One block of the variable cuboid tank. Placing it restores any fluid saved
 * on the item and tries to merge with connected neighbours; removing it
 * dissolves the old structure and saves the broken block's fluid share on
 * the dropped item (the loot table is empty, so exactly one item drops).
 * The smithing hammer toggles the glass window side.
 */
public class CastIronTankBlock extends Block implements EntityBlock, IWrenchable {
    public static final BooleanProperty WINDOW = BooleanProperty.create("window");
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    /** Set by {@link #playerWillDestroy} for creative breaks, consumed in onRemove. */
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public CastIronTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(WINDOW, true)
                .setValue(TOP, true)
                .setValue(BOTTOM, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WINDOW, TOP, BOTTOM);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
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
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult) {
        ItemStack stack = player.getItemInHand(hand);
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
                if (MoltaTransfer.get().interactWithFluidHandler(player, InteractionHand.MAIN_HAND, level, pos,
                        hitResult.getDirection())) {
                    return InteractionResult.SUCCESS;
                }
                return InteractionResult.PASS;
            }
            if (!player.mayUseItemAt(cursor, Direction.UP, stack)
                    || !level.isUnobstructed(this.defaultBlockState(), cursor, CollisionContext.of(player))) {
                return InteractionResult.FAIL;
            }
            MoltaFluidStack carried = MoltaFluidStack.EMPTY;
            MoltaSimpleFluidContent savedFluid = MoltaItemData.getTankFluidContent(stack);
            if (savedFluid != null && !savedFluid.isEmpty()) {
                carried = savedFluid.copy();
            }
            if (BlockItem.getBlockEntityData(stack) != null) {
                MoltaFluidStack fromData = fluidFromBlockEntityData(stack);
                if (fromData == null) {
                    return InteractionResult.FAIL;
                }
                if (!fromData.isEmpty()) {
                    if (!carried.isEmpty() && !carried.isFluidEqual(fromData)) {
                        return InteractionResult.FAIL;
                    }
                    if (carried.isEmpty()) {
                        carried = fromData.copy();
                    } else {
                        carried.setAmount(carried.getAmount() + fromData.getAmount());
                    }
                }
            }
            if (!carried.isEmpty()
                    && level.getBlockEntity(pos) instanceof CastIronTankBlockEntity existing) {
                var controllerPos = existing.getControllerPos();
                if (level.getBlockEntity(controllerPos) instanceof CastIronTankBlockEntity controller) {
                    MoltaFluidStack current = controller.getCombinedFluid();
                    if (!current.isEmpty() && !current.isFluidEqual(carried)) {
                        return InteractionResult.FAIL;
                    }
                    if (current.getAmount() + carried.getAmount()
                            > controller.getCapacityMb() + TankMultiblockLogic.PER_BLOCK_MB) {
                        return InteractionResult.FAIL;
                    }
                }
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            level.setBlock(cursor, this.defaultBlockState(), Block.UPDATE_ALL);
            if (!carried.isEmpty()
                    && level.getBlockEntity(cursor) instanceof CastIronTankBlockEntity tank) {
                var controllerPos = tank.getControllerPos();
                if (level.getBlockEntity(controllerPos) instanceof CastIronTankBlockEntity controller) {
                    MoltaFluidStack current = controller.getCombinedFluid();
                    MoltaFluidStack add = carried.copy();
                    if (current.isEmpty()) {
                        controller.getFluidHandler().fill(add,
                                MoltaFluidHandler.FluidAction.EXECUTE);
                    } else if (current.isFluidEqual(add)) {
                        add.setAmount(Math.min(add.getAmount(),
                                controller.getCapacityMb() - current.getAmount()));
                        if (add.getAmount() > 0) {
                            controller.getFluidHandler().fill(add,
                                    MoltaFluidHandler.FluidAction.EXECUTE);
                        }
                    }
                }
            }
            CastIronTankBlockEntity.tryMergeAt(level, cursor);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, cursor,
                    this.defaultBlockState().getSoundType().getPlaceSound(),
                    SoundSource.BLOCKS, 0.5F, 1.0F);
            return InteractionResult.CONSUME;
        }
        if (MoltaTransfer.get().interactWithFluidHandler(player, hand, level, pos, hitResult.getDirection())) {
            return InteractionResult.SUCCESS;
        }
        if (MoltaTransfer.get().interactWithFluidHandler(player, InteractionHand.MAIN_HAND, level, pos,
                hitResult.getDirection())) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * Reads the fluid stored in a tank item's block-entity data. Returns
     * {@link FluidStack#EMPTY} when no block-entity data is present, and
     * {@code null} when the tag exists but its fluid cannot be read safely.
     */
    @Nullable
    private static MoltaFluidStack fluidFromBlockEntityData(ItemStack stack) {
        CompoundTag tag = BlockItem.getBlockEntityData(stack);
        if (tag == null) {
            return MoltaFluidStack.EMPTY;
        }
        MoltaFluidStack main = parseFluidTag(tag, "Fluid");
        MoltaFluidStack overflow = parseFluidTag(tag, "Overflow");
        if (main == null || overflow == null) {
            return null;
        }
        if (main.isEmpty()) {
            return overflow.isEmpty() ? MoltaFluidStack.EMPTY : overflow;
        }
        if (overflow.isEmpty()) {
            return main;
        }
        if (!main.isFluidEqual(overflow)) {
            return null;
        }
        return main.copyWithAmount(main.getAmount() + overflow.getAmount());
    }

    @Nullable
    private static MoltaFluidStack parseFluidTag(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return MoltaFluidStack.EMPTY;
        }
        if (!(tag.get(key) instanceof CompoundTag fluidTag)) {
            return null;
        }
        return MoltaFluidStack.parseOptional(fluidTag);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        MoltaSimpleFluidContent saved = MoltaItemData.getTankFluidContent(stack);
        if (saved != null && !saved.isEmpty() && level.getBlockEntity(pos) instanceof CastIronTankBlockEntity tank) {
            // onPlace may already have merged this block; then the fluid
            // belongs to the resolved controller.
            var controllerPos = tank.getControllerPos();
            if (level.getBlockEntity(controllerPos) instanceof CastIronTankBlockEntity controller) {
                MoltaFluidStack current = controller.getCombinedFluid();
                MoltaFluidStack add = saved.copy();
                if (current.isEmpty()) {
                    controller.getFluidHandler().fill(add, MoltaFluidHandler.FluidAction.EXECUTE);
                } else if (current.isFluidEqual(add)) {
                    add.setAmount(Math.min(add.getAmount(),
                            controller.getCapacityMb() - current.getAmount()));
                    if (add.getAmount() > 0) {
                        controller.getFluidHandler().fill(add, MoltaFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        }
        CastIronTankBlockEntity.tryMergeAt(level, pos);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !movedByPiston && !oldState.is(this)) {
            serverLevel.scheduleTick(pos, this, 1);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (level.getBlockState(pos).is(this)) {
            CastIronTankBlockEntity.tryMergeAt(level, pos);
        }
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.isCreative()) {
            SUPPRESS_NEXT_DROP.set(Boolean.TRUE);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide() && !isMoving && state.is(this) && !newState.is(state.getBlock())) {
            boolean pickupSuppressed = HammerPickupHelper.isSuppressingDrop(pos);
            boolean suppressed = false;
            try {
                MoltaFluidStack brokenShare = pickupSuppressed
                        ? MoltaFluidStack.EMPTY
                        : CastIronTankBlockEntity.dissolveOnBreak(level, pos);
                suppressed = pickupSuppressed || Boolean.TRUE.equals(SUPPRESS_NEXT_DROP.get());
                if (!suppressed) {
                    ItemStack drop = new ItemStack(ModItems.CAST_IRON_TANK.get());
                    if (!brokenShare.isEmpty()) {
                        MoltaItemData.setTankFluidContent(drop, MoltaSimpleFluidContent.copyOf(brokenShare));
                    }
                    Block.popResource(level, pos, drop);
                }
            } finally {
                SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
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
