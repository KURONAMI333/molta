package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.bus.api.SubscribeEvent;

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
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.CAST_IRON_TANK.get(),
                (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.STEAM_BOILER.get(),
                (be, side) -> be.externalHandler());
        // Multi-cell proxy: expose the controller's handler at part positions.
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> machinePartHandler(level, pos, state),
                ModBlocks.MACHINE_PART.get());
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> new SteamBucketHandler(stack), ModItems.STEAM_BUCKET.get());
    }

    /**
     * Controller fluid handler for a {@code machine_part} cell. Mandatory guard:
     * an unloaded controller yields no capability (never a live BE from an
     * unloaded chunk).
     */
    private static IFluidHandler machinePartHandler(Level level, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof SteamBoilerBlockEntity boiler) {
            return boiler.externalHandler();
        }
        return null;
    }
}
