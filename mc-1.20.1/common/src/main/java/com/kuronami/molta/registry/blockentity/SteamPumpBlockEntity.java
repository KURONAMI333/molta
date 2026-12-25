package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.menu.SteamPumpMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
public class SteamPumpBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 8;
    public static final int BASE_INTERVAL_TICKS = 20;
    public static final int OUTPUT_CAPACITY_MB = 8000;
    public static final int PUMP_MB = 1000;
    public static final int PUSH_MB_PER_TICK = 50;
    private static final int MAX_DEPTH = 32;
    private static final int MAX_RADIUS = 16;
    private static final int MAX_BFS_BLOCKS = 256;

    private static final int[] MODULE_SLOTS = {0, 1, 2};

    private final MachineAnimation<SteamPumpBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank outputTank = new MoltaFluidTank(OUTPUT_CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER || stack.getFluid() == Fluids.LAVA);
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();
    private final Map<String, BlockFluidCache> pushCaches = new HashMap<>();

    private int pumpTimer;

    public SteamPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_PUMP.get(), pos, state, 3);
    }

    public MoltaFluidTank getOutputTank() {
        return outputTank;
    }

    public int getOutputAmount() {
        return outputTank.getFluidAmount();
    }

    public boolean isLavaStored() {
        return outputTank.getFluid().getFluid() == Fluids.LAVA;
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        return stack.is(ModItems.MACHINE_UPGRADE_MODULES) && !isParallelChamber(stack);
    }

    @Override
    public boolean allowsParallelChamber() {
        return false;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return false;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return false;
    }

    @Override
    protected int[] outputSlots() {
        return new int[0];
    }

    @Override
    protected int[] moduleSlots() {
        return MODULE_SLOTS;
    }

    @Override
    public int baseSteamPerTick() {
        return BASE_STEAM_PER_TICK;
    }

    @Override
    protected MachineFootprint footprint() {
        return SteamPumpBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamPumpBlock.FACING);
    }

    public int getPumpInterval() {
        return Math.max(1, effectiveTicksFor(BASE_INTERVAL_TICKS));
    }

    @Override
    protected int progressValue() {
        return pumpTimer;
    }

    @Override
    protected int effectiveTicksValue() {
        return getPumpInterval();
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return combinedFluidHandler;
    }

    private boolean canHold(Fluid fluid) {
        if (outputTank.getSpace() < PUMP_MB) {
            return false;
        }
        MoltaFluidStack current = outputTank.getFluidInTank(0);
        return current.isEmpty() || current.getFluid() == fluid;
    }

    @Override
    protected void processTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            setActive(false);
            return;
        }
        pushToNeighbours(serverLevel);
        int interval = getPumpInterval();
        boolean ready = outputTank.getSpace() >= PUMP_MB && steamTank.getFluidAmount() > 0;
        setActive(ready);
        if (pumpTimer < interval) {
            pumpTimer++;
            return;
        }
        int steamCost = steamPerTickFor(BASE_STEAM_PER_TICK) * interval;
        if (outputTank.getSpace() < PUMP_MB) {
            pumpTimer = interval;
            return;
        }
        if (!consumeSteam(steamCost)) {
            setActive(false);
            return;
        }
        boolean pumped = tryPumpWater() || tryPumpLava();
        if (pumped) {
            setChanged();
        }
        pumpTimer = 0;
    }

    private boolean tryPumpWater() {
        for (int dy = 1; dy <= MAX_DEPTH; dy++) {
            BlockPos target = worldPosition.below(dy);
            if (!level.isLoaded(target)) {
                continue;
            }
            FluidState fluid = level.getFluidState(target);
            if (fluid.is(Fluids.WATER) && fluid.isSource()) {
                if (!canHold(Fluids.WATER)) {
                    return false;
                }
                int filled = outputTank.fill(new MoltaFluidStack(Fluids.WATER, PUMP_MB),
                        MoltaFluidHandler.FluidAction.EXECUTE);
                if (filled < PUMP_MB) {
                    return false;
                }
                if (!isInfiniteWaterSource(target)) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                }
                setChanged();
                return true;
            }
        }
        return false;
    }

    private boolean isInfiniteWaterSource(BlockPos source) {
        int count = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighbour = source.relative(dir);
            if (!level.isLoaded(neighbour)) {
                continue;
            }
            FluidState fluid = level.getFluidState(neighbour);
            if (fluid.is(Fluids.WATER) && fluid.isSource()) {
                count++;
            }
        }
        return count >= 2;
    }

    private boolean tryPumpLava() {
        if (!canHold(Fluids.LAVA)) {
            return false;
        }
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (int dy = 1; dy <= MAX_DEPTH; dy++) {
            BlockPos seed = worldPosition.below(dy);
            if (!level.isLoaded(seed)) {
                continue;
            }
            FluidState fluid = level.getFluidState(seed);
            if (fluid.is(Fluids.LAVA) && visited.size() < MAX_BFS_BLOCKS && visited.add(seed)) {
                queue.add(seed);
            }
        }
        BlockPos found = null;
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            FluidState fluid = level.getFluidState(current);
            if (fluid.is(Fluids.LAVA) && fluid.isSource()) {
                found = current;
                break;
            }
            if (visited.size() >= MAX_BFS_BLOCKS) {
                continue;
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (next.getY() >= worldPosition.getY() || next.getY() < worldPosition.getY() - MAX_DEPTH) {
                    continue;
                }
                if (Math.abs(next.getX() - worldPosition.getX()) > MAX_RADIUS
                        || Math.abs(next.getZ() - worldPosition.getZ()) > MAX_RADIUS) {
                    continue;
                }
                if (!level.isLoaded(next) || visited.contains(next)) {
                    continue;
                }
                if (level.getFluidState(next).is(Fluids.LAVA)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        if (found == null) {
            return false;
        }
        int filled = outputTank.fill(new MoltaFluidStack(Fluids.LAVA, PUMP_MB), MoltaFluidHandler.FluidAction.EXECUTE);
        if (filled < PUMP_MB) {
            return false;
        }
        level.setBlock(found, Blocks.COBBLESTONE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        setChanged();
        return true;
    }

    private void pushToNeighbours(ServerLevel serverLevel) {
        if (outputTank.getFluidAmount() <= 0) {
            return;
        }
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, machineFacing(), footprint());
        Set<BlockPos> cellSet = new HashSet<>(cells);
        int remaining = Math.min(PUSH_MB_PER_TICK, outputTank.getFluidAmount());
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    return;
                }
                BlockPos neighbourPos = cell.relative(dir);
                if (cellSet.contains(neighbourPos)) {
                    continue;
                }
                if (serverLevel.getBlockState(neighbourPos).getBlock() instanceof LiquidBlock) {
                    continue;
                }
                String key = neighbourPos.toString() + "|" + dir.getOpposite().getSerializedName();
                BlockFluidCache cache = pushCaches.computeIfAbsent(key,
                        k -> MoltaTransfer.get().createFluidCache( serverLevel,
                                neighbourPos, dir.getOpposite()));
                MoltaFluidHandler dest = cache.getCapability();
                if (dest == null || dest == combinedFluidHandler) {
                    continue;
                }
                MoltaFluidStack offer = outputTank.getFluid().copy();
                offer.setAmount(Math.min(remaining, offer.getAmount()));
                int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
                if (accepted <= 0) {
                    continue;
                }
                MoltaFluidStack toMove = offer.copy();
                toMove.setAmount(accepted);
                int moved = dest.fill(toMove, MoltaFluidHandler.FluidAction.EXECUTE);
                if (moved > 0) {
                    outputTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                    remaining -= moved;
                    setChanged();
                }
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
                return new SteamPumpMenu(windowId, playerInventory, SteamPumpBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SteamPumpBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("PumpTimer", pumpTimer);
        tag.put("OutputTank", outputTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        pumpTimer = tag.getInt("PumpTimer");
        if (tag.contains("OutputTank")) {
            outputTank.readFromNBT(tag.getCompound("OutputTank"));
        }
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: steam (fill-only). Tank 1: pumped fluid (drain-only from outside). */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            if (tank == 0) {
                return steamTank.getFluidInTank(0);
            }
            return tank == 1 ? outputTank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : OUTPUT_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && isSteam(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isSteam(resource)) {
                return 0;
            }
            return steamTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || isSteam(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            return outputTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return outputTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, outputTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, outputTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, outputTank);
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
            for (Vec3i offset : SteamPumpBlock.FOOTPRINT.worldOffsets(dir)) {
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
