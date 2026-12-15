package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.SteamBalanceMath;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.logic.UpgradeModifierCalc;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.menu.MagmaBoilerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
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
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

public class MagmaBoilerBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 8000;
    public static final int FUEL_CAPACITY_MB = 4000;
    public static final int STEAM_CAPACITY_MB = 16000;
    public static final int BASE_STEAM_PER_TICK = 120;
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
    private final FluidTank fuelTank = new FluidTank(FUEL_CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.LAVA || stack.getFluid() == ModFluids.BLAZE_FUEL.get());
    private final FluidTank steamTank = new FluidTank(STEAM_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.STEAM.get());
    private final IFluidHandler externalHandler = new MagmaHandler();
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);

    private int bellowsCount;
    private boolean auxLit;
    private boolean overdriveBypass;
    private final MachineAnimation<MagmaBoilerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> bellowsCount);

    private int burnTime;
    private int burnDuration;
    private double burnDebt;
    private double waterDebt;
    private double lavaDebt;
    private boolean active;
    private boolean lastActiveSync;

    public MagmaBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGMA_BOILER.get(), pos, state);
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

    public FluidTank getFuelTank() {
        return fuelTank;
    }

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public int getFuelAmount() {
        return fuelTank.getFluidAmount();
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getBurnTime() {
        return burnTime;
    }

    public int getBurnDuration() {
        return burnDuration;
    }

    public float getBurnFraction() {
        return burnDuration > 0 ? (float) burnTime / (float) burnDuration : 0.0F;
    }

    public int getBellowsCount() {
        return bellowsCount;
    }

    public boolean isAuxLit() {
        return auxLit;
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

    public IFluidHandler externalHandler() {
        return externalHandler;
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
                return new MagmaBoilerMenu(windowId, playerInventory, MagmaBoilerBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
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

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        Direction facing = getBlockState().getValue(MagmaBoilerBlock.FACING);
        bellowsCount = IMoltaMachine.countFacingBellows(level, worldPosition, facing, MagmaBoilerBlock.FOOTPRINT);
        auxLit = IMoltaMachine.hasLitAuxBurner(level, worldPosition, facing, MagmaBoilerBlock.FOOTPRINT);
        double mult = UpgradeModifierCalc.steamSpeedMult(bellowsCount, false) * (auxLit ? 1.25 : 1.0);
        int baseSteam = (int) Math.round(BASE_STEAM_PER_TICK * mult);
        int steamOut = MoltaConfig.scaleBoilerOutput(baseSteam);

        double waterNeed = steamOut / (double) SteamBalanceMath.WATER_TO_STEAM_RATIO;
        int waterUse = (int) Math.floor(waterDebt + waterNeed);
        boolean hasSolid = !inventory.getStackInSlot(0).isEmpty()
                && inventory.getStackInSlot(0).getBurnTime(RecipeType.SMELTING) > 0;
        // Lava yields 120 base steam per mB; blaze fuel yields 240 (1 mB per 2 ticks at base rate).
        double steamPerMb = fuelTank.getFluidInTank(0).getFluid() == ModFluids.BLAZE_FUEL.get() ? 240.0 : 120.0;
        double lavaNeed = baseSteam / steamPerMb;
        if (com.kuronami.molta.machine.BoilerWater.isCondensate(waterTank.getFluidInTank(0))) {
            lavaNeed = com.kuronami.molta.logic.CondensateLoopLogic.effectiveBurnStep(lavaNeed, true,
                    com.kuronami.molta.config.MoltaConfig.condensateFuelBonusPercent());
        }
        int lavaUse = (int) Math.floor(lavaDebt + lavaNeed);
        boolean canProduce = steamOut > 0 && steamTank.getSpace() >= steamOut
                && waterTank.getFluidAmount() >= waterUse
                && (burnTime > 0 || hasSolid || (fuelTank.getFluidAmount() >= lavaUse && fuelTank.getFluidAmount() > 0));

        if (burnTime <= 0 && canProduce) {
            tryIgniteSolid();
        }

        boolean burning = burnTime > 0 || fuelTank.getFluidAmount() > 0;
        if (canProduce && burning) {
            boolean usingCondensate = com.kuronami.molta.machine.BoilerWater
                    .isCondensate(waterTank.getFluidInTank(0));
            if (burnTime > 0) {
                burnDebt += com.kuronami.molta.logic.CondensateLoopLogic
                        .effectiveBurnStep(mult, usingCondensate,
                                com.kuronami.molta.config.MoltaConfig.condensateFuelBonusPercent());
                int fuelUse = Math.min(burnTime, (int) Math.floor(burnDebt));
                burnDebt -= fuelUse;
                burnTime -= fuelUse;
            } else {
                int use = Math.min(fuelTank.getFluidAmount(), lavaUse);
                if (use > 0) {
                    fuelTank.drain(use, IFluidHandler.FluidAction.EXECUTE);
                }
                lavaDebt = lavaDebt + lavaNeed - use;
                if (lavaDebt < 0) {
                    lavaDebt = 0;
                }
            }
            if (waterUse > 0) {
                waterTank.drain(waterUse, IFluidHandler.FluidAction.EXECUTE);
            }
            waterDebt = waterDebt + waterNeed - waterUse;
            steamTank.fill(new FluidStack(ModFluids.STEAM.get(), steamOut), IFluidHandler.FluidAction.EXECUTE);
            setChanged();
        }

        active = canProduce && burning;
        pushSteam(serverLevel);

        if (active != lastActiveSync) {
            lastActiveSync = active;
            com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void tryIgniteSolid() {
        ItemStack fuel = inventory.getStackInSlot(0);
        if (fuel.isEmpty()) {
            return;
        }
        int duration = fuel.getBurnTime(RecipeType.SMELTING);
        if (duration <= 0) {
            return;
        }
        ItemStack consumed = BoilerFuelHelper.consumeOneFuel(level, worldPosition, inventory, containerOutput);
        int totalSteam;
        if (consumed.getItem() == Items.LAVA_BUCKET) {
            totalSteam = SteamBalanceMath.LAVA_BUCKET_STEAM_MB;
        } else {
            totalSteam = SteamBalanceMath.COAL_STEAM_MB;
        }
        burnDuration = Math.max(1, totalSteam / BASE_STEAM_PER_TICK);
        burnTime = burnDuration;
        burnDebt = 0.0;
        setChanged();
    }

    public int steamOutPerTick() {
        double mult = UpgradeModifierCalc.steamSpeedMult(bellowsCount, false) * (auxLit ? 1.25 : 1.0);
        return MoltaConfig.scaleBoilerOutput((int) Math.round(BASE_STEAM_PER_TICK * mult));
    }

    private void pushSteam(ServerLevel serverLevel) {
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            return;
        }
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, getBlockState().getValue(MagmaBoilerBlock.FACING), MagmaBoilerBlock.FOOTPRINT);
        SteamSegment segment = SteamNetworkManager.get(serverLevel).adjacentSegment(serverLevel, cells);
        if (segment != null) {
            int cap = SteamPressureNetworkLogic.boilerPressureCapMbar(
                    SteamPressureNetworkLogic.BoilerKind.MAGMA_BOILER, bellowsCount, 0, false, overdriveBypass, auxLit);
            remaining = Math.min(remaining, SteamPressureNetworkLogic.computeBoilerPushMb(
                    PUSH_MB_PER_TICK, segment.pressureMbar(), cap));
            if (remaining <= 0) {
                return;
            }
        }
        var cellSet = new java.util.HashSet<>(cells);
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    return;
                }
                BlockPos neighbor = cell.relative(dir);
                if (cellSet.contains(neighbor)) {
                    continue;
                }
                IFluidHandler dest = cell.equals(worldPosition)
                        ? neighborHandler(dir, serverLevel)
                        : serverLevel.getCapability(Capabilities.FluidHandler.BLOCK, neighbor, dir.getOpposite());
                if (dest == null || dest == externalHandler) {
                    continue;
                }
                FluidStack offer = new FluidStack(ModFluids.STEAM.get(), remaining);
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
    }

    private IFluidHandler neighborHandler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<MagmaBoilerBlockEntity> animation() {
        return animation;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("ContainerOutput", containerOutput.serializeNBT(provider));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("FuelTank", fuelTank.writeToNBT(provider, new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnDuration", burnDuration);
        tag.putDouble("BurnDebt", burnDebt);
        tag.putDouble("WaterDebt", waterDebt);
        tag.putDouble("LavaDebt", lavaDebt);
        tag.putInt("Bellows", bellowsCount);
        tag.putBoolean("AuxLit", auxLit);
        tag.putBoolean("OverdriveBypass", overdriveBypass);
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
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
        if (tag.contains("FuelTank")) {
            fuelTank.readFromNBT(provider, tag.getCompound("FuelTank"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        burnTime = tag.getInt("BurnTime");
        burnDuration = tag.getInt("BurnDuration");
        burnDebt = tag.getDouble("BurnDebt");
        waterDebt = tag.getDouble("WaterDebt");
        lavaDebt = tag.getDouble("LavaDebt");
        bellowsCount = tag.getInt("Bellows");
        auxLit = tag.getBoolean("AuxLit");
        overdriveBypass = tag.getBoolean("OverdriveBypass");
        active = tag.getBoolean("Active");
        lastActiveSync = active;
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class MagmaHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank == 0) {
                return waterTank.getFluidInTank(0);
            }
            if (tank == 1) {
                return fuelTank.getFluidInTank(0);
            }
            return steamTank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            if (tank == 0) {
                return WATER_CAPACITY_MB;
            }
            if (tank == 1) {
                return FUEL_CAPACITY_MB;
            }
            return STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank == 0) {
                return waterTank.isFluidValid(0, stack);
            }
            if (tank == 1) {
                return fuelTank.isFluidValid(0, stack);
            }
            return steamTank.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (com.kuronami.molta.machine.BoilerWater.isBoilerWater(resource)) {
                return waterTank.fill(resource, action);
            }
            if (resource.getFluid() == Fluids.LAVA || resource.getFluid() == ModFluids.BLAZE_FUEL.get()) {
                return fuelTank.fill(resource, action);
            }
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.STEAM.get()) {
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
