package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

public class SteamCondenserBlockEntity extends BlockEntity {
    public static final int CAPACITY_MB = 4000;
    public static final int STEAM_CAPACITY_MB = CAPACITY_MB;
    public static final int WATER_CAPACITY_MB = CAPACITY_MB;
    public static final int PUSH_MB_PER_TICK = 100;
    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    private final FluidTank steamTank = new FluidTank(CAPACITY_MB, stack -> isSteam(stack));
    private final FluidTank waterTank = new FluidTank(CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);
    private final IFluidHandler externalHandler = new ExternalHandler();
    /** Last steam amount pushed to clients; resynced on empty/non-empty flips or 500 mB shifts. */
    private int lastSyncedSteamAmount = -1;

    public SteamCondenserBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_CONDENSER.get(), pos, state);
    }

    static boolean isSteam(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid.is(STEAM_TAG);
    }

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public boolean isSuperheatedSteam() {
        return !steamTank.getFluid().isEmpty()
                && steamTank.getFluid().getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    public IFluidHandler externalHandler() {
        return externalHandler;
    }

    public IFluidHandler handler(Direction side) {
        return externalHandler;
    }

    private boolean exposedToAir() {
        BlockPos above = worldPosition.above();
        BlockState aboveState = level.getBlockState(above);
        if (!aboveState.isAir() && !aboveState.is(Blocks.ICE) && !aboveState.is(Blocks.BLUE_ICE)
                && !aboveState.is(Blocks.FROSTED_ICE)) {
            return !hasCoolingNeighbour();
        }
        return true;
    }

    private boolean hasCoolingNeighbour() {
        for (Direction dir : Direction.values()) {
            BlockState neighbour = level.getBlockState(worldPosition.relative(dir));
            if (neighbour.is(Blocks.ICE) || neighbour.is(Blocks.BLUE_ICE)
                    || neighbour.is(Blocks.FROSTED_ICE) || neighbour.is(Blocks.WATER)
                    || neighbour.is(Blocks.BUBBLE_COLUMN)) {
                return true;
            }
            if (level.getFluidState(worldPosition.relative(dir)).isSource()) {
                return true;
            }
        }
        return false;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int steamRate = exposedToAir() ? 120 : 80;
        int steamAvailable = Math.min(steamRate, steamTank.getFluidAmount());
        int waterRoom = waterTank.getSpace();
        int waterOut = Math.min(waterRoom, steamAvailable / 4);
        if (steamAvailable >= 4 && waterOut > 0) {
            int steamUsed = waterOut * 4;
            FluidStack steam = steamTank.getFluid().copy();
            steam.setAmount(steamUsed);
            // Drain exact steam, then add the same fluid type as water at 4:1.
            FluidStack drained = steamTank.drain(steam, IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                int added = waterTank.fill(new FluidStack(Fluids.WATER, drained.getAmount() / 4),
                        IFluidHandler.FluidAction.EXECUTE);
                if (added > 0) {
                    setChanged();
                }
            }
        }
        int remaining = Math.min(PUSH_MB_PER_TICK, waterTank.getFluidAmount());
        Direction[] sides = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (Direction dir : sides) {
            if (remaining <= 0) {
                break;
            }
            BlockPos neighbourPos = worldPosition.relative(dir);
            if (serverLevel.getBlockState(neighbourPos).getBlock() instanceof LiquidBlock) {
                continue;
            }
            BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                    d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                            neighbourPos, d.getOpposite()));
            IFluidHandler handler = cache.getCapability();
            if (handler == null) {
                continue;
            }
            FluidStack offer = waterTank.getFluid().copy();
            offer.setAmount(Math.min(remaining, offer.getAmount()));
            int accepted = handler.fill(offer, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            FluidStack toMove = offer.copy();
            toMove.setAmount(accepted);
            int moved = handler.fill(toMove, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                waterTank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                remaining -= moved;
                setChanged();
            }
        }
        syncSteamToClients(serverLevel);
    }

    /** Pushes the tank state so the client {@code animateTick} (drips, vapour) tracks the steam level. */
    private void syncSteamToClients(ServerLevel serverLevel) {
        int current = steamTank.getFluidAmount();
        boolean flipped = lastSyncedSteamAmount >= 0
                && (lastSyncedSteamAmount > 0) != (current > 0);
        if (lastSyncedSteamAmount < 0 || flipped
                || Math.abs(current - lastSyncedSteamAmount) >= 500) {
            lastSyncedSteamAmount = current;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        lastSyncedSteamAmount = steamTank.getFluidAmount();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>
            getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        super.handleUpdateTag(tag, provider);
    }

    private final class ExternalHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? steamTank.getFluidInTank(0) : waterTank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 ? steamTank.isFluidValid(0, stack) : waterTank.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.getFluid() == Fluids.WATER) {
                return waterTank.fill(resource, action);
            }
            return steamTank.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.getFluid() == Fluids.WATER) {
                return waterTank.drain(resource, action);
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return waterTank.drain(maxDrain, action);
        }
    }
}
