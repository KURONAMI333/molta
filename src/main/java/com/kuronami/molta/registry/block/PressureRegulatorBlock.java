package com.kuronami.molta.registry.block;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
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

public class PressureRegulatorBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<PressureRegulatorBlock> CODEC = simpleCodec(PressureRegulatorBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public PressureRegulatorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<PressureRegulatorBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.blockModelShape("pressure_regulator",
                (int) state.getValue(FACING).toYRot());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, CopperValveBlock.resolveInlineHorizontalFacing(ctx));
    }

    private void cycle(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof PressureRegulatorBlockEntity regulator) {
            double bar = regulator.cycleDetent();
            float pitch = 0.90F + regulator.getDetentIndex() * 0.05F;
            MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.40F, pitch);
        }
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!level.isClientSide()) {
            Player player = ctx.getPlayer();
            if (player != null && player.isShiftKeyDown()) {
                BlockState state = level.getBlockState(pos);
                level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()),
                        Block.UPDATE_ALL);
                MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.40F, 0.88F);
            } else {
                cycle(level, pos);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            cycle(level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PressureRegulatorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.PRESSURE_REGULATOR.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((PressureRegulatorBlockEntity) be).serverTick();
    }
}
