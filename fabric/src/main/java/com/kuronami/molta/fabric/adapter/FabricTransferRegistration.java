package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemHandler;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.FullItemFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Registers every Molta block entity, multiblock proxy block, and steam bucket
 * item with Fabric Transfer API v1 ({@link FluidStorage#SIDED},
 * {@link ItemStorage#SIDED}, {@link FluidStorage#ITEM}), mirroring
 * {@code NeoModCapabilities} 1:1.
 */
public final class FabricTransferRegistration {

    private FabricTransferRegistration() {
    }

    @Nullable
    private static Storage<FluidVariant> adaptFluid(@Nullable MoltaFluidHandler handler) {
        return handler == null ? null : new FabricFluidStorage(handler);
    }

    @Nullable
    private static Storage<ItemVariant> adaptItem(@Nullable MoltaItemHandler handler) {
        return handler == null ? null : new FabricItemStorage(handler);
    }

    public static void registerAll() {
        // Pipes, valves, tanks, troughs, spouts, intake
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalHandler()), ModBlockEntities.WATER_INTAKE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.FLUID_PIPE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.BRONZE_FLUID_PIPE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.COPPER_VALVE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.PRESSURE_REGULATOR.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.PRESSURE_DRUM.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.getFluidHandler()), ModBlockEntities.CAST_IRON_TANK.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalHandler(side)), ModBlockEntities.MOLTEN_TROUGH.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalHandler(side)), ModBlockEntities.MOLTEN_SPOUT.get());

        // Boilers
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalHandler()), ModBlockEntities.STEAM_BOILER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_BOILER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.MAGMA_BOILER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.MAGMA_BOILER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.WASTE_HEAT_BOILER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.ventHandler()), ModBlockEntities.HIGH_PRESSURE_BOILER_VENT.get());

        // Processing machines
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_CRUSHER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_CRUSHER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_FURNACE.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_FURNACE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_ROLLER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_ROLLER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.ORE_WASHER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.ORE_WASHER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_SAW.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_SAW.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_PUMP.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_PUMP.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.CRUCIBLE_MELTER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.CRUCIBLE_MELTER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.ALLOY_MIXER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.ALLOY_MIXER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.CASTING_STAMPER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.CASTING_STAMPER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.DISTILLATION_ALEMBIC.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.DISTILLATION_ALEMBIC.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_DIGESTER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_DIGESTER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.QUENCHING_BATH.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.QUENCHING_BATH.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.SUBTERRANEAN_BORE.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.SUBTERRANEAN_BORE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.GREAT_FORGE_PRESS.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.GREAT_FORGE_PRESS.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_CRAFTER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_CRAFTER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_BREAKER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_BREAKER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.FLUID_BOTTLER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.FLUID_BOTTLER.get());

        // Logistics, storage, utility, endgame
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_CHARGING_STAND.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.fluidHandler(side)), ModBlockEntities.SIDE_PORT.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.itemHandler(side)), ModBlockEntities.SIDE_PORT.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.handler(side)), ModBlockEntities.ITEM_FILTER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.handler(side)), ModBlockEntities.FLUID_FILTER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.COOLING_JACKET.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.LARGE_BRONZE_VAULT.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.METAL_CRATE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.LARGE_BRONZE_TANK.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.COPPER_PIPE_NOZZLE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.ANCHOR_CORE.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.SUBTERRANEAN_RELAY.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.SUBTERRANEAN_RELAY.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.MAGMA_CORE_CONTROLLER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_SCAVENGER_DOCK.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_SCAVENGER_DOCK.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_HARVESTER_DOCK.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_HARVESTER_DOCK.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_DRONE_PORT.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_DRONE_PORT.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.STEAM_PLACER.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.STEAM_PLACER.get());
        FluidStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptFluid(be.externalFluidHandler()), ModBlockEntities.SLAG_DRAIN.get());
        ItemStorage.SIDED.registerForBlockEntity(
                (be, side) -> adaptItem(be.externalItemHandler()), ModBlockEntities.SLAG_DRAIN.get());

        // Multi-cell proxy: expose the controller's handlers at MACHINE_PART positions.
        FluidStorage.SIDED.registerForBlocks(
                (level, pos, state, be, side) -> machinePartFluidStorage(level, pos, state),
                ModBlocks.MACHINE_PART.get());
        ItemStorage.SIDED.registerForBlocks(
                (level, pos, state, be, side) -> machinePartItemStorage(level, pos, state),
                ModBlocks.MACHINE_PART.get());

        // Steam buckets (1,000 mB = 81,000 droplets -> empty bucket on drain)
        FluidStorage.ITEM.registerForItems(
                (stack, context) -> new FullItemFluidStorage(
                        context, Items.BUCKET, FluidVariant.of(ModFluids.STEAM.get()), FluidConstants.BUCKET),
                ModItems.STEAM_BUCKET.get());
        FluidStorage.ITEM.registerForItems(
                (stack, context) -> new FullItemFluidStorage(
                        context, Items.BUCKET, FluidVariant.of(ModFluids.SUPERHEATED_STEAM.get()), FluidConstants.BUCKET),
                ModItems.SUPERHEATED_STEAM_BUCKET.get());
    }

    @Nullable
    private static Storage<FluidVariant> machinePartFluidStorage(Level level, BlockPos pos, BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof IMoltaMachine machine) {
            return adaptFluid(machine.externalFluidHandler());
        }
        return null;
    }

    @Nullable
    private static Storage<ItemVariant> machinePartItemStorage(Level level, BlockPos pos, BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof IMoltaMachine machine) {
            return adaptItem(machine.externalItemHandler());
        }
        return null;
    }
}
