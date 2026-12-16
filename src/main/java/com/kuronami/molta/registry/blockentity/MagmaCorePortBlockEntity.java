package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * Magma Core shell port (steam, fluid, or forge). Proxies the nearest
 * controller found inside the shell scan box (up to 8 blocks per axis).
 * The steam port accepts water (fill-only), drains superheated steam, and
 * pushes steam to its own neighbours; the fluid port accepts blaze fuel,
 * coolant, and catalyst oil (fill-only); the forge port exposes the
 * controller inventory for automation.
 */
public class MagmaCorePortBlockEntity extends BlockEntity {
    public static final int PUSH_MB_PER_TICK = 200;
    private static final int SCAN_RADIUS = 8;

    public enum Kind {
        STEAM,
        FLUID,
        FORGE
    }

    private final Kind kind;
    private final IFluidHandler steamHandler = new SteamHandler();
    private final IFluidHandler fluidHandler = new FluidPortHandler();
    private final IItemHandler forgeHandler = new ForgeHandler();
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);

    @Nullable
    private BlockPos controllerPos;
    private long lastScanGameTime = Long.MIN_VALUE;
    private int tickCount;

    public MagmaCorePortBlockEntity(BlockPos pos, BlockState state, Kind kind) {
        super(typeFor(kind), pos, state);
        this.kind = kind;
    }

    private static BlockEntityType<MagmaCorePortBlockEntity> typeFor(Kind kind) {
        return switch (kind) {
            case STEAM -> ModBlockEntities.MAGMA_CORE_STEAM_PORT.get();
            case FLUID -> ModBlockEntities.MAGMA_CORE_FLUID_PORT.get();
            case FORGE -> ModBlockEntities.MAGMA_CORE_FORGE_PORT.get();
        };
    }

    public Kind kind() {
        return kind;
    }

    public IFluidHandler steamHandler() {
        return steamHandler;
    }

    public IFluidHandler fluidHandler() {
        return fluidHandler;
    }

    public IItemHandler itemHandler() {
        return forgeHandler;
    }

    /** Controller cell last resolved on the server, or null before the first scan. */
    @Nullable
    public BlockPos getControllerPos() {
        return controllerPos;
    }

    @Nullable
    public MagmaCoreBlockEntity controller() {
        if (level == null || controllerPos == null) {
            return null;
        }
        if (!level.isLoaded(controllerPos)) {
            return null;
        }
        return level.getBlockEntity(controllerPos) instanceof MagmaCoreBlockEntity core ? core : null;
    }

    /** Resolves the nearest controller within the shell scan box. */
    @Nullable
    private MagmaCoreBlockEntity resolveController(ServerLevel serverLevel) {
        MagmaCoreBlockEntity cached = controller();
        long now = serverLevel.getGameTime();
        if (lastScanGameTime != Long.MIN_VALUE && now - lastScanGameTime < 20) {
            return cached;
        }
        lastScanGameTime = now;
        MagmaCoreBlockEntity best = null;
        int bestDist = Integer.MAX_VALUE;
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dy = -SCAN_RADIUS; dy <= SCAN_RADIUS; dy++) {
                for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                    BlockPos candidate = worldPosition.offset(dx, dy, dz);
                    if (!serverLevel.isLoaded(candidate)) {
                        continue;
                    }
                    if (serverLevel.getBlockEntity(candidate) instanceof MagmaCoreBlockEntity core) {
                        int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = core;
                        }
                    }
                }
            }
        }
        controllerPos = best != null ? best.getBlockPos() : null;
        return best;
    }

    private MagmaCoreBlockEntity currentController() {
        MagmaCoreBlockEntity cached = controller();
        if (cached != null) {
            return cached;
        }
        if (level instanceof ServerLevel serverLevel) {
            return resolveController(serverLevel);
        }
        return null;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (kind != Kind.STEAM) {
            return;
        }
        MagmaCoreBlockEntity core = resolveController(serverLevel);
        if (core == null) {
            return;
        }
        pushSteam(serverLevel, core);
    }

    private void pushSteam(ServerLevel serverLevel, MagmaCoreBlockEntity core) {
        FluidTank steamTank = core.getSteamTank();
        int remaining = Math.min(PUSH_MB_PER_TICK, steamTank.getFluidAmount());
        if (remaining <= 0) {
            return;
        }
        FluidStack stored = steamTank.getFluidInTank(0);
        SteamSegment segment = SteamNetworkManager.get(serverLevel)
                .adjacentSegment(serverLevel, java.util.List.of(worldPosition));
        if (segment != null) {
            int cap = SteamPressureNetworkLogic.boilerPressureCapMbar(
                    SteamPressureNetworkLogic.BoilerKind.MAGMA_CORE, 0, 0, true, false, false);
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
            BlockPos neighbor = worldPosition.relative(dir);
            if (neighbor.equals(core.getBlockPos())) {
                continue;
            }
            IFluidHandler dest = neighborHandler(dir, serverLevel);
            if (dest == null || dest == steamHandler) {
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
                core.setChanged();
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

    /** Steam port view: tank 0 water (fill-only), tank 1 superheated steam (drain-only). */
    private final class SteamHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            MagmaCoreBlockEntity core = currentController();
            if (core == null) {
                return FluidStack.EMPTY;
            }
            return tank == 0 ? core.getWaterTank().getFluidInTank(0) : core.getSteamTank().getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? MagmaCoreBlockEntity.WATER_CAPACITY_MB
                    : MagmaCoreBlockEntity.STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank == 0) {
                return stack.getFluid() == Fluids.WATER;
            }
            return stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.getFluid() != Fluids.WATER) {
                return 0;
            }
            MagmaCoreBlockEntity core = currentController();
            return core != null ? core.getWaterTank().fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.SUPERHEATED_STEAM.get()) {
                return FluidStack.EMPTY;
            }
            MagmaCoreBlockEntity core = currentController();
            return core != null ? core.getSteamTank().drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            MagmaCoreBlockEntity core = currentController();
            return core != null ? core.getSteamTank().drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }

    /** Fluid port view: blaze fuel / coolant / catalyst oil inputs (fill-only). */
    private final class FluidPortHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            MagmaCoreBlockEntity core = currentController();
            if (core == null) {
                return FluidStack.EMPTY;
            }
            return portTank(core, tank).getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return switch (tank) {
                case 0 -> MagmaCoreBlockEntity.BLAZE_CAPACITY_MB;
                case 1 -> MagmaCoreBlockEntity.COOLANT_CAPACITY_MB;
                default -> MagmaCoreBlockEntity.CATALYST_CAPACITY_MB;
            };
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            MagmaCoreBlockEntity core = currentController();
            return core != null && portTank(core, tank).isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            MagmaCoreBlockEntity core = currentController();
            if (core == null) {
                return 0;
            }
            FluidTank target = fillTarget(core, resource.getFluid());
            return target != null ? target.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }

        private FluidTank portTank(MagmaCoreBlockEntity core, int tank) {
            return switch (tank) {
                case 0 -> core.getBlazeTank();
                case 1 -> core.getCoolantTank();
                default -> core.getCatalystTank();
            };
        }

        private FluidTank fillTarget(MagmaCoreBlockEntity core, net.minecraft.world.level.material.Fluid fluid) {
            if (fluid == ModFluids.BLAZE_FUEL.get()) {
                return core.getBlazeTank();
            }
            if (fluid == ModFluids.COOLANT_FLUID.get()) {
                return core.getCoolantTank();
            }
            if (fluid == ModFluids.CATALYST_OIL.get()) {
                return core.getCatalystTank();
            }
            return null;
        }
    }

    /** Forge port view: controller inventory; automation may not insert into the output slot. */
    private final class ForgeHandler implements IItemHandler {
        @Override
        public int getSlots() {
            MagmaCoreBlockEntity core = currentController();
            return core != null ? core.getInventory().getSlots() : 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            MagmaCoreBlockEntity core = currentController();
            return core != null && slot >= 0 && slot < core.getInventory().getSlots()
                    ? core.getInventory().getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            MagmaCoreBlockEntity core = currentController();
            if (core == null || slot < 0 || slot >= core.getInventory().getSlots() || slot == 3) {
                return stack;
            }
            if (!core.getInventory().isItemValid(slot, stack)) {
                return stack;
            }
            return core.getInventory().insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            MagmaCoreBlockEntity core = currentController();
            if (core == null || slot < 0 || slot >= core.getInventory().getSlots()) {
                return ItemStack.EMPTY;
            }
            return core.getInventory().extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            MagmaCoreBlockEntity core = currentController();
            return core != null && slot >= 0 && slot < core.getInventory().getSlots()
                    ? core.getInventory().getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            MagmaCoreBlockEntity core = currentController();
            if (core == null || slot < 0 || slot >= core.getInventory().getSlots() || slot == 3) {
                return false;
            }
            if (slot == 0) {
                return stack.is(ModItems.TEMPERED_BLACKSTEEL_INGOT.get());
            }
            if (slot == 1) {
                return stack.is(ModItems.CINDER_GOLD_INGOT.get());
            }
            return stack.is(Items.NETHERITE_SCRAP);
        }
    }
}
