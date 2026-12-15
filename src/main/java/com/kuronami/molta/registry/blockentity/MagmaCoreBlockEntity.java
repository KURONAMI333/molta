package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.MagmaCoreSolver;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;

/**
 * Magma Core controller: owns the 5x5x5..9x9x7 shell simulation.
 * Five tanks (water + superheated steam at 64,000 mB, blaze fuel / coolant /
 * catalyst oil at 16,000 mB) and four forge slots (three inputs, one output).
 * The shell is revalidated on a 10-tick debounce after neighbour changes and
 * periodically every 40 ticks; an unloaded chunk freezes the core instead of
 * breaking it. Heat at the limit for {@link MagmaCoreSolver#SCRAM_TICKS}
 * ticks scrams (stop + cooldown, never an explosion).
 */
public class MagmaCoreBlockEntity extends BlockEntity implements IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 64_000;
    public static final int STEAM_CAPACITY_MB = 64_000;
    public static final int BLAZE_CAPACITY_MB = 16_000;
    public static final int COOLANT_CAPACITY_MB = 16_000;
    public static final int CATALYST_CAPACITY_MB = 16_000;

    public static final int FORGE_STEAM_MB_PER_TICK = 60;
    public static final int FORGE_BASE_TICKS = 200;
    public static final int FORGE_MIN_TEMP_K = 1600;

    public static final int STATE_INVALID = 0;
    public static final int STATE_VALID = 1;
    public static final int STATE_SUSPENDED = 2;
    public static final int STATE_SCRAM = 3;

    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return switch (slot) {
                case 0 -> stack.is(ModItems.TEMPERED_BLACKSTEEL_INGOT.get());
                case 1 -> stack.is(ModItems.CINDER_GOLD_INGOT.get());
                case 2 -> stack.is(Items.NETHERITE_SCRAP);
                default -> false;
            };
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final FluidTank waterTank = new FluidTank(WATER_CAPACITY_MB,
            stack -> com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack));
    private final FluidTank steamTank = tank(STEAM_CAPACITY_MB, null);
    private final FluidTank blazeTank = tank(BLAZE_CAPACITY_MB, ModFluids.BLAZE_FUEL.get());
    private final FluidTank coolantTank = tank(COOLANT_CAPACITY_MB, ModFluids.COOLANT_FLUID.get());
    private final FluidTank catalystTank = tank(CATALYST_CAPACITY_MB, ModFluids.CATALYST_OIL.get());
    private final IFluidHandler externalHandler = new CoreHandler();

    private BlockPos origin;
    private int extX;
    private int extY;
    private int extZ;
    private MagmaCoreSolver.State solverState;
    private boolean formed;
    private boolean suspended;
    private boolean dirty;
    private int dirtyAtTick;
    private int tickCount;
    private boolean active;
    private int forgeProgress;
    private int forgeDuration = FORGE_BASE_TICKS;
    private int lastBonus;
    private long lastSteamMilliPerTick;
    private long waterAccumMilli;
    private boolean lastSyncedFormed;
    private boolean lastSyncedActive;
    private int lastSyncedTempK = -1;
    private int lastSyncTick = -100;
    private int clientRenderTempK = 300;

    public MagmaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), pos, state);
        steamTank.setValidator(stack -> stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    }

    private FluidTank tank(int capacity, net.minecraft.world.level.material.Fluid fluid) {
        return new FluidTank(capacity, stack -> fluid == null || stack.getFluid() == fluid) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    // ------------------------------------------------------------------ API

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public FluidTank getBlazeTank() {
        return blazeTank;
    }

    public FluidTank getCoolantTank() {
        return coolantTank;
    }

    public FluidTank getCatalystTank() {
        return catalystTank;
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getBlazeAmount() {
        return blazeTank.getFluidAmount();
    }

    public int getCoolantAmount() {
        return coolantTank.getFluidAmount();
    }

    public int getCatalystAmount() {
        return catalystTank.getFluidAmount();
    }

    @Nullable
    public MagmaCoreSolver.State getSolverState() {
        return solverState;
    }

    @Nullable
    public BlockPos getOrigin() {
        return origin;
    }

    public int getExtX() {
        return extX;
    }

    public int getExtY() {
        return extY;
    }

    public int getExtZ() {
        return extZ;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isValidStructure() {
        return formed && !suspended;
    }

    public boolean isSuspended() {
        return suspended;
    }

    public boolean isScrammed() {
        return solverState != null && solverState.scrammed();
    }

    public int stateCode() {
        if (suspended) {
            return STATE_SUSPENDED;
        }
        if (!formed || solverState == null) {
            return STATE_INVALID;
        }
        return solverState.scrammed() ? STATE_SCRAM : STATE_VALID;
    }

    public int getMaxTempK() {
        return solverState != null ? MagmaCoreSolver.cellTempK(solverState.maxHeat()) : clientRenderTempK;
    }

    public int getMaxRodHeat() {
        return solverState != null ? solverState.maxRodHeat() : 0;
    }

    public int getLastSteamPerTickMb() {
        return (int) (lastSteamMilliPerTick / 1000);
    }

    public int getForgeProgress() {
        return forgeProgress;
    }

    public int getForgeDuration() {
        return forgeDuration;
    }

    /** Heat at/above the warning band drives the comparator to 12..15. */
    public int comparatorOutput() {
        if (!formed || solverState == null || suspended) {
            return 0;
        }
        int heat = solverState.maxHeat();
        if (heat < MagmaCoreSolver.WARN_HEAT) {
            return 0;
        }
        int signal = 12 + (heat - MagmaCoreSolver.WARN_HEAT) * 3
                / Math.max(1, MagmaCoreSolver.MAX_HEAT - MagmaCoreSolver.WARN_HEAT);
        return Math.max(12, Math.min(15, signal));
    }

    public void markDirty() {
        dirty = true;
        dirtyAtTick = tickCount;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        float steam = (float) steamTank.getFluidAmount() / STEAM_CAPACITY_MB;
        float heat = solverState != null
                ? (float) solverState.maxHeat() / MagmaCoreSolver.MAX_HEAT : 0.0F;
        return Math.max(0.0F, Math.min(1.0F, Math.max(steam, heat)));
    }

    @Override
    public IFluidHandler externalFluidHandler() {
        return externalHandler;
    }

    @Override
    public net.neoforged.neoforge.items.IItemHandler externalItemHandler() {
        return null;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        dropContents(level, pos);
    }

    public void dropContents(Level level, BlockPos pos) {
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
    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player p) {
                return new MagmaCoreMenu(windowId, playerInventory, MagmaCoreBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    // ------------------------------------------------------------- ticking

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (dirty && tickCount - dirtyAtTick >= 10) {
            dirty = false;
            rescan(serverLevel);
        } else if (tickCount % 40 == 0) {
            rescan(serverLevel);
        }
        if (!formed || suspended || solverState == null) {
            active = false;
            syncLitState(serverLevel);
            return;
        }

        MagmaCoreSolver.Inputs inputs = new MagmaCoreSolver.Inputs(
                blazeTank.getFluidAmount() > 0,
                waterTank.getFluidAmount() > 0,
                coolantTank.getFluidAmount() > 0,
                catalystTank.getFluidAmount() > 0);
        boolean scramEnabled = MoltaConfig.magmaCoreScramEnabled();
        if (!scramEnabled) {
            solverState.overheatTicks = 0;
            solverState.scramCooldownTicks = 0;
        }
        MagmaCoreSolver.TickStats stats = MagmaCoreSolver.tick(solverState, inputs);
        if (!scramEnabled) {
            solverState.overheatTicks = 0;
            solverState.scramCooldownTicks = 0;
        }
        lastBonus = stats.catalystBonusCount();
        lastSteamMilliPerTick = stats.steamMilli();

        drain(blazeTank, stats.fuelMb());
        drain(coolantTank, stats.coolantMb());
        drain(catalystTank, stats.catalystMb());

        waterAccumMilli += stats.waterMilli();
        if (waterTank.getFluidAmount() <= 0) {
            waterAccumMilli = 0;
        } else {
            long wholeMb = waterAccumMilli / 1000;
            if (wholeMb > 0) {
                int drained = drain(waterTank, (int) Math.min(wholeMb, Integer.MAX_VALUE));
                waterAccumMilli -= (long) drained * 1000;
            }
        }

        long wholeSteamMb = solverState.milliSteam / 1000;
        if (wholeSteamMb > 0) {
            int want = (int) Math.min(wholeSteamMb, STEAM_CAPACITY_MB);
            int filled = steamTank.fill(
                    new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), want),
                    IFluidHandler.FluidAction.EXECUTE);
            solverState.milliSteam -= (long) filled * 1000;
            if (solverState.milliSteam > (long) STEAM_CAPACITY_MB * 1000) {
                solverState.milliSteam = (long) STEAM_CAPACITY_MB * 1000;
            }
        }

        forgeTick();
        active = stats.fuelMb() > 0 || stats.steamMilli() > 0 || forgeProgress > 0;
        syncLitState(serverLevel);
        setChanged();
    }

    private void syncLitState(ServerLevel serverLevel) {
        com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
        int tempK = getMaxTempK();
        boolean stateChanged = formed != lastSyncedFormed || active != lastSyncedActive;
        boolean tempChanged = Math.abs(tempK - lastSyncedTempK) >= 100 && (tickCount - lastSyncTick) >= 20;
        if (stateChanged || tempChanged) {
            lastSyncedFormed = formed;
            lastSyncedActive = active;
            lastSyncedTempK = tempK;
            lastSyncTick = tickCount;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private int drain(FluidTank tank, int amountMb) {
        if (amountMb <= 0) {
            return 0;
        }
        int drained = tank.drain(amountMb, IFluidHandler.FluidAction.EXECUTE).getAmount();
        return drained;
    }

    private void forgeTick() {
        forgeDuration = Math.max(1, FORGE_BASE_TICKS * 100 / (100 + 35 * lastBonus));
        boolean ready = false;
        if (solverState != null && !solverState.scrammed()) {
            int effectiveTempK = MagmaCoreSolver.cellTempK(solverState.maxRodHeat()) + lastBonus * 100;
            ItemStack out = inventory.getStackInSlot(3);
            boolean canOutput = out.isEmpty()
                    || (out.is(ModItems.CORE_ALLOY_INGOT.get()) && out.getCount() < 64);
            ready = effectiveTempK >= FORGE_MIN_TEMP_K
                    && !inventory.getStackInSlot(0).isEmpty()
                    && !inventory.getStackInSlot(1).isEmpty()
                    && !inventory.getStackInSlot(2).isEmpty()
                    && canOutput
                    && steamTank.getFluidAmount() >= FORGE_STEAM_MB_PER_TICK;
        }
        if (!ready) {
            forgeProgress = 0;
            return;
        }
        drain(steamTank, FORGE_STEAM_MB_PER_TICK);
        forgeProgress++;
        if (forgeProgress >= forgeDuration) {
            forgeProgress = 0;
            inventory.extractItem(0, 1, false);
            inventory.extractItem(1, 1, false);
            inventory.extractItem(2, 1, false);
            ItemStack out = inventory.getStackInSlot(3);
            if (out.isEmpty()) {
                inventory.setStackInSlot(3, new ItemStack(ModItems.CORE_ALLOY_INGOT.get(), 1));
            } else {
                out.setCount(out.getCount() + 1);
                inventory.setStackInSlot(3, out);
            }
        }
    }

    // --------------------------------------------------------- shell scan

    private boolean rescan(ServerLevel serverLevel) {
        if (origin != null && extX > 0) {
            MagmaCoreSolver.Result cached = validateAt(serverLevel, origin, extX, extY, extZ);
            if (cached.valid()) {
                adopt(serverLevel, origin, extX, extY, extZ);
                return true;
            }
            if (cached.error() == MagmaCoreSolver.ErrorKind.UNLOADED) {
                suspended = true;
                return false;
            }
        }
        boolean sawUnloaded = false;
        for (int ey = MagmaCoreSolver.MIN_EXT_Y; ey <= MagmaCoreSolver.MAX_EXT_Y; ey++) {
            for (int ex = MagmaCoreSolver.MIN_EXT_XZ; ex <= MagmaCoreSolver.MAX_EXT_XZ; ex++) {
                for (int ez = MagmaCoreSolver.MIN_EXT_XZ; ez <= MagmaCoreSolver.MAX_EXT_XZ; ez++) {
                    for (int oy = 0; oy < ey; oy++) {
                        for (int ox = 0; ox < ex; ox++) {
                            for (int oz = 0; oz < ez; oz++) {
                                BlockPos candidate = worldPosition.offset(-ox, -oy, -oz);
                                if (!serverLevel.isLoaded(candidate)) {
                                    sawUnloaded = true;
                                    continue;
                                }
                                MagmaCoreSolver.Result result =
                                        validateAt(serverLevel, candidate, ex, ey, ez);
                                if (result.valid()) {
                                    adopt(serverLevel, candidate, ex, ey, ez);
                                    return true;
                                }
                                if (result.error() == MagmaCoreSolver.ErrorKind.UNLOADED) {
                                    sawUnloaded = true;
                                }
                            }
                        }
                    }
                }
            }
        }
        formed = false;
        suspended = sawUnloaded;
        // Keep solverState (heat, fuel, overheat, scram cooldown) and the last
        // known origin/extents so a rebuilt shell resumes from the preserved
        // simulation instead of restarting cold; adopt() remaps it if the
        // interior layout changed.
        return false;
    }

    private MagmaCoreSolver.Result validateAt(ServerLevel serverLevel, BlockPos candidateOrigin,
            int ex, int ey, int ez) {
        MagmaCoreSolver.BlockView view = (x, y, z) -> {
            BlockPos cell = candidateOrigin.offset(x, y, z);
            if (!serverLevel.isLoaded(cell)) {
                return null;
            }
            return BuiltInRegistries.BLOCK.getKey(serverLevel.getBlockState(cell).getBlock()).toString();
        };
        MagmaCoreSolver.Result result = MagmaCoreSolver.validateShell(view, ex, ey, ez);
        if (!result.valid()) {
            return result;
        }
        int rx = worldPosition.getX() - candidateOrigin.getX();
        int ry = worldPosition.getY() - candidateOrigin.getY();
        int rz = worldPosition.getZ() - candidateOrigin.getZ();
        if (!MagmaCoreSolver.ID_CONTROLLER.equals(view.blockId(rx, ry, rz))) {
            return MagmaCoreSolver.Result.fail(MagmaCoreSolver.ErrorKind.CONTROLLER_COUNT, rx, ry, rz);
        }
        return result;
    }

    private void adopt(ServerLevel serverLevel, BlockPos newOrigin, int ex, int ey, int ez) {
        MagmaCoreSolver.BlockView view = (x, y, z) -> {
            BlockPos cell = newOrigin.offset(x, y, z);
            if (!serverLevel.isLoaded(cell)) {
                return null;
            }
            return BuiltInRegistries.BLOCK.getKey(serverLevel.getBlockState(cell).getBlock()).toString();
        };
        short[] cells = MagmaCoreSolver.snapshotCells(view, ex, ey, ez);
        int ix = ex - 2;
        int iy = ey - 2;
        int iz = ez - 2;
        if (solverState == null) {
            solverState = new MagmaCoreSolver.State(ix, iy, iz, cells);
        } else if (solverState.dx != ix || solverState.dy != iy || solverState.dz != iz
                || !java.util.Arrays.equals(solverState.cells, cells)) {
            solverState = MagmaCoreSolver.remapState(solverState, ix, iy, iz, cells);
        }
        origin = newOrigin;
        extX = ex;
        extY = ey;
        extZ = ez;
        formed = true;
        suspended = false;
    }

    // ----------------------------------------------------------------- NBT

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.put("BlazeTank", blazeTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CoolantTank", coolantTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CatalystTank", catalystTank.writeToNBT(provider, new CompoundTag()));
        tag.putInt("ForgeProgress", forgeProgress);
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Active", active);
        tag.putInt("RenderTempK", getMaxTempK());
        if (origin != null) {
            tag.putInt("OriginX", origin.getX());
            tag.putInt("OriginY", origin.getY());
            tag.putInt("OriginZ", origin.getZ());
            tag.putInt("ExtX", extX);
            tag.putInt("ExtY", extY);
            tag.putInt("ExtZ", extZ);
        }
        if (solverState != null) {
            int[] cells = new int[solverState.cells.length];
            for (int i = 0; i < cells.length; i++) {
                cells[i] = solverState.cells[i];
            }
            tag.putIntArray("Cells", cells);
            tag.putIntArray("Heat", solverState.heat);
            tag.putIntArray("FuelAccum", solverState.fuelAccum);
            tag.putInt("DimX", solverState.dx);
            tag.putInt("DimY", solverState.dy);
            tag.putInt("DimZ", solverState.dz);
            tag.putLong("MilliSteam", solverState.milliSteam);
            tag.putInt("OverheatTicks", solverState.overheatTicks);
            tag.putInt("ScramCooldownTicks", solverState.scramCooldownTicks);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("BlazeTank")) {
            blazeTank.readFromNBT(provider, tag.getCompound("BlazeTank"));
        }
        if (tag.contains("CoolantTank")) {
            coolantTank.readFromNBT(provider, tag.getCompound("CoolantTank"));
        }
        if (tag.contains("CatalystTank")) {
            catalystTank.readFromNBT(provider, tag.getCompound("CatalystTank"));
        }
        forgeProgress = tag.getInt("ForgeProgress");
        formed = tag.getBoolean("Formed");
        active = tag.getBoolean("Active");
        clientRenderTempK = tag.contains("RenderTempK") ? tag.getInt("RenderTempK") : 300;
        if (tag.contains("OriginX")) {
            origin = new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ"));
            extX = tag.getInt("ExtX");
            extY = tag.getInt("ExtY");
            extZ = tag.getInt("ExtZ");
        }
        if (tag.contains("Cells")) {
            int[] cellInts = tag.getIntArray("Cells");
            int dx = tag.getInt("DimX");
            int dy = tag.getInt("DimY");
            int dz = tag.getInt("DimZ");
            if (dx > 0 && dy > 0 && dz > 0 && cellInts.length == dx * dy * dz) {
                short[] cells = new short[cellInts.length];
                for (int i = 0; i < cellInts.length; i++) {
                    cells[i] = (short) cellInts[i];
                }
                solverState = new MagmaCoreSolver.State(dx, dy, dz, cells);
                int[] heat = tag.getIntArray("Heat");
                if (heat.length == cells.length) {
                    System.arraycopy(heat, 0, solverState.heat, 0, cells.length);
                }
                int[] fuel = tag.getIntArray("FuelAccum");
                if (fuel.length == cells.length) {
                    System.arraycopy(fuel, 0, solverState.fuelAccum, 0, cells.length);
                }
                solverState.milliSteam = tag.getLong("MilliSteam");
                solverState.overheatTicks = tag.getInt("OverheatTicks");
                solverState.scramCooldownTicks = tag.getInt("ScramCooldownTicks");
            }
        }
        // solverState/origin are kept even when unformed so heat and the
        // scram cooldown survive a save/load while the shell is broken.
        lastSyncedFormed = formed;
        lastSyncedActive = active;
        lastSyncedTempK = getMaxTempK();
        lastSyncTick = tickCount;
    }

    /** Lightweight render-only update tag (~100 bytes) instead of full solver arrays (~4 KB). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Active", active);
        tag.putInt("RenderTempK", getMaxTempK());
        if (origin != null) {
            tag.putInt("OriginX", origin.getX());
            tag.putInt("OriginY", origin.getY());
            tag.putInt("OriginZ", origin.getZ());
            tag.putInt("ExtX", extX);
            tag.putInt("ExtY", extY);
            tag.putInt("ExtZ", extZ);
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        formed = tag.getBoolean("Formed");
        active = tag.getBoolean("Active");
        clientRenderTempK = tag.contains("RenderTempK") ? tag.getInt("RenderTempK") : 300;
        if (tag.contains("OriginX")) {
            origin = new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ"));
            extX = tag.getInt("ExtX");
            extY = tag.getInt("ExtY");
            extZ = tag.getInt("ExtZ");
        } else {
            origin = null;
        }
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
            HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag, lookupProvider);
        }
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Controller capability view shared by the controller and its ports:
     * water / blaze / coolant / catalyst are fill-only, steam is drain-only.
     */
    private final class CoreHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 5;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tankFluid(tank).getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tankFluid(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tankFluid(tank).isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            FluidTank target = fillTarget(resource.getFluid());
            return target != null ? target.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.SUPERHEATED_STEAM.get()) {
                return FluidStack.EMPTY;
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return steamTank.drain(maxDrain, action);
        }

        private FluidTank tankFluid(int tank) {
            return switch (tank) {
                case 0 -> waterTank;
                case 1 -> steamTank;
                case 2 -> blazeTank;
                case 3 -> coolantTank;
                default -> catalystTank;
            };
        }

        private FluidTank fillTarget(net.minecraft.world.level.material.Fluid fluid) {
            if (fluid == Fluids.WATER || fluid == ModFluids.CONDENSATE_WATER.get()) {
                return waterTank;
            }
            if (fluid == ModFluids.BLAZE_FUEL.get()) {
                return blazeTank;
            }
            if (fluid == ModFluids.COOLANT_FLUID.get()) {
                return coolantTank;
            }
            if (fluid == ModFluids.CATALYST_OIL.get()) {
                return catalystTank;
            }
            return null;
        }
    }
}
