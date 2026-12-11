package com.kuronami.molta.logic;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure-Java rules for the variable cuboid vault ({@code 1x1x1} to
 * {@code 3x3x9}). Mirrors {@link TankMultiblockLogic} geometry with item
 * slots instead of fluid: every block provides {@link #SLOTS_PER_BLOCK}
 * inventory slots (max 1620). Coordinates are plain {@link Pos3i} values,
 * so the class is fully unit-tested without Minecraft types.
 */
public final class VaultMultiblockLogic {
    public static final int SLOTS_PER_BLOCK = 20;
    public static final int MAX_WIDTH = 3;
    public static final int MAX_HEIGHT = 9;

    private static final Comparator<Pos3i> SCAN_ORDER = Comparator
            .comparingInt(Pos3i::y)
            .thenComparingInt(Pos3i::x)
            .thenComparingInt(Pos3i::z);

    private VaultMultiblockLogic() {
    }

    /** An absolute block coordinate, independent of any Minecraft class. */
    public record Pos3i(int x, int y, int z) {
        public Pos3i add(Pos3i other) {
            return new Pos3i(x + other.x, y + other.y, z + other.z);
        }

        public Pos3i subtract(Pos3i other) {
            return new Pos3i(x - other.x, y - other.y, z - other.z);
        }

        public Pos3i withX(int newX) {
            return new Pos3i(newX, y, z);
        }

        public Pos3i withY(int newY) {
            return new Pos3i(x, newY, z);
        }

        public Pos3i withZ(int newZ) {
            return new Pos3i(x, newZ, z);
        }
    }

    /**
     * A solid vault cuboid. {@code min} is the minimum corner, which is also
     * the controller position. Depth always equals {@code width}.
     */
    public record Prism(Pos3i min, int width, int height) {
        public int depth() {
            return width;
        }

        public int blockCount() {
            return width * width * height;
        }

        public int slotCapacity() {
            return blockCount() * SLOTS_PER_BLOCK;
        }

        public Pos3i max() {
            return new Pos3i(min.x() + width - 1, min.y() + height - 1, min.z() + width - 1);
        }

        public boolean contains(Pos3i pos) {
            return pos.x() >= min.x() && pos.x() < min.x() + width
                    && pos.y() >= min.y() && pos.y() < min.y() + height
                    && pos.z() >= min.z() && pos.z() < min.z() + width;
        }

        /** Every block of the cuboid in deterministic scan order (y, x, z). */
        public Set<Pos3i> blocks() {
            Set<Pos3i> blocks = new LinkedHashSet<>();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    for (int z = 0; z < width; z++) {
                        blocks.add(new Pos3i(min.x() + x, min.y() + y, min.z() + z));
                    }
                }
            }
            return blocks;
        }
    }

    /** A successful merge: the resulting cuboid. */
    public record MergePlan(Prism prism) {
    }

    /**
     * Result of breaking one block out of a structure. {@code remainingByBlock}
     * holds the slot capacity assigned to each remaining block (scan order,
     * each at most {@link #SLOTS_PER_BLOCK}); {@code brokenSlots} is the
     * broken block's share. The parts always sum to the original total.
     */
    public record BreakPlan(Map<Pos3i, Integer> remainingByBlock, int brokenSlots) {
    }

    public static boolean isValidSize(int width, int height) {
        return width >= 1 && width <= MAX_WIDTH && height >= 1 && height <= MAX_HEIGHT;
    }

    public static int capacitySlots(int blockCount) {
        if (blockCount < 0) {
            throw new IllegalArgumentException("blockCount must not be negative");
        }
        return blockCount * SLOTS_PER_BLOCK;
    }

    /**
     * The cuboid exactly filled by {@code blocks}, or empty when the set is
     * not a valid solid prism (wrong extents or a hole).
     */
    public static Optional<Prism> prismOf(Collection<Pos3i> blocks) {
        Objects.requireNonNull(blocks, "blocks");
        Set<Pos3i> unique = new LinkedHashSet<>(blocks);
        if (unique.isEmpty()) {
            return Optional.empty();
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Pos3i pos : unique) {
            minX = Math.min(minX, pos.x());
            minY = Math.min(minY, pos.y());
            minZ = Math.min(minZ, pos.z());
            maxX = Math.max(maxX, pos.x());
            maxY = Math.max(maxY, pos.y());
            maxZ = Math.max(maxZ, pos.z());
        }
        int dx = maxX - minX + 1;
        int dz = maxZ - minZ + 1;
        int dy = maxY - minY + 1;
        if (dx != dz || !isValidSize(dx, dy)) {
            return Optional.empty();
        }
        Prism prism = new Prism(new Pos3i(minX, minY, minZ), dx, dy);
        if (unique.size() != prism.blockCount() || !unique.equals(prism.blocks())) {
            return Optional.empty();
        }
        return Optional.of(prism);
    }

    /**
     * Tries to merge one newly placed block with every adjacent existing
     * structure. The union must be one valid prism; otherwise the result is
     * empty and nothing should be changed.
     */
    public static Optional<MergePlan> planMergeAll(Pos3i newPos,
            Collection<? extends Collection<Pos3i>> existingStructures) {
        Objects.requireNonNull(newPos, "newPos");
        Objects.requireNonNull(existingStructures, "existingStructures");
        Set<Pos3i> union = new LinkedHashSet<>();
        union.add(newPos);
        for (Collection<Pos3i> structure : existingStructures) {
            for (Pos3i block : structure) {
                if (!union.add(block)) {
                    throw new IllegalArgumentException("overlapping structures at " + block);
                }
            }
        }
        return prismOf(union).map(MergePlan::new);
    }

    /**
     * Redistributes {@code totalSlots} after one block was removed from a
     * structure. Remaining blocks are filled in scan order up to
     * {@link #SLOTS_PER_BLOCK} each; whatever is left is the broken block's
     * share. The parts always sum to the total.
     */
    public static BreakPlan planBreak(int totalSlots, Collection<Pos3i> remainingBlocks) {
        Objects.requireNonNull(remainingBlocks, "remainingBlocks");
        if (totalSlots < 0) {
            throw new IllegalArgumentException("total must not be negative");
        }
        if (totalSlots > capacitySlots(remainingBlocks.size() + 1)) {
            throw new IllegalArgumentException("total exceeds remaining plus broken capacity");
        }
        List<Pos3i> sorted = new ArrayList<>(new LinkedHashSet<>(remainingBlocks));
        sorted.sort(SCAN_ORDER);
        Map<Pos3i, Integer> assigned = new LinkedHashMap<>();
        int left = totalSlots;
        for (Pos3i block : sorted) {
            int give = Math.min(SLOTS_PER_BLOCK, left);
            assigned.put(block, give);
            left -= give;
        }
        return new BreakPlan(assigned, left);
    }

    /** First free slot index in {@code freeSlots} below {@code capacity}, or -1. */
    public static int firstFreeSlot(BitSet freeSlots, int capacity) {
        Objects.requireNonNull(freeSlots, "freeSlots");
        for (int i = freeSlots.nextSetBit(0); i >= 0 && i < capacity; i = freeSlots.nextSetBit(i + 1)) {
            return i;
        }
        return -1;
    }
}
