package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.logic.UpgradeModifierCalc;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachineVisualState;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.block.CoolingJacketBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockItemCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Shared base for single-controller steam processing machines (crusher and
 * furnace): one steam tank (fill-only from outside), an inventory whose
 * module slots accept upgrade modules, bellows counting, steam-saver and
 * auto-eject module checks, and output ejection every 10 ticks.
 */
public abstract class AbstractSteamProcessingBlockEntity extends BlockEntity implements IMoltaMachine {
    public static final int STEAM_CAPACITY_MB = 4000;
    protected static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "steam"));

    protected final MoltaItemInventory inventory;
    protected final MoltaFluidTank steamTank;
    /** Internal steam tank capacity; {@link #STEAM_CAPACITY_MB} unless a machine overrides it. */
    protected final int steamCapacityMb;
    private final MoltaFluidHandler externalFluidHandler = new FillOnlyFluidHandler();
    private final MoltaItemHandler externalItemHandler = new RestrictedItemHandler();
    private final MachineAnimation.DeploySyncGate deploySyncGate = new MachineAnimation.DeploySyncGate();
    private final Map<String, BlockItemCache> ejectCaches = new HashMap<>();

    protected int bellowsCount;
    protected boolean active;
    private boolean lastActiveSync;
    protected int tickCount;
    /** Regulator cap rescanned every 10 server ticks (plus the first tick after load). */
    private double cachedRegulatorCapBar;
    private boolean regulatorCapScanned;
    private SteamPressureLogic.PressureGate lastPressureGate = SteamPressureLogic.PressureGate.OK;
    private float lastRequiredMinBar;
    private float lastRequiredMaxBar;
    /** Real BAR last computed on the server and synced to clients (-1 = never synced). */
    private double syncedPressureBar = -1.0;
    private double lastSentPressureBar = -1.0;
    /** Client-side 10-tick cache for the GUI pressure estimate (bellows + regulator cap). */
    private double clientCachedCapBar;
    private int clientCachedBellows;
    private long clientCacheTick = -10_000L;

    protected AbstractSteamProcessingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            int inventorySlots) {
        this(type, pos, state, inventorySlots, STEAM_CAPACITY_MB);
    }

    protected AbstractSteamProcessingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            int inventorySlots, int steamCapacityMb) {
        super(type, pos, state);
        this.steamCapacityMb = steamCapacityMb;
        this.steamTank = new MoltaFluidTank(steamCapacityMb, stack -> isSteamTankFluid(stack));
        this.inventory = new MoltaItemInventory(inventorySlots) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return AbstractSteamProcessingBlockEntity.this.isInventoryItemValid(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
    }

    protected abstract boolean isInventoryItemValid(int slot, ItemStack stack);

    protected abstract boolean isInputSlot(int slot);

    protected abstract boolean isOutputSlot(int slot);

    protected abstract int[] outputSlots();

    protected abstract int[] moduleSlots();

    protected abstract MachineFootprint footprint();

    protected abstract Direction machineFacing();

    protected abstract void processTick();

    /** Base steam draw per tick (before bellows/overpressure/efficiency modifiers). */
    public abstract int baseSteamPerTick();


    /** True while a cooling jacket faces one of this machine's cells with coolant. */
    protected boolean coolingJacketActive;

    /** Whether this machine accepts parallel chamber modules (grower overrides to false). */
    public boolean allowsParallelChamber() {
        return true;
    }

    /**
     * Stacked parallel chamber count in the module slots (clamped to 3).
     * The item is matched by registry path so a future item needs no
     * code change here; machines that cannot parallelise report 0.
     */
    public int parallelCount() {
        if (!allowsParallelChamber()) {
            return 0;
        }
        int count = 0;
        for (int slot : moduleSlots()) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (key != null && "parallel_chamber".equals(key.getPath())) {
                    count += stack.getCount();
                }
            }
        }
        return UpgradeModifierCalc.clampParallel(count);
    }

    /** Items processed per cycle: 1 plus the fitted parallel chamber count. */
    public int batchSize() {
        return UpgradeModifierCalc.batchSize(parallelCount());
    }

    /** A copy of {@code stack} scaled to {@code batch} repetitions (count multiplied). */
    protected static ItemStack scaled(ItemStack stack, int batch) {
        ItemStack copy = stack.copy();
        if (!copy.isEmpty() && batch > 1) {
            copy.setCount(copy.getCount() * batch);
        }
        return copy;
    }

    /** A copy of {@code stack} scaled to {@code batch} repetitions (amount multiplied). */
    protected static MoltaFluidStack scaledFluid(MoltaFluidStack stack, int batch) {
        MoltaFluidStack copy = stack.copy();
        if (!copy.isEmpty() && batch > 1) {
            copy.setAmount(copy.getAmount() * batch);
        }
        return copy;
    }

    /** True for the parallel chamber module item (matched by registry path). */
    protected static boolean isParallelChamber(ItemStack stack) {
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && "parallel_chamber".equals(key.getPath());
    }

    /** Whole repetitions the given slot can supply at {@code perBatch} units each, capped by the batch size. */
    protected int availableBatches(int slot, int perBatch) {
        int requested = batchSize();
        if (perBatch <= 0) {
            return requested;
        }
        return Math.min(requested, inventory.getStackInSlot(slot).getCount() / perBatch);
    }

    /** Comparator signal: exact progress ratio x15. */
    public int comparatorOutput() {
        int ticks = effectiveTicksValue();
        int progress = progressValue();
        if (ticks <= 0 || progress <= 0) {
            return 0;
        }
        int signal = (int) Math.round(15.0 * Math.min(1.0, progress / (double) ticks));
        return Math.max(0, Math.min(15, signal));
    }

    /** Whether progress is retained while the machine idles. */
    protected boolean retainProgressAcrossIdle() {
        return false;
    }

    public boolean hasOverpressure() {
        return false;
    }

    /** Steam pressure profile: heavy machines by default, precision machines override. */
    public SteamPressureLogic.Profile pressureProfile() {
        return SteamPressureLogic.Profile.HEAVY;
    }

    /**
     * Steam segment touching this machine's footprint, when piped into a
     * pool (server only). Prefers a steam segment over any other fluid
     * pool that happens to touch a footprint cell.
     */
    @Nullable
    public SteamSegment adjacentPoolSegment() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
        java.util.Set<BlockPos> cells = new java.util.LinkedHashSet<>();
        cells.add(worldPosition);
        try {
            cells.addAll(com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                    worldPosition, machineFacing(), footprint()));
        } catch (RuntimeException ignored) {
            // Footprint not ready yet; the controller cell probe still applies.
        }
        SteamSegment first = null;
        for (BlockPos cell : cells) {
            SteamSegment segment = manager.segmentAtOrAdjacent(serverLevel, cell);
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

    /** True while the feeding pool (or, unpiped, the steam tank) holds superheated steam. */
    public boolean isSuperheatedSteam() {
        SteamSegment segment = adjacentPoolSegment();
        if (segment != null) {
            return segment.isSuperheated();
        }
        return !steamTank.getFluid().isEmpty()
                && steamTank.getFluid().getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    /**
     * Client-side superheated check for the GUI readout: the synced tank fluid
     * when present, otherwise whether this tank refuses ordinary steam at all
     * (superheated-only machines).
     */
    public boolean isClientSuperheatedSteam() {
        if (!steamTank.getFluid().isEmpty()) {
            return steamTank.getFluid().getFluid() == ModFluids.SUPERHEATED_STEAM.get();
        }
        return !isSteamTankFluid(new MoltaFluidStack(ModFluids.STEAM.get(), 1));
    }

    /**
     * Client-side pressure estimate from the menu-synced steam amount: recounts
     * bellows and scans regulators on the client level, which the server-side
     * {@link #currentPressureBar()} cannot do.
     */
    public double estimateClientPressureBar(int syncedSteamMb) {
        refreshClientPressureCache();
        return SteamPressureLogic.computeBar(syncedSteamMb, steamCapacityMb,
                isClientSuperheatedSteam(), clientCachedBellows, clientCachedCapBar);
    }

    /** Regulator cap for the GUI readout: cached on the client, rescanned at most every 10 ticks. */
    public double clientRegulatorCapBar() {
        refreshClientPressureCache();
        return clientCachedCapBar;
    }

    /** Refreshes the client bellows/regulator cache when it is at least 10 ticks old. */
    private void refreshClientPressureCache() {
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (now - clientCacheTick < 10L) {
            return;
        }
        clientCacheTick = now;
        try {
            clientCachedBellows = IMoltaMachine.countFacingBellows(
                    level, worldPosition, machineFacing(), footprint());
        } catch (RuntimeException ignored) {
            // Client footprint not ready yet; fall back to the last synced count.
            clientCachedBellows = bellowsCount;
        }
        clientCachedCapBar = scanRegulatorCapBar();
    }

    /**
     * Current steam pressure in BAR. A piped-in segment reports its real
     * pool pressure; an unpiped machine falls back to its own tank fill.
     * Either way a feeding pressure regulator clamps the reading.
     */
    public double currentPressureBar() {
        SteamSegment segment = adjacentPoolSegment();
        if (segment != null) {
            double bar = segment.pressureBar();
            if (bar <= 0.0 && steamTank.getFluidAmount() > 0) {
                bar = SteamPressureLogic.computeBar(steamTank.getFluidAmount(), steamCapacityMb,
                        isSuperheatedSteam(), bellowsCount, cachedRegulatorCapBar);
                if (segment.effectiveSupplyMb() > 0 && segment.supplyRatedMbar() > 0) {
                    bar = Math.max(bar, segment.supplyRatedMbar() / 1000.0);
                }
            }
            if (cachedRegulatorCapBar > 0.0) {
                bar = Math.min(bar, cachedRegulatorCapBar);
            }
            return Math.max(0.0, Math.min(SteamPressureLogic.MAX_BAR, bar));
        }
        return SteamPressureLogic.computeBar(steamTank.getFluidAmount(), steamCapacityMb,
                isSuperheatedSteam(), bellowsCount, cachedRegulatorCapBar);
    }

    public SteamPressureLogic.Band currentPressureBand() {
        return SteamPressureLogic.classify(currentPressureBar(), pressureProfile(), isSuperheatedSteam());
    }

    public SteamPressureLogic.PressureGate getLastPressureGate() {
        return lastPressureGate;
    }

    public float getLastRequiredMinBar() {
        return lastRequiredMinBar;
    }

    public float getLastRequiredMaxBar() {
        return lastRequiredMaxBar;
    }

    /** Evaluates and records a recipe pressure window against the current real pressure. */
    protected SteamPressureLogic.PressureGate evaluateRecipePressure(float minBar, float maxBar) {
        this.lastRequiredMinBar = minBar;
        this.lastRequiredMaxBar = maxBar;
        this.lastPressureGate = SteamPressureLogic.evaluateRecipePressure(currentPressureBar(), minBar, maxBar);
        return this.lastPressureGate;
    }

    protected void clearRecipePressureRequirement() {
        this.lastPressureGate = SteamPressureLogic.PressureGate.OK;
        this.lastRequiredMinBar = 0.0F;
        this.lastRequiredMaxBar = 0.0F;
    }

    /**
     * True when the recipe has no pressure window or the current pressure is inside it.
     * Records the last gate for display and plays the overpressure wait cue when too high.
     */
    protected boolean passesRecipePressure(float minBar, float maxBar) {
        if (!SteamPressureLogic.hasPressureRequirement(minBar, maxBar)) {
            clearRecipePressureRequirement();
            return true;
        }
        SteamPressureLogic.PressureGate gate = evaluateRecipePressure(minBar, maxBar);
        if (gate == SteamPressureLogic.PressureGate.OK) {
            return true;
        }
        if (gate == SteamPressureLogic.PressureGate.TOO_HIGH) {
            emitOverpressureWarningTick();
        }
        return false;
    }

    /** Soft overpressure wait cue shared by all processing machines; no chat output. */
    protected void emitOverpressureWarningTick() {
        if (tickCount % 25 != 0 || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.playSound(null, worldPosition, ModSounds.RELIEF_HISS.get(), SoundSource.BLOCKS, 0.18F, 1.15F);
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(),
                worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5,
                2, 0.18, 0.12, 0.18, 0.02);
    }

    /**
     * Pressure in BAR as this side can read it: on the client the value the
     * server actually computed (falling back to the tank estimate before the
     * first sync), on the server the real pool pressure. GUI, goggles HUD,
     * pressure gauge and Jade all read this one value.
     */
    public double displayPressureBar() {
        if (level != null && level.isClientSide()) {
            return syncedPressureBar >= 0.0 ? syncedPressureBar : estimateClientPressureBar(getSteamAmount());
        }
        return currentPressureBar();
    }

    /** The single band shown everywhere for {@link #displayPressureBar()}. */
    public SteamPressureLogic.Band displayPressureBand() {
        return SteamPressureLogic.classify(displayPressureBar(), SteamPressureLogic.Profile.HEAVY,
                isSuperheatedSteamForDisplay());
    }

    /** The single boost multiplier shown everywhere for {@link #displayPressureBar()}. */
    public double displayPressureMultiplier() {
        return SteamPressureLogic.speedMultiplier(displayPressureBand(), SteamPressureLogic.Profile.HEAVY,
                displayPressureBar(), isSuperheatedSteamForDisplay());
    }

    private boolean isSuperheatedSteamForDisplay() {
        return level != null && level.isClientSide() ? isClientSuperheatedSteam() : isSuperheatedSteam();
    }

    /**
     * Animation stage driven by the real pressure: the synced BAR, the
     * overpressure core (or an overpressured feeding segment), the
     * bellows and the steam kind feed
     * {@link MachineVisualState#effectiveVisualStage}.
     */
    public int visualStage() {
        boolean client = level != null && level.isClientSide();
        boolean overpressure = hasOverpressure();
        if (!overpressure && !client) {
            SteamSegment segment = adjacentPoolSegment();
            overpressure = segment != null && segment.isOverpressured();
        }
        boolean superheated = client ? isClientSuperheatedSteam() : isSuperheatedSteam();
        return MachineVisualState.effectiveVisualStage(displayPressureBar(), overpressure,
                bellowsCount, superheated);
    }

    public float overdriveByproductBonus() {
        return SteamPressureLogic.overdriveByproductBonus(currentPressureBar());
    }

    public boolean hasPrecisionBonus() {
        return SteamPressureLogic.hasPrecisionBonus(currentPressureBand(), pressureProfile());
    }

    private double pressureSpeedMultiplier() {
        double bar = currentPressureBar();
        return SteamPressureLogic.speedMultiplier(bar, pressureProfile(), isSuperheatedSteam());
    }

    public double resolveRegulatorCapBar() {
        if (level == null || level.isClientSide()) {
            return 0.0;
        }
        return cachedRegulatorCapBar;
    }

    /** Regulator scan shared by the server cap and the client GUI estimate. */
    private double scanRegulatorCapBar() {
        double cap = 0.0;
        java.util.Set<BlockPos> cells = new java.util.HashSet<>();
        cells.add(worldPosition);
        try {
            cells.addAll(com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                    worldPosition, machineFacing(), footprint()));
        } catch (RuntimeException ignored) {
            // Footprint not ready yet; the controller cell scan below still applies.
        }
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                BlockPos neighborPos = cell.relative(dir);
                if (!level.isLoaded(neighborPos)) {
                    continue;
                }
                if (level.getBlockEntity(neighborPos) instanceof PressureRegulatorBlockEntity regulator
                        && level.getBlockState(neighborPos).getBlock() instanceof PressureRegulatorBlock
                        && level.getBlockState(neighborPos).getValue(PressureRegulatorBlock.FACING) == dir.getOpposite()) {
                    double target = regulator.getTargetBar();
                    if (target > 0.0 && (cap == 0.0 || target < cap)) {
                        cap = target;
                    }
                }
            }
        }
        return cap;
    }

    /** Safety vent: at overpressure, every 30 ticks a small steam release instead of any damage. */
    private void maybeVentOverpressure(ServerLevel serverLevel) {
        if (tickCount % 30 != 0 || currentPressureBand() != SteamPressureLogic.Band.OVERPRESSURE
                || steamTank.getFluidAmount() <= 0) {
            return;
        }
        int vented = Math.min(120, steamTank.getFluidAmount());
        if (vented <= 0) {
            return;
        }
        steamTank.drain(vented, MoltaFluidHandler.FluidAction.EXECUTE);
        MoltaSoundCues.playSteamPuff(serverLevel, worldPosition, SoundSource.BLOCKS, 0.18F, 1.0F);
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(),
                worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5,
                8, 0.2, 0.3, 0.2, 0.05);
        setChanged();
    }

    public boolean hasByproductSieve() {
        for (int slot : moduleSlots()) {
            if (inventory.getStackInSlot(slot).is(ModItems.BYPRODUCT_SIEVE.get())) {
                return true;
            }
        }
        return false;
    }


    @Override
    public boolean isWasteHeatSource() {
        return true;
    }

    @Override
    public int consumingSteamPerTick() {
        return active ? steamPerTickFor(baseSteamPerTick()) : 0;
    }

    /** Progress snapshot hook for dirty checking; subclasses expose their counter. */
    protected int progressValue() {
        return 0;
    }

    /** Effective-ticks snapshot hook for dirty checking. */
    protected int effectiveTicksValue() {
        return 0;
    }

    private String inventorySnapshot() {
        StringBuilder snapshot = new StringBuilder();
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            snapshot.append(stack.getItem()).append(':').append(stack.getCount()).append(';');
        }
        return snapshot.toString();
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public MoltaFluidTank getSteamTank() {
        return steamTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getSteamCapacityMb() {
        return steamCapacityMb;
    }

    public int getBellowsCount() {
        return bellowsCount;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    protected void setActive(boolean value) {
        this.active = value;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F,
                steamTank.getFluidAmount() / (float) steamCapacityMb));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!MachineFootprint.isCascadeSuppressed() && !HammerPickupHelper.isSuppressingDrop(pos)) {
            dropMachineContents(level, pos);
        }
    }

    protected boolean hasSteamSaver() {
        for (int slot : moduleSlots()) {
            if (inventory.getStackInSlot(slot).is(ModItems.STEAM_SAVER_VALVE.get())) {
                return true;
            }
        }
        return false;
    }

    protected boolean hasAutoEject() {
        for (int slot : moduleSlots()) {
            if (inventory.getStackInSlot(slot).is(ModItems.AUTO_EJECT_GEAR.get())) {
                return true;
            }
        }
        return false;
    }

    protected int steamPerTickFor(int baseSteamPerTick) {
        int base = UpgradeModifierCalc.effectiveSteamPerTick(baseSteamPerTick, bellowsCount, hasOverpressure(),
                hasSteamSaver(), coolingJacketActive, parallelCount());
        double bar = currentPressureBar();
        double pressureMult = SteamPressureLogic.speedMultiplier(bar, pressureProfile(), isSuperheatedSteam());
        double efficiencyMult = SteamPressureLogic.steamEfficiencyMultiplier(bar, pressureProfile(),
                isSuperheatedSteam());
        return Math.max(1, (int) Math.round(base * pressureMult * efficiencyMult));
    }

    /** True when a cooling jacket faces a footprint cell and holds at least 2 mB coolant. */
    private boolean scanCoolingJacket(ServerLevel serverLevel) {
        for (BlockPos cell : com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, machineFacing(), footprint())) {
            for (Direction dir : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
                BlockPos neighborPos = cell.relative(dir);
                BlockState neighbor = serverLevel.getBlockState(neighborPos);
                if (neighbor.is(ModBlocks.COOLING_JACKET.get())
                        && neighbor.getValue(CoolingJacketBlock.FACING) == dir.getOpposite()
                        && serverLevel.getBlockEntity(neighborPos) instanceof CoolingJacketBlockEntity jacket
                        && jacket.getCoolantAmount() >= CoolingJacketBlockEntity.COOLANT_PER_TICK) {
                    return true;
                }
            }
        }
        return false;
    }

    protected int effectiveTicksFor(int baseTicks) {
        return UpgradeModifierCalc.effectiveTicks(baseTicks,
                UpgradeModifierCalc.totalSpeedMult(bellowsCount, hasOverpressure(), false)
                        * pressureSpeedMultiplier());
    }

    protected boolean consumeSteam(int amount) {
        if (amount <= 0) {
            return true;
        }
        SteamSegment segment = adjacentPoolSegment();
        if (segment != null) {
            MoltaFluidStack template = segment.getFluidTemplate();
            if (!template.isEmpty() && isSteamTankFluid(template)) {
                int draw = SteamPressureNetworkLogic.computeConsumerDrawMb(
                        amount, segment.pressureMbar(), segment.isSuperheated());
                if (draw <= 0) {
                    return false;
                }
                MoltaFluidStack simulated = segment.drain(template.copyWithAmount(draw),
                        MoltaFluidHandler.FluidAction.SIMULATE, draw);
                if (simulated.getAmount() < draw) {
                    return false;
                }
                MoltaFluidStack drained = segment.drain(template.copyWithAmount(draw),
                        MoltaFluidHandler.FluidAction.EXECUTE, draw);
                if (drained.getAmount() < draw) {
                    return false;
                }
                segment.recordDemandFlow(drained.getAmount());
                setChanged();
                return true;
            }
        }
        if (steamTank.getFluidAmount() < amount) {
            return false;
        }
        steamTank.drain(amount, MoltaFluidHandler.FluidAction.EXECUTE);
        setChanged();
        return true;
    }

    /**
     * Drains an impact steam pulse in one shot from the connected steam pool
     * (falling back to the internal tank). If less than {@code pulseMb} is
     * available, drains whatever remains without stalling processing.
     */
    protected void consumeImpactSteamPulse(int pulseMb) {
        if (pulseMb <= 0) {
            return;
        }
        int remaining = pulseMb;
        SteamSegment segment = adjacentPoolSegment();
        if (segment != null) {
            MoltaFluidStack template = segment.getFluidTemplate();
            if (!template.isEmpty() && isSteamTankFluid(template)) {
                MoltaFluidStack drained = segment.drain(template.copyWithAmount(remaining),
                        MoltaFluidHandler.FluidAction.EXECUTE, remaining);
                remaining -= drained.getAmount();
                if (drained.getAmount() > 0) {
                    segment.recordDemandFlow(drained.getAmount());
                    setChanged();
                }
            }
        }
        if (remaining > 0 && steamTank.getFluidAmount() > 0) {
            int fromTank = Math.min(remaining, steamTank.getFluidAmount());
            steamTank.drain(fromTank, MoltaFluidHandler.FluidAction.EXECUTE);
            setChanged();
        }
    }

    /** True when every output slot is filled to its stack limit. */
    public boolean isOutputFull() {
        int[] slots = outputSlots();
        if (slots.length == 0) {
            return false;
        }
        for (int slot : slots) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                return false;
            }
            int limit = Math.min(stack.getMaxStackSize(), inventory.getSlotLimit(slot));
            if (stack.getCount() < limit) {
                return false;
            }
        }
        return true;
    }

    /** True when the full {@code stack} fits into the output slots (merge-aware). */
    protected boolean canFitInOutputs(ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        int needed = stack.getCount();
        for (int slot : outputSlots()) {
            ItemStack existing = inventory.getStackInSlot(slot);
            if (existing.isEmpty()) {
                needed -= Math.min(needed, inventory.getSlotLimit(slot));
            } else if (ItemStack.isSameItemSameComponents(existing, stack)) {
                int space = Math.min(existing.getMaxStackSize(), inventory.getSlotLimit(slot)) - existing.getCount();
                if (space > 0) {
                    needed -= Math.min(needed, space);
                }
            }
            if (needed <= 0) {
                return true;
            }
        }
        return needed <= 0;
    }

    /** Inserts as much of {@code stack} as fits into the output slots; returns the remainder. */
    protected ItemStack insertIntoOutputs(ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int slot : outputSlots()) {
            if (remaining.isEmpty()) {
                break;
            }
            remaining = inventory.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    protected void consumeFromSlot(int slot, int count) {
        if (count <= 0) {
            return;
        }
        inventory.extractItem(slot, count, false);
    }

    /** Server tick template shared by every processing machine. */
    public final void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        bellowsCount = IMoltaMachine.countFacingBellows(level, worldPosition, machineFacing(), footprint());
        coolingJacketActive = scanCoolingJacket(serverLevel);
        if (!regulatorCapScanned || tickCount % 10 == 0) {
            cachedRegulatorCapBar = scanRegulatorCapBar();
            regulatorCapScanned = true;
        }
        int bellowsBefore = bellowsCount;
        boolean activeBefore = active;
        int steamBefore = steamTank.getFluidAmount();
        int progressBefore = progressValue();
        int effectiveTicksBefore = effectiveTicksValue();
        String inventoryBefore = inventorySnapshot();
        if (tickCount % 10 == 0) {
            if (hasAutoEject()) {
                tryEjectOutputs(serverLevel);
            }
            pushItemsToAdjacentItemPipes(serverLevel);
        }
        processTick();
        if (active && tickCount % 10 == 0) {
            SteamPressureLogic.Band band = currentPressureBand();
            if (band == SteamPressureLogic.Band.HIGH || band == SteamPressureLogic.Band.OVERPRESSURE) {
                serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                        worldPosition.getX() + 0.5D, worldPosition.getY() + 1.0D, worldPosition.getZ() + 0.5D,
                        2, 0.25D, 0.15D, 0.25D, 0.05D);
            }
        }
        maybeVentOverpressure(serverLevel);
        syncEffectivePressure(serverLevel);
        syncLitState(serverLevel);
        syncMachineFluids(serverLevel);
        syncDisplayItem(serverLevel);
        if (active != lastActiveSync) {
            lastActiveSync = active;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        if (active != activeBefore || bellowsCount != bellowsBefore
                || steamTank.getFluidAmount() != steamBefore
                || progressValue() != progressBefore || effectiveTicksValue() != effectiveTicksBefore
                || !inventorySnapshot().equals(inventoryBefore)) {
            setChanged();
        }
    }

    /**
     * Publishes the real pressure to clients at most every 10 ticks when it
     * moved by 0.05 BAR or more, so the GUI shows exactly the server value.
     */
    private void syncEffectivePressure(ServerLevel serverLevel) {
        syncedPressureBar = currentPressureBar();
        if (tickCount % 10 != 0) {
            return;
        }
        if (lastSentPressureBar >= 0.0 && Math.abs(syncedPressureBar - lastSentPressureBar) < 0.05) {
            return;
        }
        lastSentPressureBar = syncedPressureBar;
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    protected void tryEjectOutputs(ServerLevel serverLevel) {
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, machineFacing(), footprint());
        var cellSet = new java.util.HashSet<>(cells);
        for (int slot : outputSlots()) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (BlockPos cell : cells) {
                for (Direction dir : Direction.values()) {
                    if (remaining.isEmpty()) {
                        break;
                    }
                    BlockPos neighborPos = cell.relative(dir);
                    if (cellSet.contains(neighborPos)) {
                        continue;
                    }
                    String key = neighborPos.toString() + "|" + dir.getOpposite().getSerializedName();
                    BlockItemCache cache = ejectCaches.computeIfAbsent(key,
                            k -> MoltaTransfer.get().createItemCache( serverLevel,
                                    neighborPos, dir.getOpposite()));
                    MoltaItemHandler dest = cache.getCapability();
                    if (dest == null || dest == externalItemHandler) {
                        continue;
                    }
                    for (int destSlot = 0; destSlot < dest.getSlots() && !remaining.isEmpty(); destSlot++) {
                        ItemStack simRemainder = dest.insertItem(destSlot, remaining, true);
                        int accepted = remaining.getCount() - simRemainder.getCount();
                        if (accepted <= 0) {
                            continue;
                        }
                        ItemStack offer = remaining.copy();
                        offer.setCount(accepted);
                        ItemStack execRemainder = dest.insertItem(destSlot, offer, false);
                        int moved = accepted - execRemainder.getCount();
                        if (moved > 0) {
                            remaining = remaining.copy();
                            remaining.shrink(moved);
                            setChanged();
                        }
                    }
                }
                if (remaining.isEmpty()) {
                    break;
                }
            }
            inventory.setStackInSlot(slot, remaining);
        }
    }

    /**
     * Pushes up to {@code maxMb} of {@code tank}'s fluid into adjacent Molta
     * fluid pipes whose face toward this machine is NORMAL. The pipe's rating
     * and fluid match are respected; non-pipe neighbours are left untouched.
     */
    protected void pushFluidToAdjacentPipes(ServerLevel serverLevel, MoltaFluidTank tank, int maxMb) {
        if (maxMb <= 0 || tank.getFluidAmount() <= 0) {
            return;
        }
        MoltaFluidStack fluid = tank.getFluidInTank(0);
        if (fluid.isEmpty()) {
            return;
        }
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, machineFacing(), footprint());
        var cellSet = new java.util.HashSet<>(cells);
        int remaining = Math.min(maxMb, fluid.getAmount());
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    return;
                }
                BlockPos neighborPos = cell.relative(dir);
                if (cellSet.contains(neighborPos) || !serverLevel.isLoaded(neighborPos)) {
                    continue;
                }
                if (!(serverLevel.getBlockEntity(neighborPos) instanceof FluidPipeBlockEntity pipe)) {
                    continue;
                }
                Direction pipeSide = dir.getOpposite();
                if (pipe.connection(pipeSide) != PipeConnection.NORMAL) {
                    continue;
                }
                MoltaFluidStack poolFluid = pipe.getPoolFluid();
                if (!poolFluid.isEmpty() && !poolFluid.isFluidEqual(fluid)) {
                    continue;
                }
                MoltaFluidStack offer = fluid.copyWithAmount(remaining);
                if (!pipe.canCarry(offer)) {
                    continue;
                }
                MoltaFluidHandler dest = pipe.handler(pipeSide);
                int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
                if (accepted <= 0) {
                    continue;
                }
                offer.setAmount(accepted);
                int moved = dest.fill(offer, MoltaFluidHandler.FluidAction.EXECUTE);
                if (moved > 0) {
                    tank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                    remaining -= moved;
                    setChanged();
                }
            }
        }
    }

    /**
     * Pushes output slots into adjacent Molta item pipes whose face toward
     * this machine is NORMAL. Items travel through the pipe network's NORMAL
     * faces, so filters and destination inventories accept them as usual.
     */
    protected void pushItemsToAdjacentItemPipes(ServerLevel serverLevel) {
        int[] slots = outputSlots();
        if (slots.length == 0) {
            return;
        }
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, machineFacing(), footprint());
        var cellSet = new java.util.HashSet<>(cells);
        for (int slot : slots) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            boolean movedAny = false;
            for (BlockPos cell : cells) {
                for (Direction dir : Direction.values()) {
                    if (remaining.isEmpty()) {
                        break;
                    }
                    BlockPos neighborPos = cell.relative(dir);
                    if (cellSet.contains(neighborPos) || !serverLevel.isLoaded(neighborPos)) {
                        continue;
                    }
                    if (!(serverLevel.getBlockEntity(neighborPos) instanceof ItemPipeBlockEntity pipe)) {
                        continue;
                    }
                    Direction pipeSide = dir.getOpposite();
                    if (pipe.connection(pipeSide) != PipeConnection.NORMAL) {
                        continue;
                    }
                    ItemStack simulated = pipe.pushIntoNetwork(remaining.copy(), pipeSide, true);
                    int insertable = remaining.getCount() - simulated.getCount();
                    if (insertable <= 0) {
                        continue;
                    }
                    ItemStack offer = remaining.copyWithCount(insertable);
                    ItemStack left = pipe.pushIntoNetwork(offer, pipeSide, false);
                    int moved = insertable - left.getCount();
                    if (moved > 0) {
                        remaining.shrink(moved);
                        movedAny = true;
                    }
                }
                if (remaining.isEmpty()) {
                    break;
                }
            }
            if (movedAny) {
                inventory.setStackInSlot(slot, remaining);
                setChanged();
            }
        }
    }

    protected static boolean isSteam(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || stack.is(STEAM_TAG);
    }

    /**
     * Which fluid the steam tank accepts. Defaults to ordinary steam;
     * high-tier machines override this to accept only superheated steam.
     * Only invoked after construction completes.
     */
    protected boolean isSteamTankFluid(MoltaFluidStack stack) {
        return isSteam(stack);
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        deploySyncGate.onLoad(level);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.save(output.child("Inventory"));
        steamTank.save(output.child("SteamTank"));
        output.putInt("Bellows", bellowsCount);
        output.putBoolean("Active", active);
        output.putInt("TickCount", tickCount);
        output.putDouble("PressureBar", syncedPressureBar);
        output.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::load);
        input.child("SteamTank").ifPresent(steamTank::load);
        bellowsCount = input.getIntOr("Bellows", 0);
        active = input.getBooleanOr("Active", false);
        lastActiveSync = active;
        tickCount = input.getIntOr("TickCount", 0);
        syncedPressureBar = input.getDoubleOr("PressureBar", -1.0);
        lastSentPressureBar = syncedPressureBar;
        if (input.getBooleanOr("Deployed", false)) {
            deploySyncGate.onLoadedDeployed(level);
        }
        regulatorCapScanned = false;
        initSyncedDisplay(getDisplayStack());
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        deploySyncGate.filterUpdateTag(tag, level);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Mirrors {@link #active} into the block's LIT state property when the block defines one. */
    protected void syncLitState(ServerLevel serverLevel) {
        com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
    }

    /** Hook for subclasses to push tank changes to clients; default no-op. */
    protected void syncMachineFluids(ServerLevel serverLevel) {
    }

    private ItemStack lastSyncedDisplay = ItemStack.EMPTY;

    /** The stack shown inside the machine (default: first inventory slot). */
    protected ItemStack getDisplayStack() {
        return inventory.getSlots() > 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY;
    }

    /** Pushes a display-item change to clients; item type/component changes only, never count. */
    protected void syncDisplayStack(ServerLevel serverLevel, @Nullable ItemStack current) {
        ItemStack stack = current == null ? ItemStack.EMPTY : current;
        boolean bothEmpty = stack.isEmpty() && lastSyncedDisplay.isEmpty();
        if (bothEmpty) {
            return;
        }
        if (stack.isEmpty() != lastSyncedDisplay.isEmpty()
                || !ItemStack.isSameItemSameComponents(stack, lastSyncedDisplay)) {
            lastSyncedDisplay = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Syncs {@link #getDisplayStack()} to clients when it changed. */
    protected void syncDisplayItem(ServerLevel serverLevel) {
        syncDisplayStack(serverLevel, getDisplayStack());
    }

    /** Seeds the synced display snapshot after loading (see {@code loadAdditional}). */
    protected void initSyncedDisplay(@Nullable ItemStack current) {
        lastSyncedDisplay = (current == null || current.isEmpty()) ? ItemStack.EMPTY : current.copyWithCount(1);
    }

    /** External fluid view: one fill-only live-steam input tank. */
    private final class FillOnlyFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? steamTank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return steamCapacityMb;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && isSteamTankFluid(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (tankNotValid(resource)) {
                return 0;
            }
            return steamTank.fill(resource, action);
        }

        private boolean tankNotValid(MoltaFluidStack resource) {
            return resource.isEmpty() || !isSteamTankFluid(resource);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return steamTank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            steamTank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            steamTank.onFinalCommit();
        }
    }

    /** External item view: insert into input slots only, extract from output slots only. */
    private final class RestrictedItemHandler implements MoltaItemHandler {
        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isInputSlot(slot) || !isInventoryItemValid(slot, stack)) {
                return stack;
            }
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!isOutputSlot(slot)) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isInputSlot(slot) && isInventoryItemValid(slot, stack);
        }

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(inventory);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, inventory);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(inventory);
        }
    }
}
