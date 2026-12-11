package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamBucketHandler;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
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
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> new SteamBucketHandler(stack), ModItems.STEAM_BUCKET.get());
    }
}
