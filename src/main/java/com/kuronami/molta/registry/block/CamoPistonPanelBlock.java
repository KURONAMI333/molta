package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.CamoPistonPanelBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Camo piston panel (1x1): a mimicking panel block. Right-clicking with a
 * block item copies that block's look (safe static solids only); shift +
 * smithing hammer clears it. A redstone signal retracts the panel and up to
 * 15 adjacent panels (BFS, max 16 total) at once; retracted panels have an
 * empty collision shape.
 */
public class CamoPistonPanelBlock extends Block implements EntityBlock, IWrenchable {
    public static final MapCodec<CamoPistonPanelBlock> CODEC = simpleCodec(CamoPistonPanelBlock::new);
    public static final BooleanProperty RETRACTED = BooleanProperty.create("retracted");
    public static final int MAX_BFS_PANELS = 16;

    public CamoPistonPanelBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(RETRACTED, false));
    }

    @Override
    public MapCodec<CamoPistonPanelBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RETRACTED);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return state.getValue(RETRACTED) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos posIn,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        BlockPos pos = hitResult.getBlockPos();
        if (level.getBlockEntity(pos) instanceof CamoPistonPanelBlockEntity panel
                && stack.getItem() instanceof BlockItem blockItem) {
            if (!level.isClientSide) {
                boolean ok = panel.tryCopy(blockItem.getBlock());
                return ok ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, posIn, player, hand, hitResult);
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = ctx.getClickedPos();
        if (ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) {
            if (level.getBlockEntity(pos) instanceof CamoPistonPanelBlockEntity panel) {
                panel.clearMimic();
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide()) {
            return;
        }
        retractConnectedFromSignal(level, pos);
    }

    /**
     * Recomputes the connected panel group (BFS, max {@value #MAX_BFS_PANELS}):
     * the group retracts when any member panel receives a neighbor signal.
     * Evaluating per-panel signal alone would let panels away from the source
     * flip the whole group back when their own neighborChanged fires.
     */
    public static void retractConnectedFromSignal(Level level, BlockPos start) {
        java.util.List<BlockPos> group = new java.util.ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        visited.add(start.immutable());
        boolean powered = false;
        while (!queue.isEmpty() && group.size() < MAX_BFS_PANELS) {
            BlockPos current = queue.poll();
            BlockState currentState = level.getBlockState(current);
            if (!currentState.is(ModBlocksStaticHolder.panel())) {
                continue;
            }
            group.add(current);
            if (level.hasNeighborSignal(current)) {
                powered = true;
            }
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockPos next = current.relative(dir).immutable();
                if (visited.add(next) && level.isLoaded(next)
                        && level.getBlockState(next).is(ModBlocksStaticHolder.panel())) {
                    queue.add(next);
                }
            }
        }
        for (BlockPos member : group) {
            BlockState memberState = level.getBlockState(member);
            if (memberState.getValue(RETRACTED) != powered) {
                level.setBlock(member, memberState.setValue(RETRACTED, powered),
                        Block.UPDATE_ALL);
            }
        }
    }

    /** BFS over adjacent panels (max {@value #MAX_BFS_PANELS}) setting RETRACTED uniformly. */
    public static void retractConnected(Level level, BlockPos start, boolean retracted) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        visited.add(start.immutable());
        int count = 0;
        while (!queue.isEmpty() && count < MAX_BFS_PANELS) {
            BlockPos current = queue.poll();
            BlockState currentState = level.getBlockState(current);
            if (!currentState.is(ModBlocksStaticHolder.panel())) {
                continue;
            }
            count++;
            if (currentState.getValue(RETRACTED) != retracted) {
                level.setBlock(current, currentState.setValue(RETRACTED, retracted),
                        Block.UPDATE_ALL);
            }
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockPos next = current.relative(dir).immutable();
                if (visited.add(next) && level.isLoaded(next)
                        && level.getBlockState(next).is(ModBlocksStaticHolder.panel())) {
                    queue.add(next);
                }
            }
        }
    }

    @Nullable
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CamoPistonPanelBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return null;
    }

    /** Deferred holder access without an import cycle in the BFS helper. */
    private static final class ModBlocksStaticHolder {
        private ModBlocksStaticHolder() {
        }

        static Block panel() {
            return com.kuronami.molta.registry.ModBlocks.CAMO_PISTON_PANEL.get();
        }
    }
}
