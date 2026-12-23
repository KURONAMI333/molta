package com.kuronami.molta.network.steam;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.PipeFlowDirectionLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic.PoolState;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;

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

    private MoltaFluidStack fluidTemplate = MoltaFluidStack.EMPTY;
    private long ratedVolumeMb;
    private long amountMb;
    private boolean compressibleSteam;
    private boolean superheated;
    private final LinkedHashMap<BlockPos, Integer> memberVolumes = new LinkedHashMap<>();
    private boolean overpressured;
    private int supplyRatedMbar;
    private int tickMaxSupplyRatedMbar;
    private int ticksSinceSupply = SteamPressureNetworkLogic.SUPPLY_TTL_TICKS + 1;
    private long tickSupplyMb;
    private long tickDemandMb;
    private long lastTickSupplyMb;
    private long lastTickDemandMb;
    private boolean lastFluidWasSteam;
    private final Set<BlockPos> supplyPositions = new java.util.HashSet<>();
    private final Set<BlockPos> demandPositions = new java.util.HashSet<>();
    private Map<BlockPos, Integer> flowDirections = Map.of();
    private boolean flowDirectionsDirty = true;
    private int reliefCapMbar;
    private int tickReliefCapMbar;
    private long lastWhistleTick = -SteamPressureNetworkLogic.WHISTLE_COOLDOWN_TICKS;
    private int overpressureCursor;
    private long overpressureTickCount;

    private long shareVersion;
    private long cachedShareVersion = -1;
    private Map<BlockPos, MoltaFluidStack> cachedShares = Map.of();

    /** Set whenever the pool amount or topology changes; cleared by the
     * manager after every loaded member was marked changed for saving. */
    private boolean dirty;

    /** Relief-valve probe cache (20-tick TTL, invalidated on topology change). */
    private boolean cachedHasReliefValve;
    private boolean reliefValveCacheValid;
    private long reliefValveCacheTick = Long.MIN_VALUE / 4;

    public SteamSegment() {
    }

    public SteamSegment(@Nullable MoltaFluidStack template, boolean compressibleSteam, boolean superheated,
                        long ratedVolumeMb, long amountMb) {
        this.ratedVolumeMb = Math.max(0, ratedVolumeMb);
        this.amountMb = Math.max(0, amountMb);
        if (this.amountMb > 0 && template != null && !template.isEmpty()) {
            this.fluidTemplate = template.copy();
            this.compressibleSteam = compressibleSteam;
            this.superheated = superheated;
        } else {
            this.amountMb = 0;
            this.fluidTemplate = MoltaFluidStack.EMPTY;
            this.compressibleSteam = false;
            this.superheated = false;
        }
        this.dirty = this.amountMb > 0;
        this.lastFluidWasSteam = this.fluidTemplate.isEmpty()
                ? false : isSteamFluid(this.fluidTemplate.getFluid());
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    /** Transaction snapshot covering fluid contents, pressure state, flow counters and dirty flag. */
    public record Snapshot(
            MoltaFluidStack fluidTemplate,
            long amountMb,
            boolean compressibleSteam,
            boolean superheated,
            boolean overpressured,
            int supplyRatedMbar,
            int tickMaxSupplyRatedMbar,
            int ticksSinceSupply,
            long tickSupplyMb,
            long tickDemandMb,
            long lastTickSupplyMb,
            long lastTickDemandMb,
            boolean lastFluidWasSteam,
            int reliefCapMbar,
            int tickReliefCapMbar,
            boolean dirty) {
    }

    /** Captures all pool fields mutated by fluid transfers and flow accounting. */
    public Snapshot captureSnapshot() {
        return new Snapshot(
                fluidTemplate.isEmpty() ? MoltaFluidStack.EMPTY : fluidTemplate.copy(),
                amountMb,
                compressibleSteam,
                superheated,
                overpressured,
                supplyRatedMbar,
                tickMaxSupplyRatedMbar,
                ticksSinceSupply,
                tickSupplyMb,
                tickDemandMb,
                lastTickSupplyMb,
                lastTickDemandMb,
                lastFluidWasSteam,
                reliefCapMbar,
                tickReliefCapMbar,
                dirty);
    }

    /** Restores a previously captured snapshot without firing notifications. */
    public void restoreSnapshot(Snapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        this.fluidTemplate = snapshot.fluidTemplate().isEmpty()
                ? MoltaFluidStack.EMPTY : snapshot.fluidTemplate().copy();
        this.amountMb = snapshot.amountMb();
        this.compressibleSteam = snapshot.compressibleSteam();
        this.superheated = snapshot.superheated();
        this.overpressured = snapshot.overpressured();
        this.supplyRatedMbar = snapshot.supplyRatedMbar();
        this.tickMaxSupplyRatedMbar = snapshot.tickMaxSupplyRatedMbar();
        this.ticksSinceSupply = snapshot.ticksSinceSupply();
        this.tickSupplyMb = snapshot.tickSupplyMb();
        this.tickDemandMb = snapshot.tickDemandMb();
        this.lastTickSupplyMb = snapshot.lastTickSupplyMb();
        this.lastTickDemandMb = snapshot.lastTickDemandMb();
        this.lastFluidWasSteam = snapshot.lastFluidWasSteam();
        this.reliefCapMbar = snapshot.reliefCapMbar();
        this.tickReliefCapMbar = snapshot.tickReliefCapMbar();
        this.dirty = snapshot.dirty();
        bumpShares();
    }

    private void markDirtyAndInvalidateReliefCache() {
        dirty = true;
        reliefValveCacheValid = false;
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
    public static String fluidIdOf(@Nullable MoltaFluidStack stack) {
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
        markDirtyAndInvalidateReliefCache();
        flowDirectionsDirty = true;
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
        if (this.overpressured != overpressured) {
            this.overpressured = overpressured;
            dirty = true;
        }
    }

    public long lastWhistleTick() {
        return lastWhistleTick;
    }

    public void setLastWhistleTick(long lastWhistleTick) {
        this.lastWhistleTick = lastWhistleTick;
    }

    /**
     * One server tick of overpressure drama for this segment. The
     * hysteresis state is recomputed from the live pool pressure
     * (enter above 8.5/11.0 BAR, leave at 8.0/10.5 BAR). While venting,
     * the pool bleeds 40 mB/t, vent particles and a non-destructive
     * knockback rotate over the loaded members (the knockback can be
     * switched off in the server config), and the whistle sounds
     * at most once per 120 ticks for the whole segment. A segment with a
     * safety relief valve is skipped: the valve vents it on its own
     * threshold instead.
     */
    public void tickOverpressure(ServerLevel serverLevel) {
        if (!compressibleSteam) {
            setOverpressured(false);
            overpressureTickCount = 0;
            return;
        }
        boolean next = SteamPressureNetworkLogic.nextOverpressureState(
                isOverpressured(), pressureMbar(), isSuperheated());
        setOverpressured(next);
        if (!next) {
            overpressureTickCount = 0;
            return;
        }
        // A safety relief valve on this segment vents on its own threshold;
        // the member-vent drama only runs on segments without one.
        if (hasReliefValve(serverLevel)) {
            overpressureTickCount = 0;
            return;
        }
        overpressureTickCount++;

        MoltaFluidStack template = getFluidTemplate();
        if (!template.isEmpty()) {
            drain(template.copyWithAmount(SteamPressureNetworkLogic.VENT_BLEED_MB_PER_TICK),
                    MoltaFluidHandler.FluidAction.EXECUTE,
                    SteamPressureNetworkLogic.VENT_BLEED_MB_PER_TICK);
        }

        List<BlockPos> ordered = sortedMembers();
        if (ordered.isEmpty()) {
            return;
        }
        BlockPos chosen = null;
        for (int attempt = 0; attempt < ordered.size(); attempt++) {
            int index = (overpressureCursor + attempt) % ordered.size();
            BlockPos candidate = ordered.get(index);
            if (serverLevel.isLoaded(candidate)) {
                chosen = candidate;
                overpressureCursor = (index + 1) % ordered.size();
                break;
            }
        }
        if (chosen == null) {
            return;
        }

        double x = chosen.getX() + 0.5;
        double y = chosen.getY() + 0.85;
        double z = chosen.getZ() + 0.5;
        if (overpressureTickCount % 4L == 0L) {
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y, z, 3,
                    0.25, 0.08, 0.25, 0.08);
        }
        if (overpressureTickCount % 12L == 0L) {
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), x, y, z, 1,
                    0.0, 0.0, 0.0, 0.02);
        }
        if (overpressureTickCount % 10L == 0L && MoltaConfig.overpressureVentKnockback()) {
            knockbackNearby(serverLevel, x, y, z);
        }

        long nowTick = serverLevel.getGameTime();
        if (nowTick - lastWhistleTick() >= SteamPressureNetworkLogic.WHISTLE_COOLDOWN_TICKS) {
            MoltaSoundCues.playOverpressureVent(serverLevel, chosen, SoundSource.BLOCKS, 0.25F, 1.0F);
            MoltaSoundCues.playWhistleBlast(serverLevel, chosen, SoundSource.BLOCKS, 0.20F, 1.2F);
            setLastWhistleTick(nowTick);
        }
    }

    /** True when a loaded relief valve sits on or directly beside a member cell.
     * Cached for 20 ticks and invalidated whenever the topology changes. */
    public boolean hasReliefValve(ServerLevel serverLevel) {
        long now = serverLevel.getGameTime();
        if (reliefValveCacheValid && now - reliefValveCacheTick < 20L) {
            return cachedHasReliefValve;
        }
        boolean found = false;
        var valve = ModBlocks.SAFETY_RELIEF_VALVE.get();
        outer:
        for (BlockPos member : memberVolumes.keySet()) {
            if (serverLevel.isLoaded(member) && serverLevel.getBlockState(member).is(valve)) {
                found = true;
                break;
            }
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = member.relative(dir);
                if (serverLevel.isLoaded(neighbor) && serverLevel.getBlockState(neighbor).is(valve)) {
                    found = true;
                    break outer;
                }
            }
        }
        cachedHasReliefValve = found;
        reliefValveCacheValid = true;
        reliefValveCacheTick = now;
        return found;
    }

    /** Gentle outward push for living entities within 3.0 blocks; no damage, no block break. */
    private void knockbackNearby(ServerLevel serverLevel, double x, double y, double z) {
        AABB box = new AABB(x - 3.0, y - 3.0, z - 3.0, x + 3.0, y + 3.0, z + 3.0);
        for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                living -> living.isAlive())) {
            Vec3 delta = entity.position().subtract(x, y, z);
            if (delta.lengthSqr() > 9.0) {
                continue;
            }
            Vec3 horizontal = new Vec3(delta.x, 0.0, delta.z);
            Vec3 push = horizontal.lengthSqr() < 1.0E-4
                    ? new Vec3(0.0, 0.3, 0.0)
                    : horizontal.normalize().scale(0.35).add(0.0, 0.25, 0.0);
            entity.setDeltaMovement(entity.getDeltaMovement().add(push));
            entity.hurtMarked = true;
        }
    }

    public MoltaFluidStack getFluidTemplate() {
        return fluidTemplate.isEmpty() ? MoltaFluidStack.EMPTY : fluidTemplate.copy();
    }

    /** Pool contents as one stack (amount capped at int range for display). */
    public MoltaFluidStack getFluid() {
        if (amountMb <= 0 || fluidTemplate.isEmpty()) {
            return MoltaFluidStack.EMPTY;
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

    private boolean useCurrentTickFlow() {
        if (tickDemandMb > tickSupplyMb) {
            return true;
        }
        return lastTickDemandMb <= lastTickSupplyMb && (tickSupplyMb > 0 || tickDemandMb > 0);
    }

    private long pressureSupplyMb() {
        return useCurrentTickFlow() ? tickSupplyMb : lastTickSupplyMb;
    }

    private long pressureDemandMb() {
        return useCurrentTickFlow() ? tickDemandMb : lastTickDemandMb;
    }

    /**
     * Settled supply volume of the current or most recent tick, safe to read
     * from packet handlers outside the tick where the raw tick counter is 0.
     */
    public long effectiveSupplyMb() {
        return Math.max(tickSupplyMb, lastTickSupplyMb);
    }

    /** Settled demand volume of the current or most recent tick (see {@link #effectiveSupplyMb()}). */
    public long effectiveDemandMb() {
        return Math.max(tickDemandMb, lastTickDemandMb);
    }

    /** True when the last fluid this pool held (or still holds) was steam. */
    public boolean wasSteam() {
        return lastFluidWasSteam || compressibleSteam;
    }

    public boolean isSteamOrWasSteam() {
        return wasSteam();
    }

    /** Stored (density-based) steam pressure in millibars, ignoring reported supply ratings. */
    public int storedPressureMbar() {
        return SteamPressureNetworkLogic.storedPressureMbar(amountMb, ratedVolumeMb, superheated);
    }

    private int effectiveReliefCapMbar() {
        if (tickReliefCapMbar > 0) {
            return reliefCapMbar > 0 ? Math.min(reliefCapMbar, tickReliefCapMbar) : tickReliefCapMbar;
        }
        return reliefCapMbar;
    }

    /** Actually present network pressure in millibars (with relief cap). */
    public int pressureMbar() {
        return SteamPressureNetworkLogic.networkPressureMbar(amountMb, ratedVolumeMb, superheated,
                supplyRatedMbar, pressureSupplyMb(), pressureDemandMb(), effectiveReliefCapMbar());
    }

    /** Pressure before any relief-valve clamp: the raw supply/load pressure. */
    public int rawPressureMbar() {
        return SteamPressureNetworkLogic.networkPressureMbar(amountMb, ratedVolumeMb, superheated,
                supplyRatedMbar, pressureSupplyMb(), pressureDemandMb(), 0);
    }

    public double pressureBar() {
        return pressureMbar() / 1000.0;
    }

    /** Current tracked rated supply pressure in millibars (0 when no source is active). */
    public int supplyRatedMbar() {
        return supplyRatedMbar;
    }

    public long tickSupplyMb() {
        return tickSupplyMb;
    }

    public long tickDemandMb() {
        return tickDemandMb;
    }

    /** A boiler/source reports its rated supply pressure for this tick. */
    public void reportSupplyPressure(int ratedMbar) {
        if (!compressibleSteam || ratedMbar <= 0) {
            return;
        }
        tickMaxSupplyRatedMbar = Math.max(tickMaxSupplyRatedMbar, ratedMbar);
        int prev = supplyRatedMbar;
        supplyRatedMbar = Math.max(supplyRatedMbar, ratedMbar);
        ticksSinceSupply = 0;
        if (supplyRatedMbar != prev) {
            refreshOverpressure();
        }
    }

    /** Copies tracked supply-rating state across segment rebuilds/splits. */
    public void copySupplyStateFrom(SteamSegment source) {
        if (source == null || !compressibleSteam || source.supplyRatedMbar <= 0) {
            return;
        }
        this.supplyRatedMbar = source.supplyRatedMbar;
        this.tickMaxSupplyRatedMbar = source.tickMaxSupplyRatedMbar;
        this.ticksSinceSupply = source.ticksSinceSupply;
    }

    /** A boiler/source reports the flow it contributed to the pool this tick. */
    public void recordSupplyFlow(int amountMb) {
        if (amountMb > 0) {
            tickSupplyMb += amountMb;
        }
    }

    /** A consumer/outlet reports the flow it drew from the pool this tick. */
    public void recordDemandFlow(int amountMb) {
        if (amountMb > 0) {
            tickDemandMb += amountMb;
        }
    }

    /** A member cell where fluid enters this pool, used for pipe flow-direction display. */
    public void recordSupplyPos(BlockPos pos) {
        if (pos != null && supplyPositions.add(pos.immutable())) {
            flowDirectionsDirty = true;
        }
    }

    /** A member cell where fluid leaves this pool, used for pipe flow-direction display. */
    public void recordDemandPos(BlockPos pos) {
        if (pos != null && demandPositions.add(pos.immutable())) {
            flowDirectionsDirty = true;
        }
    }

    /** Direction ordinal (vanilla {@code Direction}) of fluid moving through {@code pos}, or -1. */
    public int flowDirectionFor(BlockPos pos) {
        if (flowDirectionsDirty) {
            recomputeFlowDirections();
        }
        Integer dir = flowDirections.get(pos);
        return dir == null ? -1 : dir;
    }

    private void recomputeFlowDirections() {
        flowDirectionsDirty = false;
        if (amountMb <= 0 || supplyPositions.isEmpty() || demandPositions.isEmpty()) {
            flowDirections = Map.of();
            return;
        }
        Set<PipeFlowDirectionLogic.Pos> members = new java.util.HashSet<>();
        Map<PipeFlowDirectionLogic.Pos, BlockPos> reverse = new HashMap<>();
        for (BlockPos pos : memberVolumes.keySet()) {
            PipeFlowDirectionLogic.Pos p = new PipeFlowDirectionLogic.Pos(pos.getX(), pos.getY(), pos.getZ());
            members.add(p);
            reverse.put(p, pos);
        }
        Set<PipeFlowDirectionLogic.Pos> supplies = new java.util.HashSet<>();
        for (BlockPos pos : supplyPositions) {
            supplies.add(new PipeFlowDirectionLogic.Pos(pos.getX(), pos.getY(), pos.getZ()));
        }
        Set<PipeFlowDirectionLogic.Pos> demands = new java.util.HashSet<>();
        for (BlockPos pos : demandPositions) {
            demands.add(new PipeFlowDirectionLogic.Pos(pos.getX(), pos.getY(), pos.getZ()));
        }
        Map<PipeFlowDirectionLogic.Pos, Integer> computed =
                PipeFlowDirectionLogic.computeFlowDirections(members, supplies, demands);
        if (computed.isEmpty()) {
            flowDirections = Map.of();
            return;
        }
        Map<BlockPos, Integer> out = new HashMap<>();
        for (Map.Entry<PipeFlowDirectionLogic.Pos, Integer> e : computed.entrySet()) {
            BlockPos original = reverse.get(e.getKey());
            if (original != null) {
                out.put(original, e.getValue());
            }
        }
        flowDirections = out;
    }

    /** A relief valve clamps the reported network pressure to its threshold for this tick. */
    public void applyReliefPressureCap(int thresholdMbar) {
        if (thresholdMbar <= 0) {
            return;
        }
        tickReliefCapMbar = tickReliefCapMbar <= 0
                ? thresholdMbar
                : Math.min(tickReliefCapMbar, thresholdMbar);
        int enter = superheated ? SteamPressureNetworkLogic.OVERPRESSURE_ENTER_SUPER_MBAR
                : SteamPressureNetworkLogic.OVERPRESSURE_ENTER_NORMAL_MBAR;
        if (pressureMbar() <= enter) {
            setOverpressured(false);
        }
    }

    public void clearReliefPressureCap() {
        reliefCapMbar = 0;
        tickReliefCapMbar = 0;
    }

    /** Clears the relief cap only if no stricter valve threshold is currently holding it lower. */
    public void clearReliefPressureCapIfAtLeast(int thresholdMbar) {
        if (reliefCapMbar >= thresholdMbar && (tickReliefCapMbar == 0 || tickReliefCapMbar >= thresholdMbar)) {
            clearReliefPressureCap();
        }
    }

    /**
     * Called once per server tick after block entities ticked and the
     * overpressure pass ran: settles this tick's max supply rating, ages the
     * supply rating when idle (TTL then linear decay into stored residual
     * pressure), settles this tick's per-tick relief cap, and snapshots flow
     * counters for post-tick readers (GUI, Jade, pressure gauges).
     */
    public void endNetworkTick() {
        if (compressibleSteam) {
            if (tickMaxSupplyRatedMbar > 0) {
                supplyRatedMbar = tickMaxSupplyRatedMbar;
                tickMaxSupplyRatedMbar = 0;
                ticksSinceSupply = 0;
            } else if (ticksSinceSupply <= SteamPressureNetworkLogic.SUPPLY_TTL_TICKS) {
                ticksSinceSupply++;
            } else if (supplyRatedMbar > 0) {
                int stored = SteamPressureNetworkLogic.storedPressureMbar(
                        amountMb, ratedVolumeMb, superheated);
                int next = supplyRatedMbar - SteamPressureNetworkLogic.SUPPLY_DECAY_MBAR_PER_TICK;
                supplyRatedMbar = next <= stored ? 0 : next;
            }
            reliefCapMbar = tickReliefCapMbar;
            tickReliefCapMbar = 0;
        } else {
            tickMaxSupplyRatedMbar = 0;
            reliefCapMbar = 0;
            tickReliefCapMbar = 0;
        }
        lastTickSupplyMb = tickSupplyMb;
        lastTickDemandMb = tickDemandMb;
        tickSupplyMb = 0;
        tickDemandMb = 0;
        if (amountMb <= 0 && (!supplyPositions.isEmpty() || !demandPositions.isEmpty())) {
            supplyPositions.clear();
            demandPositions.clear();
            flowDirectionsDirty = true;
        }
        if (flowDirectionsDirty) {
            recomputeFlowDirections();
        }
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
        markDirtyAndInvalidateReliefCache();
        flowDirectionsDirty = true;
    }

    private void clearFluidLock() {
        // lastFluidWasSteam intentionally survives: an emptied steam pipe is
        // still reported as a steam line (NO_STEAM instead of NO_DEMAND).
        fluidTemplate = MoltaFluidStack.EMPTY;
        compressibleSteam = false;
        superheated = false;
        overpressured = false;
        supplyRatedMbar = 0;
        tickMaxSupplyRatedMbar = 0;
        ticksSinceSupply = SteamPressureNetworkLogic.SUPPLY_TTL_TICKS + 1;
        reliefCapMbar = 0;
        tickReliefCapMbar = 0;
        lastTickSupplyMb = 0;
        lastTickDemandMb = 0;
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
    public int fill(MoltaFluidStack resource, MoltaFluidHandler.FluidAction action, int maxRateMb) {
        if (resource == null || resource.isEmpty() || maxRateMb <= 0 || ratedVolumeMb <= 0) {
            return 0;
        }
        boolean steam = isSteamFluid(resource.getFluid());
        boolean sup = isSuperheatedFluid(resource.getFluid());
        if (!fluidTemplate.isEmpty() && fluidTemplate.getFluid() != resource.getFluid()) {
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
                lastFluidWasSteam = steam;
            }
            amountMb += accepted;
            bumpShares();
            dirty = true;
            refreshOverpressure();
        }
        return (int) accepted;
    }

    public MoltaFluidStack drain(int maxDrain, MoltaFluidHandler.FluidAction action, int maxRateMb) {
        if (amountMb <= 0 || fluidTemplate.isEmpty() || maxDrain <= 0 || maxRateMb <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        long amount = Math.min(Math.min((long) maxDrain, maxRateMb), amountMb);
        return drainAmount(amount, action);
    }

    public MoltaFluidStack drain(MoltaFluidStack resource, MoltaFluidHandler.FluidAction action, int maxRateMb) {
        if (resource == null || resource.isEmpty() || amountMb <= 0 || fluidTemplate.isEmpty()
                || maxRateMb <= 0 || fluidTemplate.getFluid() != resource.getFluid()) {
            return MoltaFluidStack.EMPTY;
        }
        long amount = Math.min(Math.min((long) resource.getAmount(), maxRateMb), amountMb);
        return drainAmount(amount, action);
    }

    private MoltaFluidStack drainAmount(long amount, MoltaFluidHandler.FluidAction action) {
        if (amount <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        MoltaFluidStack drained = fluidTemplate.copyWithAmount((int) Math.min(amount, Integer.MAX_VALUE));
        if (action.execute()) {
            amountMb -= amount;
            if (amountMb <= 0) {
                amountMb = 0;
                clearFluidLock();
            }
            bumpShares();
            dirty = true;
            refreshOverpressure();
        }
        return drained;
    }

    /**
     * This member volume-proportional share of the pool, allocated in
     * coordinate order so the shares always add back up to the pool
     * amount exactly. Empty for non-members and empty pools.
     */
    public MoltaFluidStack shareFor(BlockPos pos) {
        if (!memberVolumes.containsKey(pos)) {
            return MoltaFluidStack.EMPTY;
        }
        ensureShares();
        MoltaFluidStack share = cachedShares.get(pos);
        return share == null ? MoltaFluidStack.EMPTY : share.copy();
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
