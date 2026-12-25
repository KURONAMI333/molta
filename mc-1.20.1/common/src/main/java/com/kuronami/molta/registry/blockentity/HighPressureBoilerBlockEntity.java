package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.phys.AABB;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.HighPressureBoilerLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.menu.HighPressureBoilerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * High-pressure boiler controller: burns solid fuel inside the hollow
 * 3xh x3 multiblock shell to make ordinary steam (240 mB/t at h=3) or
 * superheated steam (120 mB/t at h=3). Water consumption scales with the
 * same height multiplier; the per-coal total never changes with height.
 */
public class HighPressureBoilerBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity {
    public static final int WATER_CAPACITY_MB = 8000;
    public static final int STEAM_CAPACITY_MB = 16000;
    public static final int PUSH_MB_PER_TICK = 200;

    private final MoltaItemInventory inventory = new MoltaItemInventory(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == 0) {
                return MoltaPlatform.get().getBurnTime(stack, RecipeType.SMELTING) > 0;
            }
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final MoltaItemInventory containerOutput = new MoltaItemInventory(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final MoltaItemHandler boilerItemHandler =
            BoilerFuelHelper.createExternalHandler(inventory, containerOutput);

    private final MoltaFluidTank waterTank = new MoltaFluidTank(WATER_CAPACITY_MB,
            stack -> com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack));
    private final MoltaFluidTank steamTank = new MoltaFluidTank(STEAM_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.STEAM.get()
                    || stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final MoltaFluidHandler externalHandler = new BoilerHandler();
    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);

    private boolean superheated;
    private boolean overdriveBypass;
    private double burnMb;
    private double burnInitialMb;
    private boolean active;
    private boolean lastActiveSync;
    private int tickCount;
    private int structureHeight;
    /** Matched shell origin relative to this controller cell (synced to clients). */
    private int originDx;
    private int originDy;
    private int originDz;

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);

    public HighPressureBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(), pos, state);
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public MoltaItemInventory getContainerOutput() {
        return containerOutput;
    }

    public MoltaFluidTank getWaterTank() {
        return waterTank;
    }

    public MoltaFluidTank getSteamTank() {
        return steamTank;
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public boolean isSuperheated() {
        return superheated;
    }

    public boolean isOverdriveBypass() {
        return overdriveBypass;
    }

    public void setOverdriveBypass(boolean overdriveBypass) {
        this.overdriveBypass = overdriveBypass;
        setChanged();
    }

    public void toggleOverdriveBypass() {
        setOverdriveBypass(!overdriveBypass);
    }

    public int getStructureHeight() {
        return structureHeight;
    }

    public boolean isStructureValid() {
        return structureHeight > 0;
    }

    /** Minimal corner of the matched 3xh x3 shell (world position, client-safe). */
    public BlockPos getStructureOriginPos() {
        return worldPosition.offset(originDx, originDy, originDz).immutable();
    }

    public int getOriginDx() {
        return originDx;
    }

    public int getOriginDy() {
        return originDy;
    }

    public int getOriginDz() {
        return originDz;
    }

    /** True while the shell cells are swapped for hp_boiler_part placeholders. */
    public boolean isFormed() {
        BlockState state = getBlockState();
        return state.hasProperty(HighPressureBoilerControllerBlock.FORMED)
                && state.getValue(HighPressureBoilerControllerBlock.FORMED);
    }

    public int getBurnMb() {
        return (int) Math.round(burnMb);
    }

    public int getBurnInitialMb() {
        return (int) Math.round(burnInitialMb);
    }

    public float getBurnFraction() {
        return burnInitialMb > 0 ? (float) (burnMb / burnInitialMb) : 0.0F;
    }

    /** Comparator signal: burn fraction x15. */
    public int comparatorOutput() {
        float fraction = getBurnFraction();
        if (fraction <= 0.0F) {
            return 0;
        }
        int signal = (int) Math.round(15.0 * Math.min(1.0F, fraction));
        return Math.max(0, Math.min(15, signal));
    }

    /** Toggles normal/superheated mode, preserving the burned fraction of the current fuel. */
    public void toggleSuperheated() {
        boolean target = !superheated;
        if (burnInitialMb > 0) {
            int oldTotal = HighPressureBoilerLogic.totalSteamPerCoal(superheated);
            int newTotal = HighPressureBoilerLogic.totalSteamPerCoal(target);
            burnMb = burnMb * newTotal / oldTotal;
            burnInitialMb = MoltaConfig.scaleBoilerOutput(newTotal);
        }
        superheated = target;
        setChanged();
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        float water = (float) waterTank.getFluidAmount() / WATER_CAPACITY_MB;
        float steam = (float) steamTank.getFluidAmount() / STEAM_CAPACITY_MB;
        return Math.max(0.0F, Math.min(1.0F, Math.max(water, steam)));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalHandler;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
        return boilerItemHandler;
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
        for (int i = 0; i < containerOutput.getSlots(); i++) {
            ItemStack stack = containerOutput.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                containerOutput.setStackInSlot(i, ItemStack.EMPTY);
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
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new HighPressureBoilerMenu(windowId, playerInventory, HighPressureBoilerBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        boolean suspended = false;
        if (tickCount % 10 == 0) {
            int prevHeight = structureHeight;
            int prevDx = originDx;
            int prevDy = originDy;
            int prevDz = originDz;
            boolean prevFormed = isFormed();
            HighPressureBoilerLogic.StatusResult detected = detectStructure(serverLevel);
            if (detected.suspended()) {
                // A scanned cell is in an unloaded chunk: freeze everything
                // (height, origin, formed shell, production) instead of tearing down.
                suspended = true;
            } else if (detected.valid()) {
                structureHeight = detected.height();
                if (!prevFormed || structureHeight != prevHeight || originDx != prevDx
                        || originDy != prevDy || originDz != prevDz) {
                    formStructure(serverLevel);
                }
            } else {
                if (structureHeight > 0 || prevFormed) {
                    disassemble();
                }
                structureHeight = 0;
                originDx = 0;
                originDy = 0;
                originDz = 0;
            }
            if (structureHeight != prevHeight || originDx != prevDx || originDy != prevDy
                    || originDz != prevDz || isFormed() != prevFormed) {
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
        boolean produced = false;
        if (!suspended && structureHeight > 0) {
            int steamOut = MoltaConfig.scaleBoilerOutput(HighPressureBoilerLogic.steamPerTick(structureHeight, superheated));
            int waterNeed = MoltaConfig.scaleBoilerOutput(HighPressureBoilerLogic.waterPerTick(structureHeight));
            Fluid modeFluid = superheated ? ModFluids.SUPERHEATED_STEAM.get() : ModFluids.STEAM.get();
            MoltaFluidStack currentSteam = steamTank.getFluidInTank(0);
            boolean tankFluidOk = currentSteam.isEmpty() || currentSteam.getFluid() == modeFluid;
            if (burnMb <= 0 && tankFluidOk && waterTank.getFluidAmount() > 0
                    && steamTank.getSpace() >= steamOut) {
                tryIgnite();
            }
            double burnCost = steamOut;
            if (burnMb >= burnCost && tankFluidOk
                    && waterTank.getFluidAmount() >= waterNeed
                    && steamTank.getSpace() >= steamOut) {
                burnMb = Math.max(0.0, burnMb - burnCost);
                waterTank.drain(waterNeed, MoltaFluidHandler.FluidAction.EXECUTE);
                steamTank.fill(new MoltaFluidStack(modeFluid, steamOut), MoltaFluidHandler.FluidAction.EXECUTE);
                produced = true;
                setChanged();
            }
        }
        active = produced;
        if (!suspended) {
            pushSteam(serverLevel);
        }
        if (active != lastActiveSync) {
            lastActiveSync = active;
            com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void tryIgnite() {
        ItemStack fuel = inventory.getStackInSlot(0);
        if (fuel.isEmpty()) {
            return;
        }
        if (!(MoltaPlatform.get().getBurnTime(fuel, RecipeType.SMELTING) > 0)) {
            return;
        }
        BoilerFuelHelper.consumeOneFuel(level, worldPosition, inventory, containerOutput);
        burnInitialMb = MoltaConfig.scaleBoilerOutput(HighPressureBoilerLogic.totalSteamPerCoal(superheated));
        burnMb = burnInitialMb;
        setChanged();
    }

    /**
     * Scans every shell placement containing this controller cell. The first
     * {@code VALID} match wins (and sets the origin offsets); when no placement
     * validates but at least one scanned a cell in an unloaded chunk the result
     * is {@code SUSPENDED} and the caller must freeze instead of disassembling.
     * Origin offsets are only mutated on a valid match.
     */
    private HighPressureBoilerLogic.StatusResult detectStructure(ServerLevel serverLevel) {
        boolean anySuspended = false;
        for (int h = HighPressureBoilerLogic.MIN_HEIGHT; h <= HighPressureBoilerLogic.MAX_HEIGHT; h++) {
            for (int oy = 0; oy < h; oy++) {
                for (int ox = 0; ox < 3; ox++) {
                    for (int oz = 0; oz < 3; oz++) {
                        BlockPos origin = worldPosition.offset(-ox, -oy, -oz);
                        HighPressureBoilerLogic.BlockView view = (x, y, z) -> {
                            BlockPos cell = origin.offset(x, y, z);
                            if (!serverLevel.isLoaded(cell)) {
                                return null;
                            }
                            return BuiltInRegistries.BLOCK.getKey(
                                    serverLevel.getBlockState(cell).getBlock()).toString();
                        };
                        HighPressureBoilerLogic.StatusResult result =
                                HighPressureBoilerLogic.validateWithStatus(view, h);
                        if (result.suspended()) {
                            anySuspended = true;
                            continue;
                        }
                        if (result.valid()) {
                            // The controller cell of the matched shell must be this block.
                            String selfId = BuiltInRegistries.BLOCK.getKey(
                                    serverLevel.getBlockState(worldPosition).getBlock()).toString();
                            if (HighPressureBoilerLogic.CONTROLLER.equals(selfId)) {
                                originDx = -ox;
                                originDy = -oy;
                                originDz = -oz;
                                return result;
                            }
                        }
                    }
                }
            }
        }
        return anySuspended
                ? new HighPressureBoilerLogic.StatusResult(HighPressureBoilerLogic.ValidationState.SUSPENDED, 0)
                : new HighPressureBoilerLogic.StatusResult(HighPressureBoilerLogic.ValidationState.INVALID, 0);
    }

    /**
     * Formation swap: every bronze casing / lead shell cell of the matched
     * shell becomes an {@code hp_boiler_part} placeholder recording its
     * original block and the offset back to this controller. Controller and
     * vent cells keep their blocks (and capability connections); cells that
     * already are placeholders keep their recorded originals.
     */
    private void formStructure(ServerLevel serverLevel) {
        BlockPos origin = getStructureOriginPos();
        Block partBlock = ModBlocks.HP_BOILER_PART.get();
        for (int y = 0; y < structureHeight; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    if (HighPressureBoilerLogic.isInterior(x, y, z, structureHeight)) {
                        continue;
                    }
                    BlockPos cell = origin.offset(x, y, z);
                    if (!serverLevel.isLoaded(cell)) {
                        continue;
                    }
                    BlockState cellState = serverLevel.getBlockState(cell);
                    Block cellBlock = cellState.getBlock();
                    if (cellBlock == partBlock
                            || cellBlock == ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get()
                            || cellBlock == ModBlocks.HIGH_PRESSURE_BOILER_VENT.get()) {
                        continue;
                    }
                    ResourceLocation originalId = BuiltInRegistries.BLOCK.getKey(cellBlock);
                    serverLevel.setBlock(cell, partBlock.defaultBlockState(), Block.UPDATE_ALL);
                    if (serverLevel.getBlockEntity(cell) instanceof HpBoilerPartBlockEntity part) {
                        part.setOriginal(worldPosition.getX() - cell.getX(),
                                worldPosition.getY() - cell.getY(), worldPosition.getZ() - cell.getZ(),
                                originalId);
                    }
                }
            }
        }
        BlockState controllerState = getBlockState();
        if (controllerState.hasProperty(HighPressureBoilerControllerBlock.FORMED)
                && !controllerState.getValue(HighPressureBoilerControllerBlock.FORMED)) {
            serverLevel.setBlock(worldPosition,
                    controllerState.setValue(HighPressureBoilerControllerBlock.FORMED, true), Block.UPDATE_ALL);
        }
        setChanged();
    }

    /** Restores every surviving placeholder cell to its original block and clears FORMED. */
    public void disassemble() {
        disassembleInternal(null, true);
    }

    /** Restores placeholders except {@code skip} (the cell currently being broken). */
    public void disassembleSkipping(@Nullable BlockPos skip) {
        disassembleInternal(skip, true);
    }

    /**
     * Restores placeholders without touching this cell's block state; used
     * from the controller block's own removal, where writing this cell would
     * fight the removal in progress.
     */
    public void disassembleForRemoval() {
        disassembleInternal(null, false);
    }

    private void disassembleInternal(@Nullable BlockPos skip, boolean clearFormed) {
        if (level == null || level.isClientSide) {
            return;
        }
        // Collect first: restoring a cell fires its onRemove, which must not
        // disturb the scan.
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos cell = worldPosition.offset(dx, dy, dz);
                    if (cell.equals(skip) || !level.isLoaded(cell)) {
                        continue;
                    }
                    if (!level.getBlockState(cell).is(ModBlocks.HP_BOILER_PART.get())) {
                        continue;
                    }
                    if (level.getBlockEntity(cell) instanceof HpBoilerPartBlockEntity part
                            && !part.isRestoring() && part.controllerPos().equals(worldPosition)
                            && part.originalBlock() != null
                            && part.originalBlock() != ModBlocks.HP_BOILER_PART.get()) {
                        cells.add(cell.immutable());
                    }
                }
            }
        }
        for (BlockPos cell : cells) {
            if (level.getBlockEntity(cell) instanceof HpBoilerPartBlockEntity part) {
                Block original = part.originalBlock();
                if (original == null) {
                    continue;
                }
                part.setRestoring(true);
                level.setBlock(cell, original.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        structureHeight = 0;
        originDx = 0;
        originDy = 0;
        originDz = 0;
        if (clearFormed) {
            BlockState controllerState = getBlockState();
            if (controllerState.hasProperty(HighPressureBoilerControllerBlock.FORMED)
                    && controllerState.getValue(HighPressureBoilerControllerBlock.FORMED)) {
                level.setBlock(worldPosition,
                        controllerState.setValue(HighPressureBoilerControllerBlock.FORMED, false),
                        Block.UPDATE_ALL);
            }
        }
        setChanged();
    }

    private void pushSteam(ServerLevel serverLevel) {
        SteamSegment segment = SteamNetworkManager.get(serverLevel)
                .adjacentSegment(serverLevel, java.util.List.of(worldPosition));
        int rated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                SteamPressureNetworkLogic.BoilerKind.HIGH_PRESSURE_BOILER, 0, structureHeight,
                superheated, overdriveBypass, false);
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            if (active && segment != null) {
                segment.reportSupplyPressure(rated);
            }
            return;
        }
        MoltaFluidStack stored = steamTank.getFluidInTank(0);
        long segmentBefore = segment != null ? segment.amountMb() : 0;
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                if (segment != null) {
                    segment.reportSupplyPressure(rated);
                }
                recordBoilerSupply(segment, segmentBefore);
                return;
            }
            MoltaFluidHandler dest = neighborHandler(dir, serverLevel);
            if (dest == null || dest == externalHandler) {
                continue;
            }
            MoltaFluidStack offer = stored.copy();
            offer.setAmount(remaining);
            int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            offer.setAmount(accepted);
            int moved = dest.fill(offer, MoltaFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                steamTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                remaining -= moved;
                setChanged();
            }
        }
        if (segment != null) {
            segment.reportSupplyPressure(rated);
        }
        recordBoilerSupply(segment, segmentBefore);
    }

    private void recordBoilerSupply(SteamSegment segment, long beforeAmount) {
        if (segment == null) {
            return;
        }
        long added = segment.amountMb() - beforeAmount;
        if (added > 0) {
            segment.recordSupplyFlow((int) Math.min(added, Integer.MAX_VALUE));
        }
    }

    private MoltaFluidHandler neighborHandler(Direction dir, ServerLevel serverLevel) {
        BlockFluidCache cache = caches.computeIfAbsent(dir,
                d -> MoltaTransfer.get().createFluidCache( serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.put("ContainerOutput", containerOutput.serializeNBT());
        tag.put("WaterTank", waterTank.writeToNBT(new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(new CompoundTag()));
        tag.putDouble("BurnMb", burnMb);
        tag.putDouble("BurnInitialMb", burnInitialMb);
        tag.putBoolean("Superheated", superheated);
        tag.putBoolean("OverdriveBypass", overdriveBypass);
        tag.putBoolean("Active", active);
        tag.putInt("StructureHeight", structureHeight);
        tag.putInt("OriginDx", originDx);
        tag.putInt("OriginDy", originDy);
        tag.putInt("OriginDz", originDz);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        if (tag.contains("ContainerOutput")) {
            containerOutput.deserializeNBT(tag.getCompound("ContainerOutput"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(tag.getCompound("WaterTank"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(tag.getCompound("SteamTank"));
        }
        burnMb = tag.getDouble("BurnMb");
        burnInitialMb = tag.getDouble("BurnInitialMb");
        superheated = tag.getBoolean("Superheated");
        overdriveBypass = tag.getBoolean("OverdriveBypass");
        active = tag.getBoolean("Active");
        lastActiveSync = active;
        structureHeight = tag.getInt("StructureHeight");
        originDx = tag.getInt("OriginDx");
        originDy = tag.getInt("OriginDy");
        originDz = tag.getInt("OriginDz");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    // ------------------------------------------------------------------
    // Monument animation (rendered by HighPressureBoilerMonumentRenderer
    // from the synced structureHeight / origin / active values)
    // ------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "monument", 3, this::handleAnimation));
    }

    private PlayState handleAnimation(AnimationState<HighPressureBoilerBlockEntity> state) {
        if (structureHeight < HighPressureBoilerLogic.MIN_HEIGHT) {
            return PlayState.STOP;
        }
        String name = "animation.high_pressure_boiler_monument.idle";
        if (active) {
            name = overdriveBypass
                    ? "animation.high_pressure_boiler_monument.overclock"
                    : "animation.high_pressure_boiler_monument.work";
        }
        return state.setAndContinue(RawAnimation.begin().thenLoop(name));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }

    @Override
    public double getBoneResetTime() {
        return 0.0;
    }

    /**
     * External two-tank view: tank 0 is the water input (fill-only, never
     * drained), tank 1 is the steam output (drain-only).
     */
    private final class BoilerHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? waterTank.getFluidInTank(0) : steamTank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? WATER_CAPACITY_MB : STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 ? waterTank.isFluidValid(0, stack) : steamTank.isFluidValid(0, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (com.kuronami.molta.machine.BoilerWater.isBoilerWater(resource)) {
                return waterTank.fill(resource, action);
            }
            return 0;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return MoltaFluidStack.EMPTY;
            }
            Fluid fluid = resource.getFluid();
            if (fluid != ModFluids.STEAM.get() && fluid != ModFluids.SUPERHEATED_STEAM.get()) {
                return MoltaFluidStack.EMPTY;
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return steamTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(waterTank, steamTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, waterTank, steamTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(waterTank, steamTank);
        }
    }

    public AABB getRenderBoundingBox() {
        int height = this.getStructureHeight();
        if (height < HighPressureBoilerLogic.MIN_HEIGHT) {
            return new AABB(this.getBlockPos()).inflate(1.0);
        }
        BlockPos origin = this.getStructureOriginPos();
        return new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + 3, origin.getY() + height, origin.getZ() + 3).inflate(1.0);
    }
}
