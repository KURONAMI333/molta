package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Single-block metal storage crate. The tier fixes the slot count (54 or two
 * pages of 54). The loot table is intentionally empty: {@link #onRemove}
 * always drops one crate item carrying the stored inventory as block-entity
 * data on every survival break, including bare-hand breaking (the
 * iron-block tool requirement copied from the properties is not enforced for
 * drops). Sneak + hammer pickup goes through {@link HammerPickupHelper}, which
 * runs claim protection, the 512KB data limit and the block-entity cleanup.
 * When the serialized contents would exceed that limit, the crate item is
 * dropped empty and the stored stacks are scattered on the ground instead of
 * creating oversized NBT. Creative breaks drop only a non-empty crate, or
 * scatter its contents when they are too large.
 */
public class MetalCrateBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<MetalCrateBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            StringRepresentable.fromEnum(Tier::values).fieldOf("tier").forGetter(MetalCrateBlock::tier),
            propertiesCodec()).apply(instance, (tier, properties) -> new MetalCrateBlock(properties, tier)));
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public enum Tier implements StringRepresentable {
        CAST_IRON(1),
        BRONZE(2);

        private final int pageCount;

        Tier(int pageCount) {
            this.pageCount = pageCount;
        }

        public int pageCount() {
            return pageCount;
        }

        public int totalSlots() {
            return pageCount * MetalCrateBlockEntity.SLOTS_PER_PAGE;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Tier tier;

    public MetalCrateBlock(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Tier tier() {
        return tier;
    }

    @Override
    public MapCodec<MetalCrateBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof MetalCrateBlockEntity crate) {
            crate.openMenu(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return InteractionResult.PASS;
        }
        Player player = ctx.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            // Sneak pickup is handled by HammerPickupHelper.tryPickup.
            return InteractionResult.PASS;
        }
        Direction clickedFace = ctx.getClickedFace();
        if (state.getValue(FACING) != clickedFace) {
            level.setBlock(pos, state.setValue(FACING, clickedFace), Block.UPDATE_ALL);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player != null && player.isCreative()) {
            if (level.getBlockEntity(pos) instanceof MetalCrateBlockEntity crate) {
                crate.markDropHandledByPlayerDestroy();
                if (!crate.isEmpty()) {
                    ItemStack drop = new ItemStack(this);
                    crate.saveInto(drop, level.registryAccess());
                    if (HammerPickupHelper.serializedBlockEntityDataBytes(drop)
                            > HammerPickupHelper.MAX_SERIALIZED_NBT_BYTES) {
                        crate.dropContents(level, pos);
                    } else {
                        Block.popResource(level, pos, drop);
                    }
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !movedByPiston && state.is(this) && !newState.is(state.getBlock())) {
            MetalCrateBlockEntity crate = level.getBlockEntity(pos) instanceof MetalCrateBlockEntity be
                    ? be : null;
            boolean suppressed = HammerPickupHelper.isSuppressingDrop(pos)
                    || (crate != null && crate.isDropHandledByPlayerDestroy());
            if (!suppressed) {
                ItemStack drop = new ItemStack(this);
                if (crate != null && !crate.isEmpty()) {
                    crate.saveInto(drop, level.registryAccess());
                    if (HammerPickupHelper.serializedBlockEntityDataBytes(drop)
                            > HammerPickupHelper.MAX_SERIALIZED_NBT_BYTES) {
                        drop = new ItemStack(this);
                        crate.dropContents(level, pos);
                    }
                }
                Block.popResource(level, pos, drop);
            }
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof MetalCrateBlockEntity crate) {
            return crate.comparatorOutput();
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MetalCrateBlockEntity(pos, state);
    }
}
