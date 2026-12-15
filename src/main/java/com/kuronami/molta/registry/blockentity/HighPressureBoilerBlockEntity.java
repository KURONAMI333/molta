package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.HighPressureBoilerLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.menu.HighPressureBoilerMenu;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * High-pressure boiler controller: burns solid fuel inside the hollow
 * 3xh x3 multiblock shell to make ordinary steam (240 mB/t at h=3) or
 * superheated steam (120 mB/t at h=3). Water consumption scales with the
 * same height multiplier; the per-coal total never changes with height.
 */
public class HighPressureBoilerBlockEntity extends BlockEntity implements IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 8000;
    public static final int STEAM_CAPACITY_MB = 16000;
    public static final int PUSH_MB_PER_TICK = 200;

    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == 0) {
                return stack.getBurnTime(RecipeType.SMELTING) > 0;
            }
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final ItemStackHandler containerOutput = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final IItemHandler boilerItemHandler =
            BoilerFuelHelper.createExternalHandler(inventory, containerOutput);

    private final FluidTank waterTank = new FluidTank(WATER_CAPACITY_MB,
            stack -> com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack));
    private final FluidTank steamTank = new FluidTank(STEAM_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.STEAM.get()
                    || stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final IFluidHandler externalHandler = new BoilerHandler();
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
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

    public HighPressureBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(), pos, state);
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ItemStackHandler getContainerOutput() {
        return containerOutput;
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public FluidTank getSteamTank() {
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

    public int getBurnMb() {
        return (int) Math.round(burnMb);
    }

    public int getBurnInitialMb() {
        return (int) Math.round(burnInitialMb);
    }

    public float getBurnFraction() {
        return burnInitialMb > 0 ? (float) (burnMb / burnInitialMb) : 0.0F;
    }

    /** True when a precision regulator module is fitted in a module slot (1-3). */
    public boolean hasPrecisionRegulator() {
        for (int slot = 1; slot <= 3; slot++) {
            var key = BuiltInRegistries.ITEM.getKey(inventory.getStackInSlot(slot).getItem());
            if (key != null && "precision_regulator".equals(key.getPath())) {
                return true;
            }
        }
        return false;
    }

    /** Comparator signal: burn fraction x15, only with a precision regulator. */
    public int comparatorOutput() {
        if (!hasPrecisionRegulator()) {
            return 0;
        }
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
    public IFluidHandler externalFluidHandler() {
        return externalHandler;
    }

    @Override
    public IItemHandler externalItemHandler() {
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
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (tickCount % 10 == 0) {
            int prevHeight = structureHeight;
            int prevDx = originDx;
            int prevDy = originDy;
            int prevDz = originDz;
            structureHeight = detectStructureHeight(serverLevel);
            if (structureHeight != prevHeight || originDx != prevDx
                    || originDy != prevDy || originDz != prevDz) {
                serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
        boolean produced = false;
        if (structureHeight > 0) {
            int steamOut = MoltaConfig.scaleBoilerOutput(HighPressureBoilerLogic.steamPerTick(structureHeight, superheated));
            int waterNeed = MoltaConfig.scaleBoilerOutput(HighPressureBoilerLogic.waterPerTick(structureHeight));
            Fluid modeFluid = superheated ? ModFluids.SUPERHEATED_STEAM.get() : ModFluids.STEAM.get();
            FluidStack currentSteam = steamTank.getFluidInTank(0);
            boolean tankFluidOk = currentSteam.isEmpty() || currentSteam.getFluid() == modeFluid;
            if (burnMb <= 0 && tankFluidOk && waterTank.getFluidAmount() > 0
                    && steamTank.getSpace() >= steamOut) {
                tryIgnite();
            }
            boolean usingCondensate = com.kuronami.molta.machine.BoilerWater
                    .isCondensate(waterTank.getFluidInTank(0));
            double burnCost = com.kuronami.molta.logic.CondensateLoopLogic
                    .effectiveBurnStep(steamOut, usingCondensate);
            if (burnMb >= burnCost && tankFluidOk
                    && waterTank.getFluidAmount() >= waterNeed
                    && steamTank.getSpace() >= steamOut) {
                burnMb = Math.max(0.0, burnMb - burnCost);
                waterTank.drain(waterNeed, IFluidHandler.FluidAction.EXECUTE);
                steamTank.fill(new FluidStack(modeFluid, steamOut), IFluidHandler.FluidAction.EXECUTE);
                produced = true;
                setChanged();
            }
        }
        active = produced;
        pushSteam(serverLevel);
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
        if (!(fuel.getBurnTime(RecipeType.SMELTING) > 0)) {
            return;
        }
        BoilerFuelHelper.consumeOneFuel(level, worldPosition, inventory, containerOutput);
        burnInitialMb = MoltaConfig.scaleBoilerOutput(HighPressureBoilerLogic.totalSteamPerCoal(superheated));
        burnMb = burnInitialMb;
        setChanged();
    }

    /** Finds the shell height containing this controller cell, or 0 when no valid shell matches. */
    private int detectStructureHeight(ServerLevel serverLevel) {
        for (int h = HighPressureBoilerLogic.MIN_HEIGHT; h <= HighPressureBoilerLogic.MAX_HEIGHT; h++) {
            for (int oy = 0; oy < h; oy++) {
                for (int ox = 0; ox < 3; ox++) {
                    for (int oz = 0; oz < 3; oz++) {
                        BlockPos origin = worldPosition.offset(-ox, -oy, -oz);
                        if (!serverLevel.isLoaded(origin)) {
                            continue;
                        }
                        HighPressureBoilerLogic.BlockView view = (x, y, z) -> {
                            BlockPos cell = origin.offset(x, y, z);
                            if (!serverLevel.isLoaded(cell)) {
                                return "minecraft:air";
                            }
                            return BuiltInRegistries.BLOCK.getKey(
                                    serverLevel.getBlockState(cell).getBlock()).toString();
                        };
                        if (HighPressureBoilerLogic.validate(view, h).valid()) {
                            // The controller cell of the matched shell must be this block.
                            String selfId = BuiltInRegistries.BLOCK.getKey(
                                    serverLevel.getBlockState(worldPosition).getBlock()).toString();
                            if (HighPressureBoilerLogic.CONTROLLER.equals(selfId)) {
                                originDx = -ox;
                                originDy = -oy;
                                originDz = -oz;
                                return h;
                            }
                        }
                    }
                }
            }
        }
        originDx = 0;
        originDy = 0;
        originDz = 0;
        return 0;
    }

    private void pushSteam(ServerLevel serverLevel) {
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            return;
        }
        FluidStack stored = steamTank.getFluidInTank(0);
        SteamSegment segment = SteamNetworkManager.get(serverLevel)
                .adjacentSegment(serverLevel, java.util.List.of(worldPosition));
        if (segment != null) {
            int cap = SteamPressureNetworkLogic.boilerPressureCapMbar(
                    SteamPressureNetworkLogic.BoilerKind.HIGH_PRESSURE_BOILER, 0, structureHeight,
                    superheated, overdriveBypass, false);
            remaining = Math.min(remaining, SteamPressureNetworkLogic.computeBoilerPushMb(
                    PUSH_MB_PER_TICK, segment.pressureMbar(), cap));
            if (remaining <= 0) {
                return;
            }
        }
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                return;
            }
            IFluidHandler dest = neighborHandler(dir, serverLevel);
            if (dest == null || dest == externalHandler) {
                continue;
            }
            FluidStack offer = stored.copy();
            offer.setAmount(remaining);
            int accepted = dest.fill(offer, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            offer.setAmount(accepted);
            int moved = dest.fill(offer, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                steamTank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                remaining -= moved;
                setChanged();
            }
        }
    }

    private IFluidHandler neighborHandler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("ContainerOutput", containerOutput.serializeNBT(provider));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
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
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("ContainerOutput")) {
            containerOutput.deserializeNBT(provider, tag.getCompound("ContainerOutput"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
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
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * External two-tank view: tank 0 is the water input (fill-only, never
     * drained), tank 1 is the steam output (drain-only).
     */
    private final class BoilerHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? waterTank.getFluidInTank(0) : steamTank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? WATER_CAPACITY_MB : STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 ? waterTank.isFluidValid(0, stack) : steamTank.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (com.kuronami.molta.machine.BoilerWater.isBoilerWater(resource)) {
                return waterTank.fill(resource, action);
            }
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            Fluid fluid = resource.getFluid();
            if (fluid != ModFluids.STEAM.get() && fluid != ModFluids.SUPERHEATED_STEAM.get()) {
                return FluidStack.EMPTY;
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return steamTank.drain(maxDrain, action);
        }
    }
}
