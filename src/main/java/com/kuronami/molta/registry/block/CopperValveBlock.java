package com.kuronami.molta.registry.block;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public class CopperValveBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<CopperValveBlock> CODEC = simpleCodec(CopperValveBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    public CopperValveBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(OPEN, true));
    }

    @Override
    public MapCodec<CopperValveBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int yRot = (int) state.getValue(FACING).toYRot();
        return GeoVoxelShapeLoader.blockModelShape(state.getValue(OPEN) ? "copper_valve_open" : "copper_valve_closed", yRot);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, resolveInlineHorizontalFacing(ctx));
    }

    /**
     * Picks the horizontal facing that aligns an inline pipe fitting (valve,
     * regulator, gauge) with adjacent pipes or fluid blocks automatically:
     * 1) If clicked horizontally against a pipe/fluid block, align along that axis
     *    (facing away from the clicked upstream block so regulators flow outward).
     * 2) Otherwise scan East/West vs North/South neighbours and snap to whichever
     *    axis already has fluid/pipe connections.
     * 3) Fall back to facing the player.
     */
    static Direction resolveInlineHorizontalFacing(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction clicked = ctx.getClickedFace();
        if (clicked.getAxis().isHorizontal()
                && isFluidLineNeighbour(level, pos.relative(clicked.getOpposite()), clicked)) {
            return clicked;
        }
        boolean east = isFluidLineNeighbour(level, pos.east(), Direction.WEST);
        boolean west = isFluidLineNeighbour(level, pos.west(), Direction.EAST);
        boolean north = isFluidLineNeighbour(level, pos.north(), Direction.SOUTH);
        boolean south = isFluidLineNeighbour(level, pos.south(), Direction.NORTH);
        int ewCount = (east ? 1 : 0) + (west ? 1 : 0);
        int nsCount = (north ? 1 : 0) + (south ? 1 : 0);
        Direction playerDir = ctx.getHorizontalDirection();
        if (ewCount > nsCount) {
            if (west && !east) {
                return Direction.EAST;
            }
            if (east && !west) {
                return Direction.WEST;
            }
            return playerDir.getAxis() == Direction.Axis.X ? playerDir : Direction.EAST;
        }
        if (nsCount > ewCount) {
            if (north && !south) {
                return Direction.SOUTH;
            }
            if (south && !north) {
                return Direction.NORTH;
            }
            return playerDir.getAxis() == Direction.Axis.Z ? playerDir : Direction.SOUTH;
        }
        return playerDir.getOpposite();
    }

    private static boolean isFluidLineNeighbour(Level level, BlockPos neighbourPos, Direction faceTowardValve) {
        BlockState state = level.getBlockState(neighbourPos);
        Block block = state.getBlock();
        if (block instanceof AbstractPipeBlock
                || block instanceof CopperValveBlock
                || block instanceof PressureRegulatorBlock
                || block instanceof PressureGaugeBlock) {
            return true;
        }
        return level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                neighbourPos, faceTowardValve) != null;
    }

    private void toggle(Level level, BlockPos pos, BlockState state) {
        boolean open = state.getValue(OPEN);
        level.setBlock(pos, state.setValue(OPEN, !open), Block.UPDATE_ALL);
        MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.40F, 1.0F);
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            SteamNetworkManager.get(serverLevel).markTopologyChanged(serverLevel, pos);
        }
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!level.isClientSide()) {
            Player player = ctx.getPlayer();
            BlockState state = level.getBlockState(pos);
            if (player != null && player.isShiftKeyDown()) {
                level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), Block.UPDATE_ALL);
                MoltaSoundCues.playValveTurn(level, pos, SoundSource.BLOCKS, 0.40F, 0.88F);
                if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    SteamNetworkManager.get(serverLevel).markTopologyChanged(serverLevel, pos);
                }
            } else {
                toggle(level, pos, state);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            toggle(level, pos, state);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CopperValveBlockEntity valve) {
            valve.onRedstoneChanged(level.hasNeighborSignal(pos));
        }
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CopperValveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return null;
    }
}
