package com.kuronami.molta.registry.block;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Open U-section trough for lava and molten metal. Each horizontal side
 * is WALL (closed), OPEN (auto-connected), GATE (hammer-shut) or GATE_OPEN
 * (a hammer-shut gate lifted by a redstone signal).
 */
public class MoltenTroughBlock extends Block implements EntityBlock, IWrenchable {

    public enum TroughSide implements StringRepresentable {
        WALL("wall"),
        OPEN("open"),
        GATE("gate"),
        GATE_OPEN("gate_open");

        private final String name;

        TroughSide(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public boolean isGated() {
            return this == GATE || this == GATE_OPEN;
        }

        public boolean allowsFlow() {
            return this == OPEN || this == GATE_OPEN;
        }
    }

    public enum FluidVisual implements StringRepresentable {
        EMPTY("empty"),
        LAVA("lava"),
        MOLTEN("molten");

        private final String name;

        FluidVisual(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final MapCodec<MoltenTroughBlock> CODEC = simpleCodec(MoltenTroughBlock::new);
    public static final EnumProperty<TroughSide> NORTH = EnumProperty.create("north", TroughSide.class);
    public static final EnumProperty<TroughSide> SOUTH = EnumProperty.create("south", TroughSide.class);
    public static final EnumProperty<TroughSide> EAST = EnumProperty.create("east", TroughSide.class);
    public static final EnumProperty<TroughSide> WEST = EnumProperty.create("west", TroughSide.class);
    public static final EnumProperty<FluidVisual> FLUID_VISUAL = EnumProperty.create("fluid_visual", FluidVisual.class);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final Map<Integer, VoxelShape> SHAPE_CACHE = new ConcurrentHashMap<>();

    public MoltenTroughBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, TroughSide.WALL)
                .setValue(SOUTH, TroughSide.WALL)
                .setValue(EAST, TroughSide.WALL)
                .setValue(WEST, TroughSide.WALL)
                .setValue(FLUID_VISUAL, FluidVisual.EMPTY)
                .setValue(LIT, false));
    }

    @Override
    public MapCodec<MoltenTroughBlock> codec() {
        return CODEC;
    }

    public static EnumProperty<TroughSide> propertyFor(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, FLUID_VISUAL, LIT);
    }

    static VoxelShape shapeFor(BlockState state) {
        int key = state.getValue(NORTH).ordinal()
                | (state.getValue(SOUTH).ordinal() << 2)
                | (state.getValue(EAST).ordinal() << 4)
                | (state.getValue(WEST).ordinal() << 6);
        return SHAPE_CACHE.computeIfAbsent(key, MoltenTroughBlock::buildShape);
    }

    private static VoxelShape buildShape(int key) {
        List<VoxelShape> parts = new ArrayList<>();
        parts.add(Block.box(0, 0, 0, 16, 2, 16)); // floor
        parts.add(Block.box(0, 2, 0, 3, 8, 3));
        parts.add(Block.box(0, 2, 13, 3, 8, 16));
        parts.add(Block.box(13, 2, 0, 16, 8, 3));
        parts.add(Block.box(13, 2, 13, 16, 8, 16));
        addSide(parts, Direction.NORTH, TroughSide.values()[(key) & 3]);
        addSide(parts, Direction.SOUTH, TroughSide.values()[(key >> 2) & 3]);
        addSide(parts, Direction.EAST, TroughSide.values()[(key >> 4) & 3]);
        addSide(parts, Direction.WEST, TroughSide.values()[(key >> 6) & 3]);
        VoxelShape combined = parts.get(0);
        for (int i = 1; i < parts.size(); i++) {
            combined = Shapes.or(combined, parts.get(i));
        }
        return combined;
    }

    private static void addSide(List<VoxelShape> parts, Direction dir, TroughSide side) {
        switch (side) {
            case WALL -> parts.add(switch (dir) {
                case NORTH -> Block.box(3, 2, 0, 13, 8, 3);
                case SOUTH -> Block.box(3, 2, 13, 13, 8, 16);
                case EAST -> Block.box(13, 2, 3, 16, 8, 13);
                case WEST -> Block.box(0, 2, 3, 3, 8, 13);
                default -> Block.box(3, 2, 0, 13, 8, 3);
            });
            case GATE -> parts.add(switch (dir) {
                case NORTH -> Block.box(3, 2, 0.5, 13, 9.5, 2.5);
                case SOUTH -> Block.box(3, 2, 13.5, 13, 9.5, 15.5);
                case EAST -> Block.box(13.5, 2, 3, 15.5, 9.5, 13);
                case WEST -> Block.box(0.5, 2, 3, 2.5, 9.5, 13);
                default -> Block.box(3, 2, 0.5, 13, 9.5, 2.5);
            });
            case GATE_OPEN -> parts.add(switch (dir) {
                case NORTH -> Block.box(3, 7.0, 0.5, 13, 14.5, 2.5);
                case SOUTH -> Block.box(3, 7.0, 13.5, 13, 14.5, 15.5);
                case EAST -> Block.box(13.5, 7.0, 3, 15.5, 14.5, 13);
                case WEST -> Block.box(0.5, 7.0, 3, 2.5, 14.5, 13);
                default -> Block.box(3, 7.0, 0.5, 13, 14.5, 2.5);
            });
            case OPEN -> {
                // No wall on an open side.
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return shapeFor(state);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return MoltenTroughBlockEntity.computeConnectedState(
                ctx.getLevel(), ctx.getClickedPos(), this.defaultBlockState());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            Direction target = rotation.rotate(dir);
            rotated = rotated.setValue(propertyFor(target), state.getValue(propertyFor(dir)));
        }
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            Direction target = mirror.mirror(dir);
            mirrored = mirrored.setValue(propertyFor(target), state.getValue(propertyFor(dir)));
        }
        return mirrored;
    }

    private static Direction resolveHammerSide(UseOnContext ctx) {
        Direction face = ctx.getClickedFace();
        if (face != null && face.getAxis().isHorizontal()) {
            return face;
        }
        BlockPos pos = ctx.getClickedPos();
        var hit = ctx.getClickLocation();
        double dx = (hit.x - pos.getX()) - 0.5;
        double dz = (hit.z - pos.getZ()) - 0.5;
        if (Math.abs(dx) < 0.05 && Math.abs(dz) < 0.05) {
            return ctx.getHorizontalDirection();
        }
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    @Override
    public InteractionResult onHammerUse(UseOnContext ctx) {
        Direction face = resolveHammerSide(ctx);
        if (face == null || !face.getAxis().isHorizontal()) {
            return InteractionResult.PASS;
        }
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (level.getBlockEntity(pos) instanceof MoltenTroughBlockEntity trough) {
            if (!trough.canConnectTo(face)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                return trough.toggleGate(face) ? InteractionResult.SUCCESS : InteractionResult.PASS;
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (MoltaTransfer.get().interactWithFluidHandler(player, hand, level, pos, hitResult.getDirection())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (MoltaTransfer.get().interactWithFluidHandler(player, InteractionHand.MAIN_HAND, level, pos,
                hitResult.getDirection())) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MoltenTroughBlockEntity trough) {
            trough.updateConnections();
            trough.syncRedstoneGates();
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState,
            boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MoltenTroughBlockEntity trough) {
            trough.syncRedstoneGates();
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if ((state.getValue(LIT) || state.getValue(FLUID_VISUAL) != FluidVisual.EMPTY)
                && random.nextInt(6) == 0) {
            double x = pos.getX() + 0.3 + random.nextDouble() * 0.4;
            double y = pos.getY() + 0.22;
            double z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
            level.addParticle(ModParticles.FORGE_SPARK.get(), x, y, z,
                    (random.nextDouble() - 0.5) * 0.04, 0.05 + random.nextDouble() * 0.04,
                    (random.nextDouble() - 0.5) * 0.04);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MoltenTroughBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.MOLTEN_TROUGH.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((MoltenTroughBlockEntity) be).serverTick();
    }
}
