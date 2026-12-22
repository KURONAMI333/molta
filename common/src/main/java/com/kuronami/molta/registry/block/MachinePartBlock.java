package com.kuronami.molta.registry.block;

import com.kuronami.molta.item.DroneRouteCardItem;
import com.kuronami.molta.machine.MachineFluidInteraction;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Shared proxy block for multi-cell machines. Carries the world offset from
 * its controller in the {@link MachineFootprint} offset properties, forwards
 * right-clicks and fluid capability queries to the controller, and destroys
 * the whole machine when broken.
 */
public class MachinePartBlock extends Block {
    public static final MapCodec<MachinePartBlock> CODEC = simpleCodec(MachinePartBlock::new);

    public MachinePartBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(MachineFootprint.OFFSET_X, MachineFootprint.HORIZONTAL_BIAS)
                .setValue(MachineFootprint.OFFSET_Y, 0)
                .setValue(MachineFootprint.OFFSET_Z, MachineFootprint.HORIZONTAL_BIAS));
    }

    @Override
    public MapCodec<MachinePartBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return proxyShape(state, level, pos);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return proxyShape(state, level, pos);
    }

    private static VoxelShape proxyShape(BlockState state, BlockGetter level, BlockPos pos) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        BlockState masterState = level.getBlockState(masterPos);
        if (!masterState.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return Shapes.block();
        }
        var masterKey = BuiltInRegistries.BLOCK.getKey(masterState.getBlock());
        if (masterKey == null) {
            return Shapes.block();
        }
        Direction facing = masterState.getValue(HorizontalDirectionalBlock.FACING);
        String machineId = masterKey.getPath();
        Vec3i worldOff = worldOffset(state);
        Direction rightDir = facing.getClockWise();
        Direction backDir = facing.getOpposite();
        int right = worldOff.getX() * rightDir.getStepX() + worldOff.getZ() * rightDir.getStepZ();
        int up = worldOff.getY();
        int back = worldOff.getX() * backDir.getStepX() + worldOff.getZ() * backDir.getStepZ();
        VoxelShape shape = GeoVoxelShapeLoader.geoCellShape(machineId, facing, right, up, back);
        // Hollow model interiors (the large tank's sealed middle cell) have no
        // boxes of their own; keep every proxy cell solid so players cannot
        // walk into the machine.
        return shape.isEmpty() ? Shapes.block() : shape;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MachineFootprint.OFFSET_X, MachineFootprint.OFFSET_Y, MachineFootprint.OFFSET_Z);
    }

    /** Decoded world offset (dx, dy, dz) from the controller. */
    public static Vec3i worldOffset(BlockState state) {
        return new Vec3i(
                state.getValue(MachineFootprint.OFFSET_X) - MachineFootprint.HORIZONTAL_BIAS,
                state.getValue(MachineFootprint.OFFSET_Y),
                state.getValue(MachineFootprint.OFFSET_Z) - MachineFootprint.HORIZONTAL_BIAS);
    }

    private static BlockState withWorldOffset(BlockState state, Vec3i offset) {
        return state
                .setValue(MachineFootprint.OFFSET_X, offset.getX() + MachineFootprint.HORIZONTAL_BIAS)
                .setValue(MachineFootprint.OFFSET_Y, offset.getY())
                .setValue(MachineFootprint.OFFSET_Z, offset.getZ() + MachineFootprint.HORIZONTAL_BIAS);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Vec3i o = worldOffset(state);
        int x = o.getX();
        int z = o.getZ();
        Vec3i rotated = switch (rotation) {
            case NONE -> o;
            case CLOCKWISE_90 -> new Vec3i(-z, o.getY(), x);
            case CLOCKWISE_180 -> new Vec3i(-x, o.getY(), -z);
            case COUNTERCLOCKWISE_90 -> new Vec3i(z, o.getY(), -x);
        };
        return withWorldOffset(state, rotated);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Vec3i o = worldOffset(state);
        Vec3i mirrored = switch (mirror) {
            case NONE -> o;
            case LEFT_RIGHT -> new Vec3i(-o.getX(), o.getY(), o.getZ());
            case FRONT_BACK -> new Vec3i(o.getX(), o.getY(), -o.getZ());
        };
        return withWorldOffset(state, mirrored);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return InteractionResult.PASS;
        }
        if (level.getBlockState(masterPos).getBlock() instanceof SteamChargingStandBlock stand) {
            return stand.interactDock(level, masterPos, player, InteractionHand.MAIN_HAND);
        }
        if (level.getBlockEntity(masterPos) instanceof IMoltaMachine machine) {
            machine.openMenu(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            BlockPos masterPos = MachineFootprint.masterPos(pos, state);
            if (level.isLoaded(masterPos)
                    && level.getBlockEntity(masterPos) instanceof IMoltaMachine) {
                level.destroyBlock(masterPos, true);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }
        BlockState masterState = level.getBlockState(masterPos);
        Block masterBlock = masterState.getBlock();
        if (masterBlock instanceof SteamChargingStandBlock stand) {
            InteractionResult dock = stand.interactDock(level, masterPos, player, hand);
            if (dock == InteractionResult.SUCCESS) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        if (masterBlock instanceof SteamDronePortBlock) {
            if (stack.getItem() instanceof DroneRouteCardItem) {
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            }
            if (level.getBlockEntity(masterPos) instanceof SteamDronePortBlockEntity port) {
                if (MoltaTransfer.get().hasFluidHandler(stack.copyWithCount(1))) {
                    boolean handled = MoltaTransfer.get().interactWithFluidHandler(player, hand, port.bucketFluidHandler());
                    if (handled) {
                        port.setChanged();
                        if (!level.isClientSide) {
                            level.sendBlockUpdated(masterPos, masterState, masterState, 3);
                        }
                        return ItemInteractionResult.sidedSuccess(level.isClientSide());
                    }
                }
                port.openMenu(player);
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        if (MachineFluidInteraction.tryInteract(stack, level, masterPos, player, hand, null)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (masterBlock instanceof QuenchingBathBlock) {
            ItemInteractionResult tempered = QuenchingBathBlock.tryTemperInteraction(stack, level, masterPos, player);
            if (tempered != null) {
                return tempered;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
