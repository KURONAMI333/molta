package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModCapabilities {

    private ModCapabilities() {
    }

    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.WATER_INTAKE.get(),
                (be, side) -> be.externalHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.FLUID_PIPE.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.COPPER_VALVE.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.PRESSURE_REGULATOR.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.PRESSURE_DRUM.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.CAST_IRON_TANK.get(),
                (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.MOLTEN_TROUGH.get(),
                (be, side) -> be.externalHandler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.MOLTEN_SPOUT.get(),
                (be, side) -> be.externalHandler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_BOILER.get(),
                (be, side) -> be.externalHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_BOILER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.MAGMA_BOILER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_CRUSHER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_FURNACE.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_ROLLER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_CRUSHER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_FURNACE.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_ROLLER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.ORE_WASHER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ORE_WASHER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_SAW.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_SAW.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_PUMP.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_PUMP.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.CRUCIBLE_MELTER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.ALLOY_MIXER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.CASTING_STAMPER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CRUCIBLE_MELTER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ALLOY_MIXER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CASTING_STAMPER.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.MAGMA_BOILER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.WASTE_HEAT_BOILER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_CHARGING_STAND.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.BRONZE_FLUID_PIPE.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.SIDE_PORT.get(),
                (be, side) -> be.fluidHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SIDE_PORT.get(),
                (be, side) -> be.itemHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ITEM_FILTER.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.FLUID_FILTER.get(),
                (be, side) -> be.handler(side));
        // Multi-cell proxy: expose the controller's handlers at part positions.
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> machinePartFluidHandler(level, pos, state),
                ModBlocks.MACHINE_PART.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) -> machinePartItemHandler(level, pos, state),
                ModBlocks.MACHINE_PART.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.HIGH_PRESSURE_BOILER_VENT.get(),
                (be, side) -> be.ventHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.DISTILLATION_ALEMBIC.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.DISTILLATION_ALEMBIC.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.QUENCHING_BATH.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.QUENCHING_BATH.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.SUBTERRANEAN_BORE.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SUBTERRANEAN_BORE.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.COOLING_JACKET.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get(),
                (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.LARGE_BRONZE_VAULT.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.LARGE_BRONZE_TANK.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.COPPER_PIPE_NOZZLE.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.ANCHOR_CORE.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.SUBTERRANEAN_RELAY.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SUBTERRANEAN_RELAY.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.GREAT_FORGE_PRESS.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.GREAT_FORGE_PRESS.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.MAGMA_CORE_CONTROLLER.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.MAGMA_CORE_CONTROLLER.get(),
                (be, side) -> null);
        for (var holder : java.util.List.of(
                ModBlockEntities.STEAM_CRAFTER, ModBlockEntities.STEAM_BREAKER, ModBlockEntities.STEAM_VACUUM,
                ModBlockEntities.FLUID_BOTTLER)) {
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, holder.get(),
                    (be, side) -> switch (be) {
                        case com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity machine ->
                                machine.externalFluidHandler();
                        case com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity machine ->
                                machine.externalFluidHandler();
                        case com.kuronami.molta.registry.blockentity.SteamVacuumBlockEntity machine ->
                                machine.externalFluidHandler();
                        case com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity machine ->
                                machine.externalFluidHandler();
                        default -> null;
                    });
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, holder.get(),
                    (be, side) -> switch (be) {
                        case com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity machine ->
                                machine.externalItemHandler();
                        case com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity machine ->
                                machine.externalItemHandler();
                        case com.kuronami.molta.registry.blockentity.SteamVacuumBlockEntity machine ->
                                machine.externalItemHandler();
                        case com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity machine ->
                                machine.externalItemHandler();
                        default -> null;
                    });
        }
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_SCAVENGER_DOCK.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_SCAVENGER_DOCK.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_HARVESTER_DOCK.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_HARVESTER_DOCK.get(),
                (be, side) -> be.externalItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_DRONE_PORT.get(),
                (be, side) -> be.externalFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STEAM_DRONE_PORT.get(),
                (be, side) -> be.externalItemHandler());
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> new SteamBucketHandler(stack), ModItems.STEAM_BUCKET.get());
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> new SteamBucketHandler(stack, ModFluids.SUPERHEATED_STEAM,
                        ModItems.SUPERHEATED_STEAM_BUCKET.get()),
                ModItems.SUPERHEATED_STEAM_BUCKET.get());
        // Steam buggy tank module: the 64,000 mB tank exists only while attached.
        event.registerEntity(Capabilities.FluidHandler.ENTITY, ModEntities.STEAM_BUGGY.get(),
                (buggy, context) -> buggy.getTankFluidHandler());
    }

    private static IFluidHandler machinePartFluidHandler(Level level, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof IMoltaMachine machine) {
            return machine.externalFluidHandler();
        }
        return null;
    }

    private static IItemHandler machinePartItemHandler(Level level, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof IMoltaMachine machine) {
            return machine.externalItemHandler();
        }
        return null;
    }
}
