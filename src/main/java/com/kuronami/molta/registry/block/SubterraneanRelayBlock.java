package com.kuronami.molta.registry.block;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.logic.RelayMode;
import com.kuronami.molta.machine.GeoVoxelShapeLoader;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import com.kuronami.molta.machine.MachineFluidInteraction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.sounds.SoundSource;

import javax.annotation.Nullable;

/**
 * Subterranean relay controller (2x2x1): the block at local (0,0,0) owns the
 * block entity; the other footprint cells are {@link MachinePartBlock}
 * proxies. Shift-+hammer memorises this relay in the hammer; a plain hammer
 * strike on a second relay pairs the two.
 */
public class SubterraneanRelayBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<SubterraneanRelayBlock> CODEC = simpleCodec(SubterraneanRelayBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final MachineFootprint FOOTPRINT = MachineFootprint.box(0, 1, 0, 1, 0, 0);

    public SubterraneanRelayBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<SubterraneanRelayBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return GeoVoxelShapeLoader.geoControllerShape("subterranean_relay", state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        if (!FOOTPRINT.canPlace(ctx.getLevel(), ctx.getClickedPos(), facing, ctx)) {
            MachinePlacementSupport.notifyBlocked(ctx.getLevel(), ctx.getPlayer());
            return null;
        }
        return this.defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        Direction facing = state.getValue(FACING);
        if (!FOOTPRINT.placeParts(level, pos, facing, ModBlocks.MACHINE_PART.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            MachinePlacementSupport.notifyBlocked(level, placer instanceof Player player ? player : null);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MachineFluidInteraction.tryInteract(stack, level, pos, player, hand, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = ctx.getPlayer();
        if (!state.is(this) || player == null) {
            return InteractionResult.PASS;
        }
        ItemStack hammer = ctx.getItemInHand();
        if (player.isShiftKeyDown()) {
            if (level.getBlockEntity(pos) instanceof SubterraneanRelayBlockEntity relay && relay.isLinked()) {
                if (!level.isClientSide) {
                    relay.toggleRelayMode();
                    playLock(level, pos);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            hammer.set(ModDataComponents.RELAY_STORED.get(),
                    level.dimension().location().toString() + "@" + pos.getX() + "," + pos.getY() + "," + pos.getZ());
            if (!level.isClientSide) {
                playLock(level, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        String stored = hammer.get(ModDataComponents.RELAY_STORED.get());
        if (stored == null) {
            return InteractionResult.PASS;
        }
        hammer.remove(ModDataComponents.RELAY_STORED.get());
        BlockPos otherPos = parseStored(level, stored);
        if (otherPos == null || otherPos.equals(pos)) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SubterraneanRelayBlockEntity here
                && level.getBlockEntity(otherPos) instanceof SubterraneanRelayBlockEntity other) {
            here.setLinkedPos(otherPos.immutable());
            other.setLinkedPos(pos.immutable());
            // The relay struck second is the sender; the memorised one
            // receives, so the pair never passes cargo both ways.
            here.setRelayMode(RelayMode.forPairOrigin());
            other.setRelayMode(RelayMode.forPairTarget());
            if (!level.isClientSide) {
                playLock(level, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    private void playLock(Level level, BlockPos pos) {
        MoltaSoundCues.playDeployLock(level, pos, SoundSource.BLOCKS, 0.40F, 1.0F);
    }

    @Nullable
    private static BlockPos parseStored(Level level, String stored) {
        String[] parts = stored.split("@", 2);
        if (parts.length != 2 || !parts[0].equals(level.dimension().location().toString())) {
            return null;
        }
        String[] coords = parts[1].split(",");
        if (coords.length != 3) {
            return null;
        }
        try {
            return new BlockPos(Integer.parseInt(coords[0]), Integer.parseInt(coords[1]), Integer.parseInt(coords[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !MachineFootprint.isCascadeSuppressed() && !newState.is(state.getBlock())) {
            if (!HammerPickupHelper.isSuppressingDrop(pos)
                    && level.getBlockEntity(pos) instanceof SubterraneanRelayBlockEntity relay) {
                relay.dropMachineContents(level, pos);
            }
            FOOTPRINT.removeParts(level, pos, state.getValue(FACING), ModBlocks.MACHINE_PART.get());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SubterraneanRelayBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.SUBTERRANEAN_RELAY.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((SubterraneanRelayBlockEntity) be).serverTick();
    }
}
