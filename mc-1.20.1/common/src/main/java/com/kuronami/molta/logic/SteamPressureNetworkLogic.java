package com.kuronami.molta.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure rules for the segment Pool steam-pressure network.
 * No Minecraft references: volumes and amounts are millibuckets,
 * pressures are integer millibars, fluids are registry id strings
 * (empty string means empty).
 *
 * <p>One connected segment is the single source of truth: its rated
 * volume {@code V} and stored amount {@code S} define the pressure
 * {@code P = S * P_base / V}. Steam pools compress to 1.5x rated
 * volume; other fluids stop at 1.0x. Every split, merge, load and
 * unload moves volume and amount together so {@code S / V} is
 * conserved exactly.</p>
 */
public final class SteamPressureNetworkLogic {

    public static final long PIPE_VOLUME_MB = 1_000;
    public static final long TANK_BLOCK_VOLUME_MB = 8_000;
    public static final long PRESSURE_DRUM_VOLUME_MB = 96_000;
    public static final int MAX_SEGMENT_BLOCKS = 512;

    public static final int NORMAL_BASE_MBAR = 6_000;
    public static final int SUPERHEATED_BASE_MBAR = 8_000;

    public static final int OVERPRESSURE_ENTER_NORMAL_MBAR = 8_500;
    public static final int OVERPRESSURE_EXIT_NORMAL_MBAR = 8_000;
    public static final int OVERPRESSURE_ENTER_SUPER_MBAR = 11_000;
    public static final int OVERPRESSURE_EXIT_SUPER_MBAR = 10_500;

    public static final int RELIEF_DEFAULT_NORMAL_MBAR = 8_200;
    public static final int RELIEF_DEFAULT_SUPER_MBAR = 10_500;
    public static final int RELIEF_MAX_RATE_MB_PER_TICK = 600;

    public static final int REGULATOR_OPEN_NORMAL_MBAR = 8_200;
    public static final int REGULATOR_OPEN_SUPER_MBAR = 10_500;

    /** Ticks without any boiler/source report before the supply rating starts fading. */
    public static final int SUPPLY_TTL_TICKS = 40;
    /** Millibars the tracked supply rating loses per tick once stale. */
    public static final int SUPPLY_DECAY_MBAR_PER_TICK = 150;

    public static final int WASTE_HEAT_BOILER_SUPPLY_MBAR = 4_500;
    public static final int MAGMA_CORE_SUPPLY_MBAR = 10_000;
    public static final int MAGMA_CORE_BOOST_SUPPLY_MBAR = 11_500;

    public static final int VENT_BLEED_MB_PER_TICK = 40;
    public static final int WHISTLE_COOLDOWN_TICKS = 120;

    public static final int REGULATOR_MAX_TRANSFER_MB_PER_TICK = 800;

    public static final int GREAT_FORGE_IMPACT_BASE_MB = 3_200;
    public static final int GREAT_FORGE_IMPACT_MAX_MB = 6_400;

    private SteamPressureNetworkLogic() {
    }

    public enum BoilerKind {
        STEAM_BOILER,
        MAGMA_BOILER,
        HIGH_PRESSURE_BOILER,
        MAGMA_CORE
    }

    /** One block of a segment: its position key and rated volume. */
    public record MemberVolume(long posKey, int ratedVolumeMb) {
        public MemberVolume {
            ratedVolumeMb = Math.max(0, ratedVolumeMb);
        }
    }

    /**
     * Immutable snapshot of one segment pool. An amount of zero always
     * clears the fluid id; amount is never clamped to capacity here so
     * conservation proofs stay exact (operations enforce capacities).
     */
    public record PoolState(String fluidId, boolean compressibleSteam, boolean superheated,
                            long ratedVolumeMb, long amountMb) {
        public PoolState {
            fluidId = fluidId == null ? "" : fluidId;
            ratedVolumeMb = Math.max(0, ratedVolumeMb);
            amountMb = Math.max(0, amountMb);
            if (amountMb == 0) {
                fluidId = "";
            }
        }

        public static PoolState empty() {
            return new PoolState("", false, false, 0, 0);
        }

        public boolean isEmpty() {
            return amountMb <= 0;
        }

        public long maxAmountMb() {
            return SteamPressureNetworkLogic.maxPoolAmount(ratedVolumeMb, compressibleSteam);
        }

        public int pressureMbar() {
            return SteamPressureNetworkLogic.pressureMbar(amountMb, ratedVolumeMb, superheated);
        }

        public double pressureBar() {
            return SteamPressureNetworkLogic.pressureBar(amountMb, ratedVolumeMb, superheated);
        }
    }

    /** Result of unloading one member: remaining pool and the saved share. */
    public record UnloadResult(PoolState remainingPool, int savedShareMb) {
    }

    /** Result of loading one member: merged pool and the rejected leftover. */
    public record LoadResult(PoolState pool, int leftoverMb) {
    }

    /** Reference pressure at rated volume: 6.0 BAR normal, 8.0 BAR superheated. */
    public static int baseMbar(boolean superheated) {
        return superheated ? SUPERHEATED_BASE_MBAR : NORMAL_BASE_MBAR;
    }

    /** Compressed pressure ceiling: 9.0 BAR normal, 12.0 BAR superheated. */
    public static int maxPressureMbar(boolean superheated) {
        int base = baseMbar(superheated);
        return base + base / 2;
    }

    /**
     * Maximum amount a pool of the rated volume can hold: 1.5x for
     * compressible steam, 1.0x for incompressible fluids.
     */
    public static long maxPoolAmount(long ratedVolumeMb, boolean compressibleSteam) {
        if (ratedVolumeMb <= 0) {
            return 0;
        }
        return compressibleSteam ? ratedVolumeMb + ratedVolumeMb / 2 : ratedVolumeMb;
    }

    /**
     * Residual pressure from stored steam alone when no supply source is active:
     * proportional to fill ratio up to {@link #baseMbar(boolean)} (6.0 BAR normal,
     * 8.0 BAR superheated), at least 1 mbar while any steam remains so consumers
     * can drain tanks/drums completely, and 0 when empty.
     */
    public static int storedPressureMbar(long totalSteamMb, long ratedVolumeMb, boolean superheated) {
        if (ratedVolumeMb <= 0 || totalSteamMb <= 0) {
            return 0;
        }
        int base = baseMbar(superheated);
        long raw = (totalSteamMb * base) / ratedVolumeMb;
        return (int) Math.min(base, Math.max(1L, raw));
    }

    /**
     * Segment pressure in the supply/load model. Active sources govern the
     * operating pressure via {@code supplyRatedMbar} (so steady lines never
     * dilute with pipe count and low-tier boilers keep their 4.5/5.8 BAR rating);
     * once supply stops ({@code supplyRatedMbar <= 0}), residual stored pressure
     * ({@link #storedPressureMbar}) sustains consumers until the pool empties.
     * When demand exceeds supply, over-demand lowers pressure smoothly,
     * attenuated by the actual stored steam amount so full drums damp bursts
     * while nearly-empty drums sag. A relief valve can cap reported pressure.
     */
    public static int networkPressureMbar(long totalSteamMb, long ratedVolumeMb, boolean superheated,
                                          int supplyRatedMbar, long tickSupplyMb, long tickDemandMb,
                                          int pressureCapMbar) {
        if (ratedVolumeMb <= 0 || totalSteamMb <= 0) {
            return 0;
        }
        int ceiling = maxPressureMbar(superheated);
        int pressure = supplyRatedMbar > 0
                ? Math.min(supplyRatedMbar, ceiling)
                : storedPressureMbar(totalSteamMb, ratedVolumeMb, superheated);
        long supply = Math.max(0L, tickSupplyMb);
        long demand = Math.max(0L, tickDemandMb);
        if (demand > supply) {
            long deficit = demand - supply;
            double overload = deficit / (double) demand;
            double buffer = Math.min(1.0, deficit / (double) Math.max(1L, totalSteamMb));
            pressure = (int) Math.round(pressure - pressure * overload * buffer);
        }
        if (pressureCapMbar > 0) {
            pressure = Math.min(pressure, pressureCapMbar);
        }
        return Math.max(0, Math.min(ceiling, pressure));
    }

    /** Actual segment pressure in millibars using the reference supplied rating (no load, no cap). */
    public static int pressureMbar(long totalSteamMb, long ratedVolumeMb, boolean superheated) {
        return networkPressureMbar(totalSteamMb, ratedVolumeMb, superheated,
                baseMbar(superheated), 0, 0, 0);
    }

    public static double pressureBar(long totalSteamMb, long ratedVolumeMb, boolean superheated) {
        return pressureMbar(totalSteamMb, ratedVolumeMb, superheated) / 1000.0;
    }

    public static int pressureMbar(PoolState pool) {
        if (pool == null) {
            return 0;
        }
        return pressureMbar(pool.amountMb(), pool.ratedVolumeMb(), pool.superheated());
    }

    public static double pressureBar(PoolState pool) {
        return pressureMbar(pool) / 1000.0;
    }

    /** Amount that brings a pool of the rated volume exactly to the target pressure. */
    public static long targetAmountMb(long ratedVolumeMb, int targetPressureMbar, boolean superheated) {
        if (ratedVolumeMb <= 0 || targetPressureMbar <= 0) {
            return 0;
        }
        return (targetPressureMbar * ratedVolumeMb) / baseMbar(superheated);
    }

    /**
     * Splits a total amount over members in volume order. Each member
     * gets the floor of its volume share; the remainder is handed out
     * one millibucket at a time from the front, never past a member
     * capacity. The shares always add up to
     * {@code min(totalAmount, maxPoolAmount(sum of volumes))} for any
     * pool whose per-member capacities can hold that total.
     */
    public static long[] allocateShares(long totalAmount, long[] orderedVolumes, boolean compressibleSteam) {
        if (orderedVolumes == null || orderedVolumes.length == 0) {
            return new long[0];
        }
        long[] shares = new long[orderedVolumes.length];
        long volumeTotal = 0;
        for (long volume : orderedVolumes) {
            volumeTotal += Math.max(0, volume);
        }
        if (volumeTotal <= 0 || totalAmount <= 0) {
            return shares;
        }
        long target = Math.min(totalAmount, maxPoolAmount(volumeTotal, compressibleSteam));
        long sum = 0;
        for (int i = 0; i < orderedVolumes.length; i++) {
            long volume = Math.max(0, orderedVolumes[i]);
            long raw = (target * volume) / volumeTotal;
            shares[i] = Math.min(raw, maxPoolAmount(volume, compressibleSteam));
            sum += shares[i];
        }
        long remainder = target - sum;
        while (remainder > 0) {
            boolean progressed = false;
            for (int i = 0; i < orderedVolumes.length && remainder > 0; i++) {
                long volume = Math.max(0, orderedVolumes[i]);
                if (shares[i] < maxPoolAmount(volume, compressibleSteam)) {
                    shares[i]++;
                    remainder--;
                    progressed = true;
                }
            }
            if (!progressed) {
                break;
            }
        }
        return shares;
    }

    /**
     * Removes one member from a pool. The member volume and its volume
     * share leave together, so the remaining pool keeps the same
     * amount-to-volume ratio and the pressure cannot jump. Unloading
     * the last block saves the entire remaining amount.
     */
    public static UnloadResult unloadMember(PoolState pool, int memberVolumeMb) {
        if (pool == null) {
            return new UnloadResult(PoolState.empty(), 0);
        }
        int member = Math.max(0, memberVolumeMb);
        if (member <= 0 || pool.ratedVolumeMb() <= 0) {
            return new UnloadResult(pool, 0);
        }
        long saved;
        if (member >= pool.ratedVolumeMb()) {
            saved = pool.amountMb();
        } else {
            long raw = (pool.amountMb() * member) / pool.ratedVolumeMb();
            saved = Math.min(raw, maxPoolAmount(member, pool.compressibleSteam()));
        }
        long remainingVolume = Math.max(0, pool.ratedVolumeMb() - member);
        long remainingAmount = Math.max(0, pool.amountMb() - saved);
        if (remainingVolume <= 0) {
            remainingVolume = 0;
            remainingAmount = 0;
            saved = pool.amountMb();
        }
        PoolState remaining = new PoolState(pool.fluidId(), pool.compressibleSteam(),
                pool.superheated(), remainingVolume, remainingAmount);
        int savedShare = (int) Math.min(saved, Integer.MAX_VALUE);
        return new UnloadResult(remaining, savedShare);
    }

    /**
     * Adds one member (volume plus its saved share) to a pool. An empty
     * pool adopts the incoming fluid identity. A different fluid is
     * rejected whole: the pool is returned unchanged and the full share
     * comes back as leftover. Any share past the pool capacity is
     * clamped and also returned as leftover.
     */
    public static LoadResult loadMember(PoolState existingPool, int memberVolumeMb, int loadedShareMb,
                                        String fluidId, boolean compressibleSteam, boolean superheated) {
        PoolState existing = existingPool == null ? PoolState.empty() : existingPool;
        int member = Math.max(0, memberVolumeMb);
        int loaded = Math.max(0, loadedShareMb);
        if (member <= 0) {
            return new LoadResult(existing, loaded);
        }
        if (existing.isEmpty()) {
            long newVolume = existing.ratedVolumeMb() + member;
            long room = Math.max(0, maxPoolAmount(newVolume, compressibleSteam) - existing.amountMb());
            long accepted = Math.min(loaded, room);
            long newAmount = existing.amountMb() + accepted;
            String adopted = newAmount > 0 ? (fluidId == null ? "" : fluidId) : "";
            PoolState merged = new PoolState(adopted, compressibleSteam, superheated, newVolume, newAmount);
            return new LoadResult(merged, (int) (loaded - accepted));
        }
        String incoming = fluidId == null ? "" : fluidId;
        if (!incoming.isEmpty() && !incoming.equals(existing.fluidId())) {
            return new LoadResult(existing, loaded);
        }
        long newVolume = existing.ratedVolumeMb() + member;
        long room = Math.max(0, maxPoolAmount(newVolume, existing.compressibleSteam()) - existing.amountMb());
        long accepted = Math.min(loaded, room);
        long newAmount = existing.amountMb() + accepted;
        PoolState merged = new PoolState(existing.fluidId(), existing.compressibleSteam(),
                existing.superheated(), newVolume, newAmount);
        return new LoadResult(merged, (int) (loaded - accepted));
    }

    /**
     * Merges pools that hold the same fluid (empty pools merge into
     * any). Volumes and amounts add up exactly. Pools with a different
     * fluid than the first non-empty pool are left out.
     */
    public static PoolState mergePools(List<PoolState> pools) {
        if (pools == null || pools.isEmpty()) {
            return PoolState.empty();
        }
        PoolState dominant = null;
        for (PoolState pool : pools) {
            if (pool != null && !pool.fluidId().isEmpty()) {
                dominant = pool;
                break;
            }
        }
        long volume = 0;
        long amount = 0;
        for (PoolState pool : pools) {
            if (pool == null) {
                continue;
            }
            if (dominant != null && !pool.fluidId().isEmpty()
                    && !pool.fluidId().equals(dominant.fluidId())) {
                continue;
            }
            volume += pool.ratedVolumeMb();
            amount += pool.amountMb();
        }
        if (dominant == null) {
            return new PoolState("", false, false, volume, 0);
        }
        return new PoolState(dominant.fluidId(), dominant.compressibleSteam(),
                dominant.superheated(), volume, amount);
    }

    /**
     * Splits a pool over partition volumes. Amounts follow the same
     * volume-share rule as {@link #allocateShares}, so the parts add
     * back up to the original amount exactly.
     */
    public static List<PoolState> splitPool(PoolState pool, long[] partitionVolumes) {
        if (pool == null || partitionVolumes == null || partitionVolumes.length == 0) {
            return List.of();
        }
        long[] shares = allocateShares(pool.amountMb(), partitionVolumes, pool.compressibleSteam());
        List<PoolState> parts = new ArrayList<>(partitionVolumes.length);
        for (int i = 0; i < partitionVolumes.length; i++) {
            long volume = Math.max(0, partitionVolumes[i]);
            parts.add(new PoolState(pool.fluidId(), pool.compressibleSteam(),
                    pool.superheated(), volume, shares[i]));
        }
        return List.copyOf(parts);
    }

    /**
     * Boiler rated supply pressure in millibars. This is the pressure a
     * running boiler presents to the connected steam network (the maximum of
     * all connected sources wins). Normal boilers stay at or below 7.0 / 8.0
     * BAR so ordinary hookups never overpressure; the overdrive bypass
     * raises a normal boiler to 9.0 BAR and a magma boiler to 9.2 BAR. The
     * high-pressure boiler runs 7.5 BAR normal, 9.5 BAR superheated, and
     * 11.5 BAR with the overdrive bypass. The magma core runs 10.0 BAR
     * superheated, 11.5 BAR boosted.
     */
    public static int boilerSupplyPressureMbar(BoilerKind kind, int bellowsCount, int hpHeight,
                                               boolean superheated, boolean overdriveBypass, boolean auxBurnerLit) {
        int bellows = Math.max(0, Math.min(2, bellowsCount));
        BoilerKind effective = kind == null ? BoilerKind.STEAM_BOILER : kind;
        boolean boost = overdriveBypass || auxBurnerLit;
        return switch (effective) {
            case STEAM_BOILER -> boost ? 9_000 : switch (bellows) {
                case 0 -> 4_500;
                case 1 -> 5_800;
                default -> 7_000;
            };
            case MAGMA_BOILER -> boost ? 9_200 : switch (bellows) {
                case 0 -> 5_500;
                case 1 -> 6_800;
                default -> 8_000;
            };
            case HIGH_PRESSURE_BOILER -> boost ? 11_500 : (superheated ? 9_500 : 7_500);
            case MAGMA_CORE -> boost ? MAGMA_CORE_BOOST_SUPPLY_MBAR : MAGMA_CORE_SUPPLY_MBAR;
        };
    }

    /** Backwards-compatible name for the boiler rated supply pressure. */
    public static int boilerPressureCapMbar(BoilerKind kind, int bellowsCount, int hpHeight,
                                            boolean superheated, boolean overdriveBypass, boolean auxBurnerLit) {
        return boilerSupplyPressureMbar(kind, bellowsCount, hpHeight, superheated, overdriveBypass, auxBurnerLit);
    }

    /** Magnitude of the magma core supply rating at the given output boost state. */
    public static int magmaCoreSupplyPressureMbar(boolean boosted) {
        return boosted ? MAGMA_CORE_BOOST_SUPPLY_MBAR : MAGMA_CORE_SUPPLY_MBAR;
    }

    /**
     * Amount a boiler pushes in one tick. In the supply/load model the rated
     * pressure is the operating point rather than a stop valve: a running
     * boiler keeps supplying its output and the pool capacity/relief valve
     * bounds the stored steam.
     */
    public static int computeBoilerPushMb(int baseOutputMb, int currentPressureMbar, int capPressureMbar) {
        if (baseOutputMb <= 0 || capPressureMbar <= 0) {
            return 0;
        }
        return baseOutputMb;
    }

    /**
     * Amount a consumer draws at the given pressure: proportional to
     * pressure against the reference (4.0 BAR normal, 6.0 BAR
     * superheated), at least 1 mB while any pressure remains, never
     * more than the demand.
     */
    public static int computeConsumerDrawMb(int demandMb, int currentPressureMbar, boolean superheated) {
        if (demandMb <= 0 || currentPressureMbar <= 0) {
            return 0;
        }
        int reference = superheated ? 6_000 : 4_000;
        long drawn = Math.round(demandMb * (currentPressureMbar / (double) reference));
        long bounded = Math.max(1, drawn);
        return (int) Math.min(demandMb, bounded);
    }

    /** One great forge press impact: 3,200 mB at one batch, scaling linearly to 6,400 mB at eight. */
    public static int greatForgePressImpactDrawMb(int parallelBatch) {
        if (parallelBatch <= 0) {
            return 0;
        }
        int batch = Math.min(8, parallelBatch);
        return GREAT_FORGE_IMPACT_BASE_MB
                + (batch - 1) * (GREAT_FORGE_IMPACT_MAX_MB - GREAT_FORGE_IMPACT_BASE_MB) / 7;
    }

    /**
     * Overpressure vent hysteresis: venting starts above 8.5 BAR
     * (11.0 BAR superheated) and continues while pressure stays above
     * 8.0 BAR (10.5 BAR superheated) — i.e. until the supply rating decays
     * or stored steam runs out — so the state cannot chatter.
     */
    public static boolean nextOverpressureState(boolean currentlyVenting, int currentPressureMbar, boolean superheated) {
        int enter = superheated ? OVERPRESSURE_ENTER_SUPER_MBAR : OVERPRESSURE_ENTER_NORMAL_MBAR;
        int exit = superheated ? OVERPRESSURE_EXIT_SUPER_MBAR : OVERPRESSURE_EXIT_NORMAL_MBAR;
        return currentlyVenting ? currentPressureMbar > exit : currentPressureMbar > enter;
    }

    /**
     * Relief valve bleed for one tick in the supply/load model. Below or at
     * the threshold the valve returns 0 (not a single millibucket is drained).
     * Above the threshold the minimal bleed trims the inventory above the
     * threshold's share of the rated volume; the valve also clamps the
     * segment pressure at the threshold.
     */
    public static int computeReliefBleedMb(PoolState pool, int thresholdMbar, int maxRateMbPerTick,
                                           int supplyRatedMbar, long tickSupplyMb, long tickDemandMb) {
        if (pool == null || pool.ratedVolumeMb() <= 0 || maxRateMbPerTick <= 0 || thresholdMbar <= 0
                || supplyRatedMbar <= 0 || pool.amountMb() <= 0) {
            return 0;
        }
        int raw = networkPressureMbar(pool.amountMb(), pool.ratedVolumeMb(), pool.superheated(),
                supplyRatedMbar, tickSupplyMb, tickDemandMb, 0);
        if (raw <= thresholdMbar) {
            return 0;
        }
        long target = (long) Math.min(Long.MAX_VALUE,
                ((long) thresholdMbar * pool.ratedVolumeMb()) / supplyRatedMbar);
        long excess = pool.amountMb() - target;
        if (excess <= 0) {
            return 0;
        }
        return (int) Math.min(excess, (long) maxRateMbPerTick);
    }

    /** Legacy pool-only overload: uses the pool's reference supply rating. */
    public static int computeReliefBleedMb(PoolState pool, int thresholdMbar, int maxRateMbPerTick) {
        if (pool == null) {
            return 0;
        }
        return computeReliefBleedMb(pool, thresholdMbar, maxRateMbPerTick,
                baseMbar(pool.superheated()), 0, 0);
    }

    /**
     * Regulator transfer for one tick: when the downstream pool sits
     * below its target pressure and the fluids are compatible (empty
     * downstream, or the same fluid), move the smallest of the missing
     * amount, the upstream amount and the rate limit.
     */
    public static int computeRegulatorTransferMb(PoolState upstream, PoolState downstream,
                                                 int targetDownstreamMbar, int maxTransferMbPerTick) {
        if (upstream == null || downstream == null || maxTransferMbPerTick <= 0
                || targetDownstreamMbar <= 0 || upstream.amountMb() <= 0
                || downstream.ratedVolumeMb() <= 0 || upstream.fluidId().isEmpty()) {
            return 0;
        }
        boolean downstreamEmpty = downstream.isEmpty() || downstream.fluidId().isEmpty();
        if (!downstreamEmpty && !downstream.fluidId().equals(upstream.fluidId())) {
            return 0;
        }
        boolean downstreamSuperheated = downstreamEmpty ? upstream.superheated() : downstream.superheated();
        int reference = baseMbar(downstreamSuperheated);
        long target = targetAmountMb(downstream.ratedVolumeMb(), targetDownstreamMbar, downstreamSuperheated);
        // In the supply model the downstream pressure is governed by the
        // passed supply rating; the inventory target still uses the detent
        // ratio against the reference base.
        long missing = target - downstream.amountMb();
        if (missing <= 0) {
            // A downstream pool that already reads at/above the cap needs nothing.
            return 0;
        }
        long moved = Math.min(missing, Math.min(upstream.amountMb(), (long) maxTransferMbPerTick));
        return (int) Math.min(moved, Integer.MAX_VALUE);
    }
}
