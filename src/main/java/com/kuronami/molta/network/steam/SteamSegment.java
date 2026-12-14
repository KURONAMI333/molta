package com.kuronami.molta.network.steam;

import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic.PoolState;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One connected pool segment: the single source of truth for a linked
 * run of pipes (and open valves). Rated volume {@code V} and stored
 * amount {@code S} live here only; member block entities keep nothing
 * but a saved share for NBT while unloaded.
 *
 * <p>Steam pools compress to {@code 1.5 * V}; every other fluid stops
 * at {@code 1.0 * V}. Pressure follows
 * {@code P = S * P_base / V} with integer millibar arithmetic delegated
 * to {@link SteamPressureNetworkLogic}.</p>
 */
public class SteamSegment {

    /** Coordinate order used for exact share allocation (x, then y, then z). */
    public static final Comparator<BlockPos> POS_ORDER = Comparator
            .comparingInt((BlockPos pos) -> pos.getX())
            .thenComparingInt(pos -> pos.getY())
            .thenComparingInt(pos -> pos.getZ());

    private FluidStack fluidTemplate = FluidStack.EMPTY;
    private long ratedVolumeMb;
    private long amountMb;
    private boolean compressibleSteam;
    private boolean superheated;
    private final LinkedHashMap<BlockPos, Integer> memberVolumes = new LinkedHashMap<>();
    private boolean overpressured;
    private long lastWhistleTick = -SteamPressureNetworkLogic.WHISTLE_COOLDOWN_TICKS;

    private long shareVersion;
    private long cachedShareVersion = -1;
    private Map<BlockPos, FluidStack> cachedShares = Map.of();

    public SteamSegment() {
    }

    public SteamSegment(@Nullable FluidStack template, boolean compressibleSteam, boolean superheated,
                        long ratedVolumeMb, long amountMb) {
        this.ratedVolumeMb = Math.max(0, ratedVolumeMb);
        this.amountMb = Math.max(0, amountMb);
        if (this.amountMb > 0 && template != null && !template.isEmpty()) {
            this.fluidTemplate = template.copy();
            this.compressibleSteam = compressibleSteam;
            this.superheated = superheated;
        } else {
            this.amountMb = 0;
            this.fluidTemplate = FluidStack.EMPTY;
            this.compressibleSteam = false;
            this.superheated = false;
        }
    }

    public static boolean isSteamFluid(@Nullable Fluid fluid) {
        return fluid != null && (fluid == ModFluids.STEAM.get() || fluid == ModFluids.STEAM_FLOWING.get()
                || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid == ModFluids.SUPERHEATED_STEAM_FLOWING.get());
    }

    public static boolean isSuperheatedFluid(@Nullable Fluid fluid) {
        return fluid != null && (fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid == ModFluids.SUPERHEATED_STEAM_FLOWING.get());
    }

    /** Registry id of a fluid stack, empty string when empty or unregistered. */
    public static String fluidIdOf(@Nullable FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        var key = BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return key == null ? "" : key.toString();
    }

    public void addMember(BlockPos pos, int volumeMb) {
        Objects.requireNonNull(pos, "pos");
        BlockPos key = pos.immutable();
        memberVolumes.put(key, Math.max(0, volumeMb));
        long sum = 0L;
        for (int v : memberVolumes.values()) {
            sum += v;
        }
        this.ratedVolumeMb = sum;
        bumpShares();
    }

    public boolean contains(BlockPos pos) {
        return memberVolumes.containsKey(pos);
    }

    public int memberVolume(BlockPos pos) {
        return memberVolumes.getOrDefault(pos, 0);
    }

    public Set<BlockPos> members() {
        return Set.copyOf(memberVolumes.keySet());
    }

    public Map<BlockPos, Integer> memberVolumes() {
        return Map.copyOf(memberVolumes);
    }

    /** Member positions in allocation order. */
    public List<BlockPos> sortedMembers() {
        List<BlockPos> sorted = new ArrayList<>(memberVolumes.keySet());
        sorted.sort(POS_ORDER);
        return sorted;
    }

    public long ratedVolumeMb() {
        return ratedVolumeMb;
    }

    public long amountMb() {
        return amountMb;
    }

    public boolean isCompressibleSteam() {
        return compressibleSteam;
    }

    public boolean isSuperheated() {
        return superheated;
    }

    public boolean isOverpressured() {
        return overpressured;
    }

    public void setOverpressured(boolean overpressured) {
        this.overpressured = overpressured;
    }

    public long lastWhistleTick() {
        return lastWhistleTick;
    }

    public void setLastWhistleTick(long lastWhistleTick) {
        this.lastWhistleTick = lastWhistleTick;
    }

    public FluidStack getFluidTemplate() {
        return fluidTemplate.isEmpty() ? FluidStack.EMPTY : fluidTemplate.copy();
    }

    /** Pool contents as one stack (amount capped at int range for display). */
    public FluidStack getFluid() {
        if (amountMb <= 0 || fluidTemplate.isEmpty()) {
            return FluidStack.EMPTY;
        }
        return fluidTemplate.copyWithAmount((int) Math.min(amountMb, Integer.MAX_VALUE));
    }

    /** Registry id of the locked fluid, empty when the pool is empty. */
    public String fluidId() {
        return fluidIdOf(fluidTemplate);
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

    public PoolState toPoolState() {
        return new PoolState(fluidId(), compressibleSteam, superheated, ratedVolumeMb, amountMb);
    }

    /**
     * Applies the remaining pool after one member left through
     * {@link SteamPressureNetworkLogic#unloadMember}: volume and share
     * leave together so the amount-to-volume ratio cannot jump.
     */
    public void applyPoolAfterUnload(PoolState remaining, BlockPos removedPos) {
        memberVolumes.remove(removedPos);
        ratedVolumeMb = remaining.ratedVolumeMb();
        amountMb = remaining.amountMb();
        if (amountMb <= 0) {
            clearFluidLock();
        }
        bumpShares();
    }

    private void clearFluidLock() {
        fluidTemplate = FluidStack.EMPTY;
        compressibleSteam = false;
        superheated = false;
        overpressured = false;
    }

    private void refreshOverpressure() {
        if (compressibleSteam) {
            overpressured = SteamPressureNetworkLogic.nextOverpressureState(
                    overpressured, pressureMbar(), superheated);
        }
    }

    /**
     * Fills the pool, capped per call at {@code maxRateMb}. An empty pool
     * locks to the first fluid; steam compresses to 1.5x rated volume,
     * everything else to 1.0x.
     */
    public int fill(FluidStack resource, IFluidHandler.FluidAction action, int maxRateMb) {
        if (resource == null || resource.isEmpty() || maxRateMb <= 0 || ratedVolumeMb <= 0) {
            return 0;
        }
        boolean steam = isSteamFluid(resource.getFluid());
        boolean sup = isSuperheatedFluid(resource.getFluid());
        if (!fluidTemplate.isEmpty() && !fluidTemplate.isFluidEqual(resource)) {
            return 0;
        }
        long capacity = fluidTemplate.isEmpty()
                ? SteamPressureNetworkLogic.maxPoolAmount(ratedVolumeMb, steam)
                : maxAmountMb();
        long accepted = Math.min(Math.min((long) resource.getAmount(), maxRateMb),
                Math.max(0, capacity - amountMb));
        if (accepted <= 0) {
            return 0;
        }
        if (action.execute()) {
            if (fluidTemplate.isEmpty()) {
                fluidTemplate = resource.copy();
                compressibleSteam = steam;
                superheated = sup;
            }
            amountMb += accepted;
            bumpShares();
            refreshOverpressure();
        }
        return (int) accepted;
    }

    public FluidStack drain(int maxDrain, IFluidHandler.FluidAction action, int maxRateMb) {
        if (amountMb <= 0 || fluidTemplate.isEmpty() || maxDrain <= 0 || maxRateMb <= 0) {
            return FluidStack.EMPTY;
        }
        long amount = Math.min(Math.min((long) maxDrain, maxRateMb), amountMb);
        return drainAmount(amount, action);
    }

    public FluidStack drain(FluidStack resource, IFluidHandler.FluidAction action, int maxRateMb) {
        if (resource == null || resource.isEmpty() || amountMb <= 0 || fluidTemplate.isEmpty()
                || maxRateMb <= 0 || !fluidTemplate.isFluidEqual(resource)) {
            return FluidStack.EMPTY;
        }
        long amount = Math.min(Math.min((long) resource.getAmount(), maxRateMb), amountMb);
        return drainAmount(amount, action);
    }

    private FluidStack drainAmount(long amount, IFluidHandler.FluidAction action) {
        if (amount <= 0) {
            return FluidStack.EMPTY;
        }
        FluidStack drained = fluidTemplate.copyWithAmount((int) Math.min(amount, Integer.MAX_VALUE));
        if (action.execute()) {
            amountMb -= amount;
            if (amountMb <= 0) {
                amountMb = 0;
                clearFluidLock();
            }
            bumpShares();
            refreshOverpressure();
        }
        return drained;
    }

    /**
     * This member volume-proportional share of the pool, allocated in
     * coordinate order so the shares always add back up to the pool
     * amount exactly. Empty for non-members and empty pools.
     */
    public FluidStack shareFor(BlockPos pos) {
        if (!memberVolumes.containsKey(pos)) {
            return FluidStack.EMPTY;
        }
        ensureShares();
        FluidStack share = cachedShares.get(pos);
        return share == null ? FluidStack.EMPTY : share.copy();
    }

    private void bumpShares() {
        shareVersion++;
    }

    private void ensureShares() {
        if (cachedShareVersion == shareVersion) {
            return;
        }
        cachedShareVersion = shareVersion;
        cachedShares = new HashMap<>();
        if (amountMb <= 0 || fluidTemplate.isEmpty()) {
            return;
        }
        List<BlockPos> ordered = sortedMembers();
        long[] volumes = new long[ordered.size()];
        for (int i = 0; i < ordered.size(); i++) {
            volumes[i] = memberVolumes.getOrDefault(ordered.get(i), 0);
        }
        long[] shares = SteamPressureNetworkLogic.allocateShares(amountMb, volumes, compressibleSteam);
        for (int i = 0; i < ordered.size(); i++) {
            if (shares[i] > 0) {
                cachedShares.put(ordered.get(i), fluidTemplate.copyWithAmount((int) shares[i]));
            }
        }
    }
}
