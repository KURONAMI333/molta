package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Reads the fullest neighbouring fluid handler each tick and exposes it as
 * a comparator signal (0..15) via the block's analog output.
 */
public class PressureGaugeBlockEntity extends BlockEntity {
    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    private int signal;
    private double pressureBar;
    private float fillRatio;

    private static boolean isSteamFluid(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid.is(STEAM_TAG);
    }

    public PressureGaugeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRESSURE_GAUGE.get(), pos, state);
    }

    public int getAnalogSignal() {
        return signal;
    }

    /** Steam pressure in BAR of the strongest neighbouring machine or tank (0 when none). */
    public double getPressureBar() {
        return pressureBar;
    }

    /** Fill ratio [0, 1] of the block behind the dial (machine or fluid tank). */
    public float getFillRatio() {
        return fillRatio;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        fillRatio = computeBehindFill(serverLevel);
        pressureBar = computePressureBar(serverLevel);
        int computed = computeSignal(serverLevel);
        int dialLevel = computed == 0 ? 0 : Math.min(4, 1 + (computed - 1) / 4);
        BlockState gaugeState = getBlockState();
        if (gaugeState.getValue(PressureGaugeBlock.LEVEL) != dialLevel) {
            serverLevel.setBlock(worldPosition, gaugeState.setValue(PressureGaugeBlock.LEVEL, dialLevel), Block.UPDATE_CLIENTS);
        }
        if (computed != signal) {
            signal = computed;
            serverLevel.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private double computePressureBar(ServerLevel serverLevel) {
        SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
        double bestPooled = 0.0;
        boolean anyPooled = false;
        for (SteamSegment segment : manager.adjacentSegments(serverLevel, worldPosition)) {
            if (segment.amountMb() > 0) {
                bestPooled = Math.max(bestPooled, segment.pressureBar());
                anyPooled = true;
            }
        }
        if (anyPooled) {
            return bestPooled;
        }
        double best = 0.0;
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!serverLevel.isLoaded(neighborPos)) {
                continue;
            }
            if (serverLevel.getBlockEntity(neighborPos) instanceof AbstractSteamProcessingBlockEntity machine) {
                best = Math.max(best, machine.currentPressureBar());
                continue;
            }
            if (serverLevel.getBlockEntity(neighborPos) instanceof PressureRegulatorBlockEntity regulator) {
                best = Math.max(best, regulator.getCurrentBar());
                continue;
            }
            IFluidHandler handler = serverLevel.getCapability(Capabilities.FluidHandler.BLOCK,
                    neighborPos, dir.getOpposite());
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.getTanks(); i++) {
                int capacity = handler.getTankCapacity(i);
                if (capacity <= 0) {
                    continue;
                }
                FluidStack fluid = handler.getFluidInTank(i);
                if (!isSteamFluid(fluid)) {
                    continue;
                }
                boolean superheated = fluid.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
                best = Math.max(best, SteamPressureLogic.computeBar(fluid.getAmount(), capacity,
                        superheated, 0, 0.0));
            }
        }
        return best;
    }

    /** Fill ratio of the block behind the dial: machine fill or fullest tank. */
    private float computeBehindFill(ServerLevel serverLevel) {
        Direction facing = getBlockState().getValue(PressureGaugeBlock.FACING);
        BlockPos behindPos = worldPosition.relative(facing.getOpposite());
        if (!serverLevel.isLoaded(behindPos)) {
            return 0.0F;
        }
        BlockEntity behind = serverLevel.getBlockEntity(behindPos);
        if (behind == null && serverLevel.getBlockState(behindPos).getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(behindPos, serverLevel.getBlockState(behindPos));
            if (serverLevel.isLoaded(masterPos)) {
                behind = serverLevel.getBlockEntity(masterPos);
            }
        }
        if (behind instanceof IMoltaMachine machine) {
            return clamp01(machine.fillRatio());
        }
        IFluidHandler handler = serverLevel.getCapability(Capabilities.FluidHandler.BLOCK, behindPos, facing);
        if (handler != null && handler.getTanks() > 0) {
            float max = 0.0F;
            for (int i = 0; i < handler.getTanks(); i++) {
                int capacity = handler.getTankCapacity(i);
                if (capacity > 0) {
                    max = Math.max(max, (float) handler.getFluidInTank(i).getAmount() / (float) capacity);
                }
            }
            return clamp01(max);
        }
        return 0.0F;
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private int computeSignal(ServerLevel serverLevel) {
        double pooledBar = computePressureBar(serverLevel);
        // Pool segments read on the 12 BAR scale; only prefer the pool
        // reading when a neighbouring segment actually holds steam.
        SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
        for (SteamSegment segment : manager.adjacentSegments(serverLevel, worldPosition)) {
            if (segment.amountMb() > 0) {
                int pooled = (int) Math.round(pooledBar / 12.0 * 15.0);
                return Math.max(0, Math.min(15, pooled));
            }
        }
        double maxRatio = 0.0;
        for (Direction dir : Direction.values()) {
            IFluidHandler handler = serverLevel.getCapability(Capabilities.FluidHandler.BLOCK,
                    worldPosition.relative(dir), dir.getOpposite());
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.getTanks(); i++) {
                int capacity = handler.getTankCapacity(i);
                if (capacity <= 0) {
                    continue;
                }
                FluidStack fluid = handler.getFluidInTank(i);
                double ratio = (double) fluid.getAmount() / (double) capacity;
                if (ratio > maxRatio) {
                    maxRatio = ratio;
                }
            }
        }
        maxRatio = Math.max(maxRatio, fillRatio);
        int result = (int) Math.round(maxRatio * 15.0);
        return Math.max(0, Math.min(15, result));
    }
}
