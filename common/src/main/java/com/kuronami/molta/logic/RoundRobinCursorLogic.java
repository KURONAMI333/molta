package com.kuronami.molta.logic;

import java.util.Arrays;

/**
 * Pure routing-order math for item pipes. Destinations keep their original
 * indices; the order rotates past the stored cursor so every destination gets
 * a turn, and higher-priority destinations always come first.
 */
public final class RoundRobinCursorLogic {
    private RoundRobinCursorLogic() {
    }

    public static int normalizeCursor(int cursor, int count) {
        if (count <= 0) {
            return 0;
        }
        int mod = cursor % count;
        return mod < 0 ? mod + count : mod;
    }

    public static int[] orderedIndices(int count, int cursor, boolean roundRobin) {
        if (count <= 0) {
            return new int[0];
        }
        int[] result = new int[count];
        if (!roundRobin) {
            for (int i = 0; i < count; i++) {
                result[i] = i;
            }
            return result;
        }
        int start = normalizeCursor(cursor, count);
        for (int i = 0; i < count; i++) {
            result[i] = (start + i) % count;
        }
        return result;
    }

    public static int advanceCursor(int currentCursor, int count, int usedIndex) {
        if (count <= 0) {
            return 0;
        }
        if (usedIndex < 0 || usedIndex >= count) {
            return normalizeCursor(currentCursor, count);
        }
        return (usedIndex + 1) % count;
    }

    /**
     * Orders destinations by descending priority (ties keep original index
     * order). With {@code roundRobin} on, each equal-priority group also
     * rotates so indices at or after the cursor come first.
     */
    public static int[] orderedIndicesByPriority(int[] priorities, int cursor, boolean roundRobin) {
        if (priorities == null || priorities.length == 0) {
            return new int[0];
        }
        int n = priorities.length;
        Integer[] sorted = new Integer[n];
        for (int i = 0; i < n; i++) {
            sorted[i] = i;
        }
        Arrays.sort(sorted, (a, b) -> Integer.compare(priorities[b], priorities[a]));
        if (!roundRobin) {
            return toIntArray(sorted);
        }
        int start = normalizeCursor(cursor, n);
        int[] rotated = new int[n];
        int out = 0;
        int groupStart = 0;
        while (groupStart < n) {
            int priority = priorities[sorted[groupStart]];
            int groupEnd = groupStart + 1;
            while (groupEnd < n && priorities[sorted[groupEnd]] == priority) {
                groupEnd++;
            }
            int split = groupEnd;
            for (int i = groupStart; i < groupEnd; i++) {
                if (sorted[i] >= start) {
                    split = i;
                    break;
                }
            }
            for (int i = groupStart; i < groupEnd; i++) {
                int pos = groupStart + (i - groupStart + (split - groupStart)) % (groupEnd - groupStart);
                rotated[out++] = sorted[pos];
            }
            groupStart = groupEnd;
        }
        return rotated;
    }

    private static int[] toIntArray(Integer[] values) {
        int[] result = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = values[i];
        }
        return result;
    }
}
