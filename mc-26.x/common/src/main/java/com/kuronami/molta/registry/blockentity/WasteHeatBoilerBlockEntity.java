package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.logic.WasteHeatLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.WasteHeatBoilerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
public class WasteHeatBoilerBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 4000;
    public static final int STEAM_CAPACITY_MB = 4000;
    public static final int PUSH_MB_PER_TICK = 200;

    private final MoltaFluidTank waterTank = new MoltaFluidTank(WATER_CAPACITY_MB,
            stack -> com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack));
    private final MoltaFluidTank steamTank = new MoltaFluidTank(STEAM_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.STEAM.get());
    private final MoltaFluidHandler externalHandler = new WasteHeatHandler();
    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);

    private final MachineAnimation<WasteHeatBoilerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    private double waterDebt;
    private boolean active;
    private boolean lastActiveSync;
    private int lastRecovered;

    public WasteHeatBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WASTE_HEAT_BOILER.get(), pos, state);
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

    public int getLastRecoveredPerTick() {
        return lastRecovered;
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
    public void dropMachineContents(Level level, BlockPos pos) {
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int recovered = com.kuronami.molta.config.MoltaConfig.scaleBoilerOutput(computeRecovery(serverLevel));
        lastRecovered = recovered;
        boolean producing = recovered > 0;
        if (producing) {
            double waterNeed = recovered / (double) com.kuronami.molta.logic.SteamBalanceMath.WATER_TO_STEAM_RATIO;
            int waterUse = (int) Math.floor(waterDebt + waterNeed);
            if (waterTank.getFluidAmount() < waterUse || steamTank.getSpace() < recovered) {
                producing = false;
            } else {
                if (waterUse > 0) {
                    waterTank.drain(waterUse, MoltaFluidHandler.FluidAction.EXECUTE);
                }
                waterDebt = waterDebt + waterNeed - waterUse;
                steamTank.fill(new MoltaFluidStack(ModFluids.STEAM.get(), recovered), MoltaFluidHandler.FluidAction.EXECUTE);
            }
        }
        active = producing;
        pushSteam(serverLevel);
        if (active != lastActiveSync) {
            lastActiveSync = active;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        if (producing) {
            setChanged();
        }
    }

    private int computeRecovery(ServerLevel serverLevel) {
        // FACING points away from the recovered-from machine (gauge faces the
        // player), so the target cell is behind the boiler.
        Direction facing = getBlockState().getValue(WasteHeatBoilerBlock.FACING);
        BlockPos targetPos = worldPosition.relative(facing.getOpposite());
        BlockPos controllerPos = IMoltaMachine.controllerPosOf(serverLevel, targetPos);
        if (controllerPos == null || !serverLevel.isLoaded(controllerPos)) {
            return 0;
        }
        if (!(serverLevel.getBlockEntity(controllerPos) instanceof IMoltaMachine machine)
                || !machine.isWasteHeatSource() || !machine.isActive()) {
            return 0;
        }
        int consuming = machine.consumingSteamPerTick();
        if (consuming <= 0) {
            return 0;
        }
        List<BlockPos> group = findGroup(serverLevel, controllerPos);
        int index = group.indexOf(worldPosition.immutable());
        if (index < 0) {
            index = 0;
            group = List.of(worldPosition.immutable());
        }
        return WasteHeatLogic.shareForBoiler(true, consuming, index, group.size());
    }

    private List<BlockPos> findGroup(ServerLevel serverLevel, BlockPos controllerPos) {
        Set<BlockPos> group = new HashSet<>();
        BlockPos.betweenClosed(controllerPos.offset(-2, -2, -2), controllerPos.offset(2, 2, 2))
                .forEach(p -> {
                    BlockState st = serverLevel.getBlockState(p);
                    if (st.is(com.kuronami.molta.registry.ModBlocks.WASTE_HEAT_BOILER.get())) {
                        BlockPos t = p.relative(st.getValue(WasteHeatBoilerBlock.FACING).getOpposite());
                        BlockPos c = IMoltaMachine.controllerPosOf(serverLevel, t);
                        if (controllerPos.equals(c)) {
                            group.add(p.immutable());
                        }
                    }
                });
        List<BlockPos> sorted = new ArrayList<>(group);
        sorted.sort(Comparator.comparing(BlockPos::toString));
        if (!sorted.contains(worldPosition.immutable())) {
            sorted.add(worldPosition.immutable());
            sorted.sort(Comparator.comparing(BlockPos::toString));
        }
        return sorted;
    }

    private void pushSteam(ServerLevel serverLevel) {
        SteamSegment segment = SteamNetworkManager.get(serverLevel)
                .adjacentSegment(serverLevel, java.util.List.of(worldPosition));
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            if (active && segment != null) {
                segment.reportSupplyPressure(SteamPressureNetworkLogic.WASTE_HEAT_BOILER_SUPPLY_MBAR);
            }
            return;
        }
        long segmentBefore = segment != null ? segment.amountMb() : 0;
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                if (segment != null) {
                    segment.reportSupplyPressure(SteamPressureNetworkLogic.WASTE_HEAT_BOILER_SUPPLY_MBAR);
                }
                recordBoilerSupply(segment, segmentBefore);
                return;
            }
            BlockPos neighbor = worldPosition.relative(dir);
            MoltaFluidHandler dest = neighborHandler(dir, serverLevel);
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
        if (segment != null) {
            segment.reportSupplyPressure(SteamPressureNetworkLogic.WASTE_HEAT_BOILER_SUPPLY_MBAR);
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

    public MachineAnimation<WasteHeatBoilerBlockEntity> animation() {
        return animation;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        waterTank.save(tag.child("WaterTank"));
        steamTank.save(tag.child("SteamTank"));
        tag.putDouble("WaterDebt", waterDebt);
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("WaterTank").ifPresent(waterTank::load);
        tag.child("SteamTank").ifPresent(steamTank::load);
        waterDebt = tag.getDoubleOr("WaterDebt", 0.0);
        active = tag.getBooleanOr("Active", false);
        lastActiveSync = active;
        if (tag.getBooleanOr("Deployed", false)) {
            CompoundTag deployedTag = new CompoundTag();
            deployedTag.putBoolean("Deployed", true);
            animation.loadDeployTag(deployedTag);
        }
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class WasteHeatHandler implements MoltaFluidHandler {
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
}
