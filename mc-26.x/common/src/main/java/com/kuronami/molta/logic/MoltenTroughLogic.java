package com.kuronami.molta.logic;

/**
 * Pure transfer rules for the open molten trough and batch spout.
 * No Minecraft references: amounts are millibuckets and fluids are
 * identified by registry id strings (empty string means empty).
 */
public final class MoltenTroughLogic {

    public static final int TROUGH_CAPACITY_MB = 1152;
    public static final int TRANSFER_PER_STEP_MB = 72;
    public static final int FLOW_HOLD_TICKS = 24;
    public static final int LIT_HYSTERESIS_TICKS = 40;
    public static final int SPOUT_CAPACITY_MB = 288;
    public static final int SPOUT_BATCH_THRESHOLD_MB = 144;
    public static final int SPOUT_STALE_TICKS = 10;
    public static final int SPOUT_POUR_RATE_MB_PER_TICK = 12;
    public static final int SPOUT_MAX_DROP_BLOCKS = 5;
    public static final int MIN_HOT_TEMPERATURE = 1000;

    private MoltenTroughLogic() {
    }

    /** Immutable snapshot of one tank for a pure transfer step. */
    public record TankState(String fluidId, int amount, int capacity, boolean loaded) {
        public TankState {
            fluidId = fluidId == null ? "" : fluidId;
            capacity = Math.max(0, capacity);
            amount = Math.max(0, Math.min(amount, capacity));
            if (amount == 0) {
                fluidId = "";
            }
        }

        public static TankState empty(int capacity) {
            return new TankState("", 0, capacity, true);
        }

        public static TankState empty(int capacity, boolean loaded) {
            return new TankState("", 0, capacity, loaded);
        }

        public boolean isEmpty() {
            return amount <= 0 || fluidId.isEmpty();
        }

        public int freeCapacity() {
            return Math.max(0, capacity - amount);
        }

        public TankState withAmount(int newAmount) {
            int clamped = Math.max(0, Math.min(newAmount, capacity));
            return new TankState(clamped == 0 ? "" : fluidId, clamped, capacity, loaded);
        }
    }

    /** Result of one pure transfer step; moved is conserved between source and destination. */
    public record MoveResult(TankState source, TankState destination, int moved) {
    }

    /** Two tanks can share fluid when either is empty or both hold the same fluid. */
    public static boolean canMix(TankState a, TankState b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.isEmpty() || b.isEmpty()) {
            return true;
        }
        return a.fluidId().equals(b.fluidId());
    }

    /**
     * Amount moved by one equalization step from source to destination:
     * half the difference, clamped to the per-step rate, the source
     * amount and the destination free space. Zero when either side is
     * unloaded or the fluids cannot mix.
     */
    public static int equalizeAmount(TankState source, TankState destination) {
        if (source == null || destination == null) {
            return 0;
        }
        if (!source.loaded() || !destination.loaded()) {
            return 0;
        }
        if (!canMix(source, destination)) {
            return 0;
        }
        int diff = source.amount() - destination.amount();
        if (diff <= 0) {
            return 0;
        }
        int half = diff / 2;
        return Math.min(TRANSFER_PER_STEP_MB, Math.min(half, Math.min(source.amount(), destination.freeCapacity())));
    }

    /** One equalization step; the returned total amount equals the input total. */
    public static MoveResult stepEqualize(TankState source, TankState destination) {
        int moved = equalizeAmount(source, destination);
        if (moved <= 0) {
            return new MoveResult(source, destination, 0);
        }
        TankState newSource = source.withAmount(source.amount() - moved);
        String fluidId = source.isEmpty() ? destination.fluidId() : source.fluidId();
        TankState newDestination = new TankState(fluidId, destination.amount() + moved,
                destination.capacity(), destination.loaded());
        return new MoveResult(newSource, newDestination, moved);
    }

    /**
     * One spout-priority transfer step: up to the per-step rate moves
     * whenever the fluids can mix, regardless of the destination level.
     */
    public static MoveResult stepToSpout(TankState source, TankState destination) {
        if (source == null || destination == null) {
            return new MoveResult(source, destination, 0);
        }
        if (!source.loaded() || !destination.loaded()) {
            return new MoveResult(source, destination, 0);
        }
        if (!canMix(source, destination)) {
            return new MoveResult(source, destination, 0);
        }
        int moved = Math.min(TRANSFER_PER_STEP_MB,
                Math.min(source.amount(), destination.freeCapacity()));
        if (moved <= 0) {
            return new MoveResult(source, destination, 0);
        }
        TankState newSource = source.withAmount(source.amount() - moved);
        String fluidId = source.isEmpty() ? destination.fluidId() : source.fluidId();
        TankState newDestination = new TankState(fluidId, destination.amount() + moved,
                destination.capacity(), destination.loaded());
        return new MoveResult(newSource, newDestination, moved);
    }

    /**
     * Advances the flow-hold countdown. A flow event restarts it at
     * {@link #FLOW_HOLD_TICKS}; otherwise it counts down to -1 (stopped).
     */
    public static int tickFlowHold(int remaining, boolean flowed) {
        if (flowed) {
            return FLOW_HOLD_TICKS;
        }
        return Math.max(-1, remaining - 1);
    }

    public static boolean isFlowHoldActive(int remaining) {
        return remaining > 0;
    }

    /** Ticks since the tank last held fluid: 0 while hot, counting up afterwards. */
    public static int nextTicksSinceHot(boolean hotNow, int previous) {
        if (hotNow) {
            return 0;
        }
        return Math.max(0, previous) + 1;
    }

    /**
     * Lit hysteresis: lights immediately while hot, stays lit for
     * {@link #LIT_HYSTERESIS_TICKS} after the fluid runs out, then goes dark.
     */
    public static boolean updateLit(boolean currentLit, boolean hotNow, int ticksSinceHot) {
        if (hotNow) {
            return true;
        }
        if (!currentLit) {
            return false;
        }
        return ticksSinceHot < LIT_HYSTERESIS_TICKS;
    }

    /**
     * A trough gate opens while its own block is powered or, for a gate shared
     * with an adjacent trough, while the neighbouring trough is powered.
     */
    public static boolean isRedstoneGateOpen(boolean selfPowered, boolean neighborTroughPowered) {
        return selfPowered || neighborTroughPowered;
    }

    /**
     * A spout batch starts at the threshold, or with any residual amount
     * once inflow has been stale for {@link #SPOUT_STALE_TICKS}.
     */
    public static boolean shouldStartSpoutBatch(int bufferAmount, int ticksSinceInflow) {
        if (bufferAmount <= 0) {
            return false;
        }
        return bufferAmount >= SPOUT_BATCH_THRESHOLD_MB || ticksSinceInflow >= SPOUT_STALE_TICKS;
    }
}
