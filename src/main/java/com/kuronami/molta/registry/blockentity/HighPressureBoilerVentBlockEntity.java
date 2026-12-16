package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * High-pressure boiler vent: proxies the nearest controller's water input
 * (fill-only, never drained) and steam output (drain-only, never filled),
 * and pushes controller steam to its own neighbours.
 */
public class HighPressureBoilerVentBlockEntity extends BlockEntity {
    public static final int PUSH_MB_PER_TICK = 200;

    private final IFluidHandler ventHandler = new VentHandler();
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);

    @Nullable
    private BlockPos controllerPos;
    private int tickCount;

    public HighPressureBoilerVentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HIGH_PRESSURE_BOILER_VENT.get(), pos, state);
    }

    public IFluidHandler ventHandler() {
        return ventHandler;
    }

    /** Controller cell last resolved on the server, or null before the first scan. */
    @Nullable
    public BlockPos getControllerPos() {
        return controllerPos;
    }

    @Nullable
    public HighPressureBoilerBlockEntity controller() {
        if (level == null || controllerPos == null) {
            return null;
        }
        if (!level.isLoaded(controllerPos)) {
            return null;
        }
        return level.getBlockEntity(controllerPos) instanceof HighPressureBoilerBlockEntity boiler
                ? boiler : null;
    }

    /** Resolves the nearest controller within the shell scan box (dx,dz in [-2,2], dy in [-4,4]). */
    @Nullable
    private HighPressureBoilerBlockEntity resolveController(ServerLevel serverLevel) {
        HighPressureBoilerBlockEntity cached = controller();
        if (cached != null && tickCount % 20 != 0) {
            return cached;
        }
        HighPressureBoilerBlockEntity best = null;
        int bestDist = Integer.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos candidate = worldPosition.offset(dx, dy, dz);
                    if (!serverLevel.isLoaded(candidate)) {
                        continue;
                    }
                    if (serverLevel.getBlockEntity(candidate) instanceof HighPressureBoilerBlockEntity boiler) {
                        int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = boiler;
                        }
                    }
                }
            }
        }
        controllerPos = best != null ? best.getBlockPos() : null;
        return best;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        HighPressureBoilerBlockEntity boiler = resolveController(serverLevel);
        if (boiler == null) {
            return;
        }
        pushSteam(serverLevel, boiler);
    }

    private void pushSteam(ServerLevel serverLevel, HighPressureBoilerBlockEntity boiler) {
        FluidTank steamTank = boiler.getSteamTank();
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            return;
        }
        FluidStack stored = steamTank.getFluidInTank(0);
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                return;
            }
            BlockPos neighbor = worldPosition.relative(dir);
            if (neighbor.equals(boiler.getBlockPos())) {
                continue;
            }
            IFluidHandler dest = neighborHandler(dir, serverLevel);
            if (dest == null || dest == ventHandler) {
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
                boiler.setChanged();
                remaining -= moved;
            }
        }
    }

    private IFluidHandler neighborHandler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    /** Tank 0: controller water (fill-only). Tank 1: controller steam (drain-only). */
    private final class VentHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            HighPressureBoilerBlockEntity boiler = currentController();
            if (boiler == null) {
                return FluidStack.EMPTY;
            }
            return tank == 0 ? boiler.getWaterTank().getFluidInTank(0) : boiler.getSteamTank().getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? HighPressureBoilerBlockEntity.WATER_CAPACITY_MB
                    : HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank == 0) {
                return stack.getFluid() == Fluids.WATER;
            }
            return stack.getFluid() == ModFluids.STEAM.get()
                    || stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            // Water input only; steam can never be pushed into a vent.
            if (resource.getFluid() != Fluids.WATER) {
                return 0;
            }
            HighPressureBoilerBlockEntity boiler = currentController();
            return boiler != null ? boiler.getWaterTank().fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            // Steam output only; water can never be drained from a vent.
            if (resource.isEmpty()
                    || (resource.getFluid() != ModFluids.STEAM.get()
                    && resource.getFluid() != ModFluids.SUPERHEATED_STEAM.get())) {
                return FluidStack.EMPTY;
            }
            HighPressureBoilerBlockEntity boiler = currentController();
            return boiler != null ? boiler.getSteamTank().drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            HighPressureBoilerBlockEntity boiler = currentController();
            return boiler != null ? boiler.getSteamTank().drain(maxDrain, action) : FluidStack.EMPTY;
        }

        private HighPressureBoilerBlockEntity currentController() {
            if (level == null || controllerPos == null) {
                return null;
            }
            if (!level.isLoaded(controllerPos)) {
                return null;
            }
            return level.getBlockEntity(controllerPos) instanceof HighPressureBoilerBlockEntity boiler
                    ? boiler : null;
        }
    }
}
