package com.kuronami.molta.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;

/**
 * Multi-block footprint descriptor for a machine that occupies more than one cell.
 *
 * <p>The machine owns a single controller block at local {@code (0, 0, 0)} and occupies an
 * explicit set of local {@code (right, up, back)} offsets relative to the controller's horizontal
 * facing (where {@code back = facing.getOpposite()} and {@code right = facing.getClockWise()}).
 * Proxy blocks carry their world offset {@code (dx, dy, dz)} from the controller in three small
 * integer properties so they need no block entity of their own.
 *
 * <p>Define one footprint per machine size, for example:
 * <pre>{@code
 * public static final MachineFootprint TALL = MachineFootprint.box(0, 0, 0, 1, 0, 0); // 1x2x1, proxy above
 * public static final MachineFootprint WIDE = MachineFootprint.box(-1, 0, 0, 0, 0, 0); // 2 wide, proxy to the left
 * }</pre>
 *
 * <p>The shared offset properties encode horizontal offsets in {@code [-1, +1]} and vertical
 * offsets in {@code [0, 2]}. A machine needing a wider or taller span must widen these ranges
 * (and {@link #HORIZONTAL_BIAS}) in its own copy of this class.
 */
public final class MachineFootprint {

    /** Shared offset properties used by all machine proxy blocks ({@code partPos - masterPos}). */
    public static final IntegerProperty OFFSET_X = IntegerProperty.create("dx", 0, 2);
    public static final IntegerProperty OFFSET_Y = IntegerProperty.create("dy", 0, 2);
    public static final IntegerProperty OFFSET_Z = IntegerProperty.create("dz", 0, 2);

    /** Offset bias encoding {@code [-1, +1]} into non-negative blockstate property values {@code [0, 2]}. */
    public static final int HORIZONTAL_BIAS = 1;

    private static final ThreadLocal<Boolean> SUPPRESS_CASCADE =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final List<Vec3i> localParts;

    /** True while {@link #tryRotate} or {@link #removeParts} is intentionally replacing proxy blocks. */
    public static boolean isCascadeSuppressed() {
        return Boolean.TRUE.equals(SUPPRESS_CASCADE.get());
    }

    private MachineFootprint(List<Vec3i> localParts) {
        this.localParts = List.copyOf(localParts);
    }

    /**
     * A rectangular footprint spanning local {@code right} in {@code [minRight, maxRight]},
     * {@code up} in {@code [minUp, maxUp]} and {@code back} in {@code [minBack, maxBack]},
     * excluding the controller cell {@code (0, 0, 0)}.
     */
    public static MachineFootprint box(int minRight, int maxRight,
            int minUp, int maxUp, int minBack, int maxBack) {
        List<Vec3i> list = new ArrayList<>();
        for (int dy = minUp; dy <= maxUp; dy++) {
            for (int back = minBack; back <= maxBack; back++) {
                for (int right = minRight; right <= maxRight; right++) {
                    if (right == 0 && dy == 0 && back == 0) {
                        continue;
                    }
                    list.add(new Vec3i(right, dy, back));
                }
            }
        }
        return new MachineFootprint(list);
    }

    /** A footprint from explicit local {@code (right, up, back)} proxy offsets (controller excluded). */
    public static MachineFootprint of(Vec3i... localParts) {
        return new MachineFootprint(List.of(localParts));
    }

    /** Local {@code (right, up, back)} offsets of every proxy block (excludes the controller). */
    public List<Vec3i> localParts() {
        return localParts;
    }

    /** Converts a local {@code (right, up, back)} offset into a world offset for {@code facing}. */
    public static Vec3i toWorldOffset(Vec3i local, Direction facing) {
        Direction rightDir = facing.getClockWise();
        Direction backDir = facing.getOpposite();
        int dx = rightDir.getStepX() * local.getX() + backDir.getStepX() * local.getZ();
        int dy = local.getY();
        int dz = rightDir.getStepZ() * local.getX() + backDir.getStepZ() * local.getZ();
        return new Vec3i(dx, dy, dz);
    }

    /** World offsets of all proxy blocks for a controller facing {@code facing}. */
    public List<Vec3i> worldOffsets(Direction facing) {
        List<Vec3i> result = new ArrayList<>(localParts.size());
        for (Vec3i local : localParts) {
            result.add(toWorldOffset(local, facing));
        }
        return result;
    }

    /** Resolves the controller position from a proxy block's position and state. */
    public static BlockPos masterPos(BlockPos partPos, BlockState state) {
        int dx = state.getValue(OFFSET_X) - HORIZONTAL_BIAS;
        int dy = state.getValue(OFFSET_Y);
        int dz = state.getValue(OFFSET_Z) - HORIZONTAL_BIAS;
        return partPos.offset(-dx, -dy, -dz);
    }

    /** Builds a proxy state encoding {@code (dx, dy, dz)} relative to the controller. */
    public static BlockState withOffset(Block partBlock, Vec3i worldOffset) {
        return partBlock.defaultBlockState()
                .setValue(OFFSET_X, worldOffset.getX() + HORIZONTAL_BIAS)
                .setValue(OFFSET_Y, worldOffset.getY())
                .setValue(OFFSET_Z, worldOffset.getZ() + HORIZONTAL_BIAS);
    }

    /**
     * True when every proxy position in the footprint is inside world bounds, replaceable under
     * {@code context}, and free of intersecting living entities.
     */
    public boolean canPlace(Level level, BlockPos master, Direction facing, BlockPlaceContext context) {
        for (Vec3i offset : worldOffsets(facing)) {
            BlockPos partPos = master.offset(offset);
            if (!level.isInWorldBounds(partPos)) {
                return false;
            }
            if (!level.getBlockState(partPos).canBeReplaced(context)) {
                return false;
            }
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(partPos),
                    entity -> !entity.isSpectator()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Places every proxy block of this footprint. Rolls back already-placed parts and returns
     * {@code false} if any block placement fails.
     */
    public boolean placeParts(Level level, BlockPos master, Direction facing, Block partBlock) {
        List<BlockPos> placed = new ArrayList<>(localParts.size());
        for (Vec3i offset : worldOffsets(facing)) {
            BlockPos partPos = master.offset(offset);
            BlockState partState = withOffset(partBlock, offset);
            if (!level.setBlock(partPos, partState, Block.UPDATE_ALL)) {
                for (BlockPos rollback : placed) {
                    level.setBlock(rollback, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                return false;
            }
            placed.add(partPos);
        }
        return true;
    }

    /** Removes every proxy block belonging to {@code master} without triggering cascades. */
    public void removeParts(Level level, BlockPos master, Direction facing, Block partBlock) {
        boolean prev = isCascadeSuppressed();
        SUPPRESS_CASCADE.set(Boolean.TRUE);
        try {
            for (Vec3i offset : worldOffsets(facing)) {
                BlockPos partPos = master.offset(offset);
                BlockState current = level.getBlockState(partPos);
                if (current.is(partBlock) && masterPos(partPos, current).equals(master)) {
                    level.setBlock(partPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } finally {
            SUPPRESS_CASCADE.set(prev);
        }
    }

    /**
     * Destroys the surviving controller when a proxy part is removed directly (broken or
     * exploded), so the controller's own removal path handles contents and remaining parts
     * exactly once. Cascades started by {@link #removeParts} or {@link #tryRotate} are
     * suppressed before they reach a part's removal hook.
     */
    public static void destroyMaster(Level level, BlockPos masterPos, Predicate<BlockEntity> matches) {
        if (level.isLoaded(masterPos) && matches.test(level.getBlockEntity(masterPos))) {
            level.destroyBlock(masterPos, true);
        }
    }

    /**
     * Rotates a placed multiblock around {@code master} from {@code oldFacing} to
     * {@code newFacing}. If no proxy parts are currently present (such as a single-block test
     * placement), rotates only the controller block state cleanly. Suppresses part-removal
     * cascades so the controller block entity and its contents are preserved intact.
     */
    public boolean tryRotate(Level level, BlockPos master, Direction oldFacing,
            BlockState rotatedController, Direction newFacing, Block partBlock) {
        List<BlockPos> existingParts = new ArrayList<>();
        for (Vec3i offset : worldOffsets(oldFacing)) {
            BlockPos partPos = master.offset(offset);
            BlockState state = level.getBlockState(partPos);
            if (state.is(partBlock) && masterPos(partPos, state).equals(master)) {
                existingParts.add(partPos);
            }
        }
        if (existingParts.isEmpty()) {
            level.setBlock(master, rotatedController, Block.UPDATE_ALL);
            return true;
        }
        List<Vec3i> newOffsets = worldOffsets(newFacing);
        for (Vec3i offset : newOffsets) {
            BlockPos target = master.offset(offset);
            if (!level.isInWorldBounds(target)) {
                return false;
            }
            BlockState occupant = level.getBlockState(target);
            boolean ownedBySelf = occupant.is(partBlock) && masterPos(target, occupant).equals(master);
            if (!ownedBySelf && !occupant.canBeReplaced()) {
                return false;
            }
            if (!ownedBySelf && !level.getEntitiesOfClass(LivingEntity.class, new AABB(target),
                    entity -> !entity.isSpectator()).isEmpty()) {
                return false;
            }
        }
        boolean prev = isCascadeSuppressed();
        SUPPRESS_CASCADE.set(Boolean.TRUE);
        try {
            // Clear old parts with neighbor updates (pipes update cleanly) while keeping controller alive.
            for (BlockPos oldPos : existingParts) {
                level.setBlock(oldPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(master, rotatedController, Block.UPDATE_ALL);
            for (Vec3i offset : newOffsets) {
                BlockPos target = master.offset(offset);
                level.setBlock(target, withOffset(partBlock, offset), Block.UPDATE_ALL);
            }
        } finally {
            SUPPRESS_CASCADE.set(prev);
        }
        return true;
    }
}
