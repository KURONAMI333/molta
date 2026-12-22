package com.kuronami.molta.network.steam;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic.PoolState;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.kuronami.molta.transfer.MoltaFluidStack;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dimension-scoped registry of {@link SteamSegment} pools. The segment
 * is the single source of truth for its members total volume and
 * amount; member block entities only carry a saved NBT share while
 * unloaded or outside a segment.
 *
 * <p>Topology changes (load, unload, removal, valve toggle, hammer
 * face change) rebuild the touched connected components through the
 * exact conservation rules of {@link SteamPressureNetworkLogic}:
 * merging sums volumes and amounts, splitting distributes the total
 * by volume, and unloading subtracts volume and share together so
 * the remaining pressure can never jump. Unloaded chunks are never
 * touched: every neighbour probe checks {@code level.isLoaded} first.</p>
 */
@EventBusSubscriber(modid = Molta.MODID)
public class SteamNetworkManager {

    private static final Map<ResourceKey<Level>, SteamNetworkManager> INSTANCES = new HashMap<>();

    private final Map<BlockPos, SteamSegment> byPos = new HashMap<>();
    private final Set<SteamSegment> segments = new HashSet<>();
    private boolean rebuilding;
    private final Deque<BlockPos> pendingSeeds = new ArrayDeque<>();
    private ServerLevel level;

    private SteamNetworkManager() {
    }

    public static SteamNetworkManager get(ServerLevel level) {
        SteamNetworkManager manager = INSTANCES.computeIfAbsent(level.dimension(),
                key -> new SteamNetworkManager());
        manager.level = level;
        return manager;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        INSTANCES.clear();
    }

    /** Once per server tick: every active segment runs its overpressure drama.
     * Dirty segments additionally flush their members every 5 ticks so a
     * pool-only change (a machine filled the pool elsewhere) still marks
     * every loaded member changed and the chunk is never skipped on save. */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        SteamNetworkManager manager = INSTANCES.get(serverLevel.dimension());
        if (manager == null) {
            return;
        }
        long now = serverLevel.getGameTime();
        for (SteamSegment segment : new ArrayList<>(manager.segments)) {
            segment.tickOverpressure(serverLevel);
            segment.endNetworkTick();
            if (segment.isDirty() && now % 5L == 0L) {
                for (BlockPos pos : segment.members()) {
                    BlockPos canonical = manager.canonicalPositionOf(serverLevel, pos);
                    if (!serverLevel.isLoaded(canonical)) {
                        continue;
                    }
                    BlockEntity be = serverLevel.getBlockEntity(canonical);
                    if (be instanceof ISteamPoolMember member) {
                        member.syncMirrorFromPool();
                    }
                    if (be != null) {
                        be.setChanged();
                    }
                }
                segment.clearDirty();
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            INSTANCES.remove(serverLevel.dimension());
        }
    }

    @Nullable
    public SteamSegment getSegment(ServerLevel level, BlockPos pos) {
        return INSTANCES.get(level.dimension()) == this ? byPos.get(pos.immutable()) : null;
    }

    /** Segment at {@code pos}, building or merging the component when absent. */
    @Nullable
    public SteamSegment getOrCreateSegment(ServerLevel level, BlockPos pos) {
        SteamSegment existing = getSegment(level, pos);
        if (existing != null) {
            return existing;
        }
        BlockPos canonical = canonicalPositionOf(level, pos);
        if (!canonical.equals(pos.immutable())) {
            return getOrCreateSegment(level, canonical);
        }
        ISteamPoolMember member = memberAt(level, pos);
        if (member == null || !isActiveMember(member)) {
            return null;
        }
        rebuildAround(level, pos);
        existing = getSegment(level, pos);
        if (existing != null) {
            return existing;
        }
        // Beyond the component cap or not yet linked: a singleton pool
        // still beats a private per-pipe tank.
        MoltaFluidStack saved = member.getSavedPoolShare();
        SteamSegment singleton = new SteamSegment(saved,
                SteamSegment.isSteamFluid(saved == null ? null : saved.getFluid()),
                SteamSegment.isSuperheatedFluid(saved == null ? null : saved.getFluid()),
                member.getPoolRatedVolumeMb(),
                saved == null ? 0 : saved.getAmount());
        singleton.addMember(pos, member.getPoolRatedVolumeMb());
        register(singleton);
        return singleton;
    }

    /** A member finished loading: merge it (with its saved share) into its component. */
    public void onMemberLoaded(ServerLevel level, BlockPos pos, ISteamPoolMember member) {
        if (!isActiveMember(member)) {
            return;
        }
        rebuildAround(level, pos);
    }

    /**
     * A member chunk unloaded: volume and share leave the pool together
     * ({@link SteamPressureNetworkLogic#unloadMember}), so the remaining
     * amount-to-volume ratio — and therefore the pressure — is preserved.
     * The share is written back to the member for NBT saving.
     */
    public void onMemberUnloaded(ServerLevel level, BlockPos pos, ISteamPoolMember member) {
        SteamSegment segment = getSegment(level, pos);
        if (segment == null) {
            return;
        }
        // The saved share is exactly the share saveAdditional would write
        // (segment.shareFor), so unload and save can never disagree by a
        // rounding millibucket; the remaining pool keeps the same ratio.
        MoltaFluidStack share = segment.shareFor(pos);
        MoltaFluidStack template = segment.getFluidTemplate();
        member.setSavedPoolShare(share.isEmpty() ? MoltaFluidStack.EMPTY : share.copy());
        PoolState remaining = new PoolState(segment.fluidId(), segment.isCompressibleSteam(),
                segment.isSuperheated(),
                Math.max(0, segment.ratedVolumeMb() - member.getPoolRatedVolumeMb()),
                Math.max(0, segment.amountMb() - share.getAmount()));
        if (remaining.ratedVolumeMb() <= 0 || segment.memberVolumes().size() <= 1) {
            unregister(segment);
            return;
        }
        segment.applyPoolAfterUnload(remaining, pos);
        byPos.remove(pos);
    }

    /**
     * A member block was destroyed: the remaining members split into
     * connected components and the surviving total (pool minus the
     * destroyed share, which is discarded with the block) is
     * distributed by volume with zero creation or loss.
     */
    public void onMemberRemoved(ServerLevel level, BlockPos pos, ISteamPoolMember member) {
        SteamSegment segment = getSegment(level, pos);
        if (segment == null) {
            return;
        }
        SteamSegment oldSegment = getSegment(level, pos);
        long totalAmount = segment.amountMb();
        long destroyedShare = segment.shareFor(pos).getAmount();
        MoltaFluidStack template = segment.getFluidTemplate();
        boolean compressible = segment.isCompressibleSteam();
        boolean superheated = segment.isSuperheated();
        Map<BlockPos, Integer> volumes = segment.memberVolumes();
        unregister(segment);

        long remainingAmount = Math.max(0, totalAmount - destroyedShare);
        List<BlockPos> remaining = new ArrayList<>();
        for (BlockPos memberPos : volumes.keySet()) {
            if (memberPos.equals(pos)) {
                continue;
            }
            if (!canonicalPositionOf(level, memberPos).equals(memberPos.immutable())
                    && canonicalPositionOf(level, memberPos).equals(pos.immutable())) {
                // Proxy cell of the destroyed multi-cell machine: it goes
                // with the controller and carries no volume of its own.
                continue;
            }
            if (isEligibleLoaded(level, memberPos)) {
                remaining.add(memberPos);
            } else {
                // Member vanished without an unload hook: its share
                // leaves with the destroyed block instead of leaking.
                remainingAmount = Math.max(0, remainingAmount - segmentShareOf(volumes, totalAmount, memberPos));
            }
        }
        if (remaining.isEmpty()) {
            return;
        }
        List<List<BlockPos>> components = componentsOf(level, remaining);
        long[] partitionVolumes = new long[components.size()];
        for (int i = 0; i < components.size(); i++) {
            partitionVolumes[i] = volumeSum(level, components.get(i));
        }
        long[] shares = SteamPressureNetworkLogic.allocateShares(
                remainingAmount, partitionVolumes, compressible);
        for (int i = 0; i < components.size(); i++) {
            SteamSegment part = new SteamSegment(
                    shares[i] > 0 ? template : MoltaFluidStack.EMPTY,
                    compressible, superheated, partitionVolumes[i], shares[i]);
            for (BlockPos memberPos : components.get(i)) {
                part.addMember(memberPos, memberVolumeAt(level, memberPos));
            }
            part.copySupplyStateFrom(oldSegment);
            register(part);
        }
    }

    /**
     * Valve toggle, hammer face change or neighbour change: rebuild the
     * touched components, merging or splitting with exact conservation.
     * A closed valve (and the pressure regulator, never a member) stays
     * a hard boundary: the rebuild never links across it.
     */
    public void markTopologyChanged(ServerLevel level, BlockPos pos) {
        rebuildAround(level, pos);
    }

    // ------------------------------------------------------------------
    // Component rebuild (merge / split with exact conservation)
    // ------------------------------------------------------------------

    private void rebuildAround(ServerLevel level, BlockPos pos) {
        if (rebuilding) {
            pendingSeeds.addLast(pos.immutable());
            return;
        }
        rebuilding = true;
        try {
            BlockPos seed = pos;
            while (seed != null) {
                rebuildSeed(level, seed);
                seed = pendingSeeds.pollFirst();
            }
        } finally {
            rebuilding = false;
        }
    }

    private void rebuildSeed(ServerLevel level, BlockPos pos) {
        Set<BlockPos> seeds = new LinkedHashSet<>();
        SteamSegment own = getSegment(level, pos);
        if (own != null) {
            seeds.addAll(own.members());
        }
        if (isEligibleLoaded(level, pos)) {
            seeds.add(pos.immutable());
        }
        for (Direction dir : Direction.values()) {
            SteamSegment neighbour = getSegment(level, pos.relative(dir));
            if (neighbour != null) {
                seeds.addAll(neighbour.members());
            }
        }
        if (seeds.isEmpty()) {
            return;
        }

        // Source pools: touched segments (with exited members subtracted
        // through unloadMember) plus singleton saved-share pools below.
        List<SourcePool> sources = new ArrayList<>();
        Set<SteamSegment> touched = new LinkedHashSet<>();
        for (BlockPos seedPos : seeds) {
            SteamSegment segment = getSegment(level, seedPos);
            if (segment != null) {
                touched.add(segment);
            }
        }
        boolean anyExited = false;
        for (SteamSegment segment : touched) {
            PoolState pool = segment.toPoolState();
            MoltaFluidStack template = segment.getFluidTemplate();
            Set<BlockPos> remainingMembers = new LinkedHashSet<>();
            for (BlockPos memberPos : segment.members()) {
                if (isEligibleLoaded(level, memberPos)) {
                    remainingMembers.add(memberPos);
                } else {
                    // Exited member (closed valve, vanished block): its
                    // volume and share leave together into its BE save.
                    var result = SteamPressureNetworkLogic.unloadMember(pool,
                            segment.memberVolume(memberPos));
                    pool = result.remainingPool();
                    ISteamPoolMember exited = memberAt(level, memberPos);
                    if (exited != null && canonicalPositionOf(level, memberPos).equals(memberPos.immutable())) {
                        exited.setSavedPoolShare(result.savedShareMb() > 0 && !template.isEmpty()
                                ? template.copyWithAmount(result.savedShareMb())
                                : MoltaFluidStack.EMPTY);
                    }
                    anyExited = true;
                }
            }
            if (pool.ratedVolumeMb() > 0 && !remainingMembers.isEmpty()) {
                sources.add(new SourcePool(pool, template, remainingMembers, segment));
            }
        }

        // Connected components over every reachable eligible member.
        Set<BlockPos> reachableSeeds = new LinkedHashSet<>();
        for (BlockPos seedPos : seeds) {
            if (isEligibleLoaded(level, seedPos)) {
                reachableSeeds.add(seedPos);
            }
        }
        if (reachableSeeds.isEmpty()) {
            for (SteamSegment segment : touched) {
                unregister(segment);
            }
            return;
        }
        List<List<BlockPos>> components = componentsOf(level, reachableSeeds);

        // Singleton sources for reachable members no segment claims yet:
        // their saved share (from NBT or an earlier unload) joins here.
        Set<BlockPos> claimed = new HashSet<>();
        for (SourcePool source : sources) {
            claimed.addAll(source.members);
        }
        for (List<BlockPos> component : components) {
            for (BlockPos memberPos : component) {
                if (claimed.add(memberPos)) {
                    ISteamPoolMember member = memberAt(level, memberPos);
                    MoltaFluidStack saved = member == null ? MoltaFluidStack.EMPTY : member.getSavedPoolShare();
                    int volume = memberVolumeAt(level, memberPos);
                    if (volume <= 0) {
                        continue;
                    }
                    PoolState pool = new PoolState(SteamSegment.fluidIdOf(saved),
                            SteamSegment.isSteamFluid(saved == null ? null : saved.getFluid()),
                            SteamSegment.isSuperheatedFluid(saved == null ? null : saved.getFluid()),
                            volume, saved == null ? 0 : saved.getAmount());
                    sources.add(new SourcePool(pool, saved == null ? MoltaFluidStack.EMPTY : saved.copy(),
                            Set.of(memberPos), null));
                }
            }
        }

        // Fast path: one untouched source already equals the component.
        if (!anyExited && sources.size() == 1 && components.size() == 1
                && touched.size() == 1
                && sources.get(0).members.equals(Set.copyOf(components.get(0)))) {
            for (BlockPos memberPos : components.get(0)) {
                ISteamPoolMember member = memberAt(level, memberPos);
                if (member != null && canonicalPositionOf(level, memberPos).equals(memberPos.immutable())) {
                    member.setSavedPoolShare(MoltaFluidStack.EMPTY);
                }
            }
            return;
        }

        // Dominant fluid: the non-empty source holding the most amount
        // (ties broken by fluid id for determinism). Conflicting source
        // amounts go back to their members saved shares, never vanish.
        SourcePool dominant = null;
        for (SourcePool source : sources) {
            if (source.pool.amountMb() <= 0) {
                continue;
            }
            if (dominant == null
                    || source.pool.amountMb() > dominant.pool.amountMb()
                    || (source.pool.amountMb() == dominant.pool.amountMb()
                            && source.pool.fluidId().compareTo(dominant.pool.fluidId()) < 0)) {
                dominant = source;
            }
        }
        String dominantId = dominant == null ? "" : dominant.pool.fluidId();

        for (SteamSegment segment : touched) {
            unregister(segment);
        }

        long[] componentVolumes = new long[components.size()];
        for (int i = 0; i < components.size(); i++) {
            componentVolumes[i] = volumeSum(level, components.get(i));
        }
        long[] componentAmounts = new long[components.size()];
        for (SourcePool source : sources) {
            if (source.pool.amountMb() <= 0) {
                continue;
            }
            if (!source.pool.fluidId().equals(dominantId)) {
                writeBackSavings(level, source);
                continue;
            }
            // Portion of this source inside each component, by volume.
            long[] perComponent = new long[components.size()];
            for (int c = 0; c < components.size(); c++) {
                long volume = 0;
                for (BlockPos memberPos : components.get(c)) {
                    if (source.members.contains(memberPos)) {
                        volume += memberVolumeAt(level, memberPos);
                    }
                }
                perComponent[c] = volume;
            }
            int touchedCount = 0;
            int onlyIndex = -1;
            for (int c = 0; c < perComponent.length; c++) {
                if (perComponent[c] > 0) {
                    touchedCount++;
                    onlyIndex = c;
                }
            }
            if (touchedCount == 1) {
                componentAmounts[onlyIndex] += source.pool.amountMb();
            } else if (touchedCount > 1) {
                long[] shares = SteamPressureNetworkLogic.allocateShares(
                        source.pool.amountMb(), perComponent, source.pool.compressibleSteam());
                for (int c = 0; c < perComponent.length; c++) {
                    componentAmounts[c] += shares[c];
                }
            }
        }

        for (int c = 0; c < components.size(); c++) {
            MoltaFluidStack template = componentAmounts[c] > 0 && dominant != null
                    ? dominant.template
                    : MoltaFluidStack.EMPTY;
            SteamSegment segment = new SteamSegment(template,
                    dominant != null && componentAmounts[c] > 0 && dominant.pool.compressibleSteam(),
                    dominant != null && componentAmounts[c] > 0 && dominant.pool.superheated(),
                    componentVolumes[c], componentAmounts[c]);
            for (BlockPos memberPos : components.get(c)) {
                segment.addMember(memberPos, memberVolumeAt(level, memberPos));
            }
            if (dominant != null && componentAmounts[c] > 0) {
                segment.copySupplyStateFrom(dominant.sourceSegment);
            }
            register(segment);
        }
    }

    private void writeBackSavings(ServerLevel level, SourcePool source) {
        List<BlockPos> ordered = new ArrayList<>(source.members);
        ordered.sort(SteamSegment.POS_ORDER);
        long[] volumes = new long[ordered.size()];
        for (int i = 0; i < ordered.size(); i++) {
            volumes[i] = memberVolumeAt(level, ordered.get(i));
        }
        long[] shares = SteamPressureNetworkLogic.allocateShares(
                source.pool.amountMb(), volumes, source.pool.compressibleSteam());
        for (int i = 0; i < ordered.size(); i++) {
            if (!canonicalPositionOf(level, ordered.get(i)).equals(ordered.get(i).immutable())) {
                continue;
            }
            ISteamPoolMember member = memberAt(level, ordered.get(i));
            if (member != null) {
                member.setSavedPoolShare(shares[i] > 0 && !source.template.isEmpty()
                        ? source.template.copyWithAmount((int) shares[i])
                        : MoltaFluidStack.EMPTY);
            }
        }
    }

    private static long segmentShareOf(Map<BlockPos, Integer> volumes, long totalAmount, BlockPos pos) {
        List<BlockPos> ordered = new ArrayList<>(volumes.keySet());
        ordered.sort(SteamSegment.POS_ORDER);
        long[] orderedVolumes = new long[ordered.size()];
        for (int i = 0; i < ordered.size(); i++) {
            orderedVolumes[i] = volumes.getOrDefault(ordered.get(i), 0);
        }
        long[] shares = SteamPressureNetworkLogic.allocateShares(totalAmount, orderedVolumes, false);
        int index = ordered.indexOf(pos);
        return index < 0 ? 0 : shares[index];
    }

    // ------------------------------------------------------------------
    // Membership probes (never load an unloaded chunk)
    // ------------------------------------------------------------------

    @Nullable
    private ISteamPoolMember memberAt(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof ISteamPoolMember member) {
            return member;
        }
        BlockPos canonical = canonicalPositionOf(level, pos);
        if (!canonical.equals(pos.immutable())) {
            BlockEntity master = level.getBlockEntity(canonical);
            if (master instanceof ISteamPoolMember member) {
                return member;
            }
        }
        return null;
    }

    /**
     * For a multi-cell machine proxy cell, the controller position that
     * owns the pool membership; the cell itself otherwise. Only the
     * canonical cell carries volume — proxy cells resolve to the same
     * controller member so pipes can link on any face of the machine.
     */
    public BlockPos canonicalPositionOf(ServerLevel level, BlockPos pos) {
        BlockPos cell = pos.immutable();
        if (!level.isLoaded(cell)) {
            return cell;
        }
        BlockState state = level.getBlockState(cell);
        if (state.getBlock() instanceof MachinePartBlock) {
            BlockPos master = MachineFootprint.masterPos(cell, state);
            return level.isLoaded(master) ? master : cell;
        }
        return cell;
    }

    private boolean isEligibleLoaded(ServerLevel level, BlockPos pos) {
        ISteamPoolMember member = memberAt(level, pos);
        return member != null && isActiveMember(member);
    }

    /** Pipes always participate; a valve only while open. */
    private static boolean isActiveMember(ISteamPoolMember member) {
        if (member instanceof FluidPipeBlockEntity) {
            return true;
        }
        if (member instanceof CopperValveBlockEntity valve) {
            return valve.isOpen();
        }
        return member.getPoolRatedVolumeMb() > 0;
    }

    private boolean canLink(ServerLevel level, BlockPos from, Direction dir) {
        BlockPos to = from.relative(dir);
        ISteamPoolMember a = memberAt(level, from);
        ISteamPoolMember b = memberAt(level, to);
        return a != null && b != null && isActiveMember(a) && isActiveMember(b)
                && a.canConnectPool(dir) && b.canConnectPool(dir.getOpposite());
    }

    private int memberVolumeAt(ServerLevel level, BlockPos pos) {
        if (!canonicalPositionOf(level, pos).equals(pos.immutable())) {
            return 0;
        }
        ISteamPoolMember member = memberAt(level, pos);
        return member == null ? 0 : member.getPoolRatedVolumeMb();
    }

    private long volumeSum(ServerLevel level, List<BlockPos> members) {
        long sum = 0;
        for (BlockPos pos : members) {
            sum += memberVolumeAt(level, pos);
        }
        return sum;
    }

    /** Connected components of {@code seeds} under pool links, capped at 512 each. */
    private List<List<BlockPos>> componentsOf(ServerLevel level, Iterable<BlockPos> seeds) {
        Set<BlockPos> wanted = new HashSet<>();
        for (BlockPos pos : seeds) {
            wanted.add(pos.immutable());
        }
        List<List<BlockPos>> components = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos seed : wanted) {
            if (visited.contains(seed) || !isEligibleLoaded(level, seed)) {
                continue;
            }
            List<BlockPos> component = new ArrayList<>();
            Deque<BlockPos> stack = new ArrayDeque<>();
            stack.push(seed);
            visited.add(seed);
            while (!stack.isEmpty() && component.size() < SteamPressureNetworkLogic.MAX_SEGMENT_BLOCKS) {
                BlockPos current = stack.pop();
                component.add(current);
                for (Direction dir : Direction.values()) {
                    BlockPos next = current.relative(dir);
                    if (visited.contains(next) || !level.isLoaded(next)) {
                        continue;
                    }
                    if (canLink(level, current, dir)) {
                        visited.add(next);
                        stack.push(next);
                    }
                }
            }
            component.sort(SteamSegment.POS_ORDER);
            components.add(component);
        }
        components.sort((a, b) -> SteamSegment.POS_ORDER.compare(a.get(0), b.get(0)));
        return components;
    }

    private void register(SteamSegment segment) {
        segments.add(segment);
        for (BlockPos pos : segment.members()) {
            byPos.put(pos, segment);
        }
        // P2-3: a member that just joined a segment has its share in the
        // pool now; drop the stale saved share so it can never be counted
        // twice (component cap overflow, later singleton rebuild).
        if (level != null) {
            for (BlockPos pos : segment.members()) {
                ISteamPoolMember member = memberAt(level, pos);
                if (member != null && canonicalPositionOf(level, pos).equals(pos.immutable())) {
                    member.setSavedPoolShare(MoltaFluidStack.EMPTY);
                }
            }
        }
    }

    private void unregister(SteamSegment segment) {
        segments.remove(segment);
        for (BlockPos pos : segment.members()) {
            byPos.remove(pos, segment);
        }
    }

    /** Convenience for block entities: segment of a neighbouring member, if any. */
    @Nullable
    public SteamSegment segmentOfMember(ServerLevel level, BlockPos pos) {
        return getSegment(level, pos);
    }

    /**
     * Segment at {@code pos} or touching it through a neighbour face,
     * creating the component when a member sits there but no segment is
     * registered yet. Existing segments win over fresh singleton pools.
     */
    @Nullable
    public SteamSegment segmentAtOrAdjacent(ServerLevel level, BlockPos pos) {
        SteamSegment own = getSegment(level, pos);
        if (own != null) {
            return own;
        }
        for (Direction dir : Direction.values()) {
            SteamSegment neighbour = getSegment(level, pos.relative(dir));
            if (neighbour != null) {
                return neighbour;
            }
        }
        SteamSegment created = getOrCreateSegment(level, pos);
        if (created != null) {
            return created;
        }
        for (Direction dir : Direction.values()) {
            created = getOrCreateSegment(level, pos.relative(dir));
            if (created != null) {
                return created;
            }
        }
        return null;
    }

    /** Distinct segments at {@code pos} and its neighbours, creating pools for member neighbours. */
    public List<SteamSegment> adjacentSegments(ServerLevel level, BlockPos pos) {
        Set<SteamSegment> found = new LinkedHashSet<>();
        SteamSegment own = getSegment(level, pos);
        if (own != null) {
            found.add(own);
        }
        for (Direction dir : Direction.values()) {
            SteamSegment neighbour = getSegment(level, pos.relative(dir));
            if (neighbour != null) {
                found.add(neighbour);
            }
        }
        SteamSegment at = getOrCreateSegment(level, pos);
        if (at != null) {
            found.add(at);
        }
        for (Direction dir : Direction.values()) {
            SteamSegment created = getOrCreateSegment(level, pos.relative(dir));
            if (created != null) {
                found.add(created);
            }
        }
        return List.copyOf(found);
    }

    /**
     * First steam segment touching any of {@code cells}, else the first
     * segment of any kind, else {@code null} when nothing is piped in.
     */
    @Nullable
    public SteamSegment adjacentSegment(ServerLevel level, Iterable<BlockPos> cells) {
        SteamSegment first = null;
        for (BlockPos cell : cells) {
            SteamSegment segment = segmentAtOrAdjacent(level, cell);
            if (segment == null) {
                continue;
            }
            if (segment.isCompressibleSteam()) {
                return segment;
            }
            if (first == null) {
                first = segment;
            }
        }
        return first;
    }

    /** One merge/split source: a touched segment pool or a saved share. */
    private static final class SourcePool {
        private final PoolState pool;
        private final MoltaFluidStack template;
        private final Set<BlockPos> members;
        @Nullable
        private final SteamSegment sourceSegment;

        private SourcePool(PoolState pool, MoltaFluidStack template, Set<BlockPos> members,
                           @Nullable SteamSegment sourceSegment) {
            this.pool = pool;
            this.template = template == null ? MoltaFluidStack.EMPTY : template;
            this.members = members;
            this.sourceSegment = sourceSegment;
        }
    }

}
