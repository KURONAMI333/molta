package com.kuronami.molta.registry.block;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.CastIronVaultBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * One block of the variable cuboid vault (1x1x1 to 3x3x9, 20 slots per
 * block). Placing it merges with connected neighbours; removing it
 * dissolves the old structure and drops any items that no longer fit
 * (the loot table is empty, so drops are spawned here).
 */
public class CastIronVaultBlock extends Block implements EntityBlock {
    public static final MapCodec<CastIronVaultBlock> CODEC = simpleCodec(CastIronVaultBlock::new);

    /** Set by {@link #playerWillDestroy} for creative breaks, consumed in onRemove. */
    private static final ThreadLocal<Boolean> SUPPRESS_NEXT_DROP = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public CastIronVaultBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<CastIronVaultBlock> codec() {
        return CODEC;
    }

    @Override
    public VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return Shapes.block();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CastIronVaultBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.CAST_IRON_VAULT.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((CastIronVaultBlockEntity) be).serverTick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            CastIronVaultBlockEntity.tryMergeAt(level, pos);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !movedByPiston) {
            serverLevel.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (level.getBlockState(pos).is(this)) {
            CastIronVaultBlockEntity.tryMergeAt(level, pos);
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
            List<ItemStack> excess = CastIronVaultBlockEntity.dissolveOnBreak(level, pos);
            boolean suppressed = Boolean.TRUE.equals(SUPPRESS_NEXT_DROP.get());
            SUPPRESS_NEXT_DROP.set(Boolean.FALSE);
            if (!suppressed) {
                for (ItemStack stack : excess) {
                    if (!stack.isEmpty()) {
                        Block.popResource(level, pos, stack.copy());
                    }
                }
                // One vault item per broken block (contents drop separately above).
                Block.popResource(level, pos, new ItemStack(ModItems.CAST_IRON_VAULT.get()));
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CastIronVaultBlockEntity vault) {
            int total = vault.getTotalSlots();
            if (total <= 0) {
                return 0;
            }
            double ratio = (double) vault.getUsedSlots() / (double) total;
            return Math.max(0, Math.min(15, (int) Math.round(ratio * 15.0)));
        }
        return 0;
    }
}
