package com.kuronami.molta.logic;

/**
 * Pure rules for an item filter's routing priority and destination stock limit.
 */
public final class FilterStockLogic {
    public static final int PRIORITY_OVERFLOW = -2;
    public static final int PRIORITY_LOW = -1;
    public static final int PRIORITY_NORMAL = 0;
    public static final int PRIORITY_HIGH = 1;
    public static final int STOCK_UNLIMITED = 0;
    public static final int[] STOCK_LIMITS = {0, 1, 4, 16, 64};

    private FilterStockLogic() {
    }

    public static int clampPriority(int priority) {
        if (priority > PRIORITY_HIGH) {
            return PRIORITY_HIGH;
        }
        if (priority < PRIORITY_LOW) {
            return PRIORITY_LOW;
        }
        return priority;
    }

    /** Rounds a stored limit up to the nearest allowed step (0 stays unlimited). */
    public static int clampStockLimit(int limit) {
        if (limit <= 0) {
            return 0;
        }
        if (limit <= 1) {
            return 1;
        }
        if (limit <= 4) {
            return 4;
        }
        if (limit <= 16) {
            return 16;
        }
        return 64;
    }

    public static int cyclePriority(int current) {
        int p = clampPriority(current);
        if (p == PRIORITY_HIGH) {
            return PRIORITY_NORMAL;
        }
        if (p == PRIORITY_NORMAL) {
            return PRIORITY_LOW;
        }
        return PRIORITY_HIGH;
    }

    public static int cycleStockLimit(int current) {
        int clamped = clampStockLimit(current);
        int index = 0;
        for (int i = 0; i < STOCK_LIMITS.length; i++) {
            if (STOCK_LIMITS[i] == clamped) {
                index = i;
                break;
            }
        }
        return STOCK_LIMITS[(index + 1) % STOCK_LIMITS.length];
    }

    /**
     * How many of {@code requestedAmount} may still enter given the current
     * stock already present in the destination and its buffer.
     */
    public static int allowedToInsert(int currentStock, int stockLimit, int requestedAmount) {
        if (requestedAmount <= 0) {
            return 0;
        }
        int limit = clampStockLimit(stockLimit);
        if (limit <= 0) {
            return requestedAmount;
        }
        int remaining = limit - Math.max(0, currentStock);
        if (remaining <= 0) {
            return 0;
        }
        return Math.min(requestedAmount, remaining);
    }

    public static boolean isStockSatisfied(int currentStock, int stockLimit) {
        int limit = clampStockLimit(stockLimit);
        return limit > 0 && currentStock >= limit;
    }
}
