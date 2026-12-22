package com.kuronami.molta.registry.block;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

import javax.annotation.Nullable;

/**
 * Safety relief valve: hammer or bare-hand use cycles the vent threshold
 * (AUTO / 6.0 BAR / 4.5 BAR); shift-hammer rotates the facing. The block
 * entity vents adjacent steam segments above the threshold.
 */
public class SafetyReliefValveBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<SafetyReliefValveBlock> CODEC = simpleCodec(SafetyReliefValveBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public SafetyReliefValveBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<SafetyReliefValveBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("safety_relief_valve", state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    private void cycle(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SafetyReliefValveBlockEntity valve) {
            int index = valve.cycleDetent();
            float pitch = 0.90F + index * 0.05F;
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
        return new SafetyReliefValveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.SAFETY_RELIEF_VALVE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SafetyReliefValveBlockEntity) be).serverTick();
    }
}
