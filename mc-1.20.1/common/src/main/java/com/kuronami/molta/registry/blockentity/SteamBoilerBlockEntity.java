package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.SteamBalanceMath;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.logic.UpgradeModifierCalc;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.menu.SteamBoilerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * T1 steam boiler: burns solid fuel to turn water (8 mB/t) into steam
 * (40 mB/t, boosted +40% per facing copper bellows). Water tank is
 * input-only from outside; steam tank is output-only.
 */
public class SteamBoilerBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 8000;
    public static final int STEAM_CAPACITY_MB = 8000;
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
            stack -> stack.getFluid() == ModFluids.STEAM.get());
    private final MoltaFluidHandler externalHandler = new BoilerHandler();
    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);

    private int bellowsCount;
    private boolean overdriveBypass;

    private final MachineAnimation<SteamBoilerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> bellowsCount);

    private int burnTime;
    private int burnDuration;
    private double burnDebt;
    private double waterDebt;
    private boolean active;
    private boolean lastActiveSync;

    public SteamBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_BOILER.get(), pos, state);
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

    public MoltaFluidHandler externalHandler() {
        return externalHandler;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        float water = WATER_CAPACITY_MB > 0 ? (float) waterTank.getFluidAmount() / WATER_CAPACITY_MB : 0.0F;
        float steam = STEAM_CAPACITY_MB > 0 ? (float) steamTank.getFluidAmount() / STEAM_CAPACITY_MB : 0.0F;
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
                return new SteamBoilerMenu(windowId, playerInventory, SteamBoilerBlockEntity.this);
            }
        };
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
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
        Direction facing = getBlockState().getValue(SteamBoilerBlock.FACING);
        bellowsCount = IMoltaMachine.countFacingBellows(level, worldPosition, facing, SteamBoilerBlock.FOOTPRINT);
        boolean auxLit = false;
        double mult = UpgradeModifierCalc.steamSpeedMult(bellowsCount, false) * (auxLit ? 1.25 : 1.0);
        int steamOut = MoltaConfig.scaleBoilerOutput((int) Math.round(SteamBalanceMath.BOILER_STEAM_PER_TICK * mult));

        double waterNeed = steamOut / (double) SteamBalanceMath.WATER_TO_STEAM_RATIO;
        int waterUse = (int) Math.floor(waterDebt + waterNeed);
        boolean canProduce = steamOut > 0 && steamTank.getSpace() >= steamOut && waterTank.getFluidAmount() >= waterUse;

        if (burnTime <= 0 && canProduce) {
            tryIgnite();
        }

        if (burnTime > 0 && canProduce) {
            burnDebt += mult;
            int fuelUse = Math.min(burnTime, (int) Math.floor(burnDebt));
            burnDebt -= fuelUse;
            burnTime -= fuelUse;
            if (waterUse > 0) {
                waterTank.drain(waterUse, MoltaFluidHandler.FluidAction.EXECUTE);
            }
            waterDebt = waterDebt + waterNeed - waterUse;
            steamTank.fill(new MoltaFluidStack(ModFluids.STEAM.get(), steamOut), MoltaFluidHandler.FluidAction.EXECUTE);
            setChanged();
        }

        active = burnTime > 0 && canProduce;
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
        int duration = MoltaPlatform.get().getBurnTime(fuel, RecipeType.SMELTING);
        if (duration <= 0) {
            return;
        }
        ItemStack consumed = BoilerFuelHelper.consumeOneFuel(level, worldPosition, inventory, containerOutput);
        if (consumed.getItem() == Items.LAVA_BUCKET) {
            duration = SteamBalanceMath.LAVA_BUCKET_STEAM_MB / SteamBalanceMath.BOILER_STEAM_PER_TICK;
        }
        burnTime = duration;
        burnDuration = duration;
        burnDebt = 0.0;
        setChanged();
    }

    private void pushSteam(ServerLevel serverLevel) {
        BlockPos[] cells = new BlockPos[] { worldPosition, worldPosition.above() };
        SteamSegment segment = SteamNetworkManager.get(serverLevel)
                .adjacentSegment(serverLevel, java.util.List.of(cells));
        int rated = SteamPressureNetworkLogic.boilerSupplyPressureMbar(
                SteamPressureNetworkLogic.BoilerKind.STEAM_BOILER, bellowsCount, 0, false,
                overdriveBypass, false);
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            if (active && segment != null) {
                segment.reportSupplyPressure(rated);
            }
            return;
        }
        long segmentBefore = segment != null ? segment.amountMb() : 0;
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    if (segment != null) {
                        segment.reportSupplyPressure(rated);
                    }
                    recordBoilerSupply(segment, segmentBefore);
                    return;
                }
                BlockPos neighbor = cell.relative(dir);
                if (neighbor.equals(worldPosition) || neighbor.equals(worldPosition.above())) {
                    continue;
                }
                MoltaFluidHandler dest = cell.equals(worldPosition)
                        ? neighborHandler(dir, serverLevel)
                        : MoltaTransfer.get().findBlockFluid(serverLevel, neighbor, dir.getOpposite());
                if (dest == null || dest == externalHandler) {
                    continue;
                }
                MoltaFluidStack offer = new MoltaFluidStack(ModFluids.STEAM.get(), remaining);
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
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SteamBoilerBlockEntity> animation() {
        return animation;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.put("ContainerOutput", containerOutput.serializeNBT());
        tag.put("WaterTank", waterTank.writeToNBT(new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(new CompoundTag()));
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnDuration", burnDuration);
        tag.putDouble("BurnDebt", burnDebt);
        tag.putDouble("WaterDebt", waterDebt);
        tag.putInt("Bellows", bellowsCount);
        tag.putBoolean("OverdriveBypass", overdriveBypass);
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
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
        burnTime = tag.getInt("BurnTime");
        burnDuration = tag.getInt("BurnDuration");
        burnDebt = tag.getDouble("BurnDebt");
        waterDebt = tag.getDouble("WaterDebt");
        bellowsCount = tag.getInt("Bellows");
        overdriveBypass = tag.getBoolean("OverdriveBypass");
        active = tag.getBoolean("Active");
        lastActiveSync = active;
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * External two-tank view: tank 0 is the water input (fill-only from
     * outside, never drained), tank 1 is the steam output (drain-only).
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
            if (resource.isEmpty() || resource.getFluid() != ModFluids.STEAM.get()) {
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
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamBoilerBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
