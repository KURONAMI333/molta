package com.kuronami.molta.logic;

import java.util.ArrayList;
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
 * Pure-Java rules for the variable cuboid tank ({@code 1x1x1} to {@code 3x3x16}).
 *
 * <p>Every block holds {@link #PER_BLOCK_MB} mB. A valid structure is a solid
 * cuboid whose horizontal extents are equal ({@code dx == dz == width} in
 * {@code [1..3]}) and whose height is in {@code [1..16]}. Coordinates are plain
 * {@link Pos3i} values and fluids are compared by {@code String} id, so this
 * class has no Minecraft or NeoForge dependency and is fully unit-tested.
 *
 * <p>Merging only ever happens when a newly placed block joins existing
 * structures into one valid cuboid; a failed check returns empty and leaves
 * every existing structure untouched. Breaking a block redistributes the
 * total fluid over the remaining blocks (at most one block-capacity each)
 * plus the broken block's share, conserving the total exactly.
 */
public final class TankMultiblockLogic {
    public static final int PER_BLOCK_MB = 8000;
    public static final int MAX_WIDTH = 3;
    public static final int MAX_HEIGHT = 16;

    private static final Comparator<Pos3i> SCAN_ORDER = Comparator
            .comparingInt(Pos3i::y)
            .thenComparingInt(Pos3i::x)
            .thenComparingInt(Pos3i::z);

    private TankMultiblockLogic() {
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
            return new Pos3i(x, y, newZ);
        }
    }

    /**
     * A solid tank cuboid. {@code min} is the minimum corner, which is also
     * the controller position. Depth always equals {@code width}.
     */
    public record Prism(Pos3i min, int width, int height) {
        public int depth() {
            return width;
        }

        public int blockCount() {
            return width * width * height;
        }

        public int capacityMb() {
            return blockCount() * PER_BLOCK_MB;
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

    /** One existing tank structure taking part in a merge attempt. */
    public record StructureInput(Set<Pos3i> blocks, String fluidId, int amountMb) {
        public StructureInput {
            blocks = Set.copyOf(Objects.requireNonNull(blocks, "blocks"));
            if (amountMb < 0) {
                throw new IllegalArgumentException("amount must not be negative");
            }
            if (blocks.isEmpty() && amountMb > 0) {
                throw new IllegalArgumentException("an empty structure cannot hold fluid");
            }
        }
    }

    /** A successful merge: the resulting cuboid and the combined fluid. */
    public record MergePlan(Prism prism, String fluidId, int totalAmountMb) {
    }

    /**
     * Result of breaking one block out of a structure. {@code remainingByBlock}
     * holds the amount assigned to each remaining block (scan order, each at
     * most {@link #PER_BLOCK_MB}); {@code brokenShareMb} is the broken block's
     * share (at most {@link #PER_BLOCK_MB}). The amounts always sum to the
     * original total.
     */
    public record BreakPlan(Map<Pos3i, Integer> remainingByBlock, int brokenShareMb, String fluidId) {
    }

    public static boolean isValidSize(int width, int height) {
        return width >= 1 && width <= MAX_WIDTH && height >= 1 && height <= MAX_HEIGHT;
    }

    public static int capacityMb(int blockCount) {
        if (blockCount < 0) {
            throw new IllegalArgumentException("blockCount must not be negative");
        }
        return blockCount * PER_BLOCK_MB;
    }

    /**
     * The cuboid exactly filled by {@code blocks}, or empty when the set is
     * not a valid solid prism (wrong extents, a hole, or duplicates only).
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
     * Tries to merge one newly placed block with a single existing structure.
     * Returns empty (leaving the existing structure alone) when the union is
     * not a valid prism or the fluids differ.
     */
    public static Optional<MergePlan> planMerge(Pos3i newPos, String newFluidId, int newAmountMb,
            Collection<Pos3i> existingBlocks, String existingFluidId, int existingAmountMb) {
        return planMergeAll(newPos, newFluidId, newAmountMb,
                List.of(new StructureInput(Set.copyOf(existingBlocks), existingFluidId, existingAmountMb)));
    }

    /**
     * Tries to merge one newly placed block with every adjacent existing
     * structure. The union of the new block and all given structures must be
     * one valid prism and every non-empty fluid must be the same; otherwise
     * the result is empty and nothing should be changed.
     */
    public static Optional<MergePlan> planMergeAll(Pos3i newPos, String newFluidId, int newAmountMb,
            Collection<StructureInput> existingStructures) {
        Objects.requireNonNull(newPos, "newPos");
        Objects.requireNonNull(existingStructures, "existingStructures");
        if (newAmountMb < 0 || newAmountMb > PER_BLOCK_MB) {
            throw new IllegalArgumentException("new block amount out of range: " + newAmountMb);
        }
        Set<Pos3i> union = new LinkedHashSet<>();
        union.add(newPos);
        String fluidId = newAmountMb > 0 ? checkedFluidId(newFluidId, newAmountMb) : null;
        long total = newAmountMb;
        for (StructureInput structure : existingStructures) {
            for (Pos3i block : structure.blocks()) {
                if (!union.add(block)) {
                    throw new IllegalArgumentException("overlapping structures at " + block);
                }
            }
            if (structure.amountMb() > capacityMb(structure.blocks().size())) {
                throw new IllegalArgumentException("structure overfilled: " + structure.amountMb());
            }
            if (structure.amountMb() > 0) {
                String id = checkedFluidId(structure.fluidId(), structure.amountMb());
                if (fluidId != null && !fluidId.equals(id)) {
                    return Optional.empty();
                }
                fluidId = id;
            }
            total += structure.amountMb();
        }
        Optional<Prism> prism = prismOf(union);
        if (prism.isEmpty() || total > prism.get().capacityMb()) {
            return Optional.empty();
        }
        return Optional.of(new MergePlan(prism.get(), total == 0 ? null : fluidId, (int) total));
    }

    /**
     * Redistributes {@code totalAmountMb} after one block was removed from a
     * structure. Remaining blocks are filled in scan order up to
     * {@link #PER_BLOCK_MB} each; whatever is left (at most one block's worth)
     * is the broken block's share. The parts always sum to the total.
     */
    public static BreakPlan planBreak(String fluidId, int totalAmountMb, Collection<Pos3i> remainingBlocks) {
        Objects.requireNonNull(remainingBlocks, "remainingBlocks");
        if (totalAmountMb < 0) {
            throw new IllegalArgumentException("total must not be negative");
        }
        String id = totalAmountMb > 0 ? checkedFluidId(fluidId, totalAmountMb) : null;
        if (totalAmountMb > capacityMb(remainingBlocks.size() + 1)) {
            throw new IllegalArgumentException("total exceeds remaining plus broken capacity");
        }
        List<Pos3i> sorted = new ArrayList<>(new LinkedHashSet<>(remainingBlocks));
        sorted.sort(SCAN_ORDER);
        Map<Pos3i, Integer> assigned = new LinkedHashMap<>();
        int left = totalAmountMb;
        for (Pos3i block : sorted) {
            int give = Math.min(PER_BLOCK_MB, left);
            assigned.put(block, give);
            left -= give;
        }
        return new BreakPlan(assigned, left, id);
    }

    private static String checkedFluidId(String fluidId, int amountMb) {
        if (fluidId == null || fluidId.isBlank()) {
            throw new IllegalArgumentException("fluidId is required when amount > 0");
        }
        return fluidId;
    }
}
