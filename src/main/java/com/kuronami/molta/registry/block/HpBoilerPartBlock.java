package com.kuronami.molta.registry.block;

import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Invisible placeholder substituted for a casing/lead shell cell while the
 * high-pressure boiler monument is formed. Breaking one cell restores every
 * surviving placeholder to its original block and drops the broken cell's
 * original block once (survival only).
 */
public class HpBoilerPartBlock extends Block implements EntityBlock {
    public static final MapCodec<HpBoilerPartBlock> CODEC = simpleCodec(HpBoilerPartBlock::new);

    /**
     * Survival-drop verdict recorded by {@link #playerWillDestroy} per cell:
     * creative breaks (and wrong-tool survival breaks of cells whose original
     * block requires the correct tool) must not spawn a drop in {@code onRemove}.
     * Cells removed without a player (explosions, /setblock, gametests) have no
     * entry and drop by default.
     */
    private static final Map<BlockPos, Boolean> PENDING_DROP_ALLOWED = new ConcurrentHashMap<>();

    public HpBoilerPartBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<HpBoilerPartBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected int getLightBlock(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HpBoilerPartBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof HpBoilerPartBlockEntity part) {
            BlockPos controllerPos = part.controllerPos();
            if (level.isLoaded(controllerPos)
                    && level.getBlockEntity(controllerPos) instanceof HighPressureBoilerBlockEntity boiler) {
                boiler.openMenu(player);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            boolean allowed = !player.isCreative();
            if (allowed && state.requiresCorrectToolForDrops()) {
                allowed = player.getMainHandItem().isCorrectToolForDrops(state);
            }
            PENDING_DROP_ALLOWED.put(pos.immutable(), allowed);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !movedByPiston && !newState.is(state.getBlock())) {
            Boolean dropAllowed = PENDING_DROP_ALLOWED.remove(pos);
            if (level.getBlockEntity(pos) instanceof HpBoilerPartBlockEntity part && !part.isRestoring()) {
                Block original = part.originalBlock();
                // Restore every surviving cell first; this cell is already gone
                // (air or a replacement), so disassemble() skips it.
                BlockPos controllerPos = part.controllerPos();
                if (level.isLoaded(controllerPos)
                        && level.getBlockEntity(controllerPos) instanceof HighPressureBoilerBlockEntity boiler) {
                    boiler.disassembleSkipping(pos);
                }
                boolean allowed = (dropAllowed == null || dropAllowed)
                        && !HammerPickupHelper.isSuppressingDrop(pos);
                if (allowed && original != null && newState.is(net.minecraft.world.level.block.Blocks.AIR)) {
                    ItemStack drop = new ItemStack(original.asItem());
                    if (!drop.isEmpty()) {
                        ItemEntity entity = new ItemEntity(level,
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                        entity.setDefaultPickUpDelay();
                        level.addFreshEntity(entity);
                    }
                }
            } else {
                PENDING_DROP_ALLOWED.remove(pos);
            }
        } else {
            PENDING_DROP_ALLOWED.remove(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
