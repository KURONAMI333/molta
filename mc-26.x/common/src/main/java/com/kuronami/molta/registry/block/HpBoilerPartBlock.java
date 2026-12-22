package com.kuronami.molta.registry.block;

import net.minecraft.server.level.ServerLevel;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * Invisible placeholder substituted for a casing/lead shell cell while the
 * high-pressure boiler monument is formed. Breaking one cell restores every
 * surviving placeholder to its original block and drops the broken cell's
 * original block once (survival only).
 */
public class HpBoilerPartBlock extends Block implements EntityBlock {

    public HpBoilerPartBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected int getLightDampening(BlockState state) {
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
        if (!level.isClientSide()) {
            boolean allowed = !player.isCreative();
            if (allowed && state.requiresCorrectToolForDrops()) {
                allowed = player.getMainHandItem().isCorrectToolForDrops(state);
            }
            HpBoilerPartBlockEntity.putPendingDrop(pos.immutable(), allowed);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        HpBoilerPartBlockEntity.discardPendingDrop(pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
