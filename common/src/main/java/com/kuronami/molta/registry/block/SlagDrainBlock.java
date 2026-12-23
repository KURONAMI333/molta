package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.blockentity.SlagDrainBlockEntity;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import javax.annotation.Nullable;

/**
 * Slag Drain (1x1x1): safe overflow disposal grate for both items and fluids.
 * Defaults to disarmed ({@code ARMED = false}) to prevent accidental deletion;
 * strike with a Smithing Hammer to toggle, or power with redstone to arm temporarily.
 */
public class SlagDrainBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<SlagDrainBlock> CODEC = simpleCodec(SlagDrainBlock::new);
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");

    public SlagDrainBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ARMED, false));
    }

    @Override
    public MapCodec<SlagDrainBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ARMED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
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
        boolean nextArmed = !state.getValue(ARMED);
        level.setBlock(pos, state.setValue(ARMED, nextArmed), Block.UPDATE_ALL);
        MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.55F, nextArmed ? 1.25F : 0.80F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    nextArmed ? ModParticles.FORGE_SPARK.get() : ModParticles.STEAM_WISP.get(),
                    pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                    6, 0.25, 0.08, 0.25, 0.03);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SlagDrainBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.SLAG_DRAIN.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SlagDrainBlockEntity) be).serverTick();
    }
}
