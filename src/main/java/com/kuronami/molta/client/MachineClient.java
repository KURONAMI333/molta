package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.render.AlloyMixerRenderer;
import com.kuronami.molta.machine.client.render.CastingStamperRenderer;
import com.kuronami.molta.machine.client.render.CopperBellowsRenderer;
import com.kuronami.molta.machine.client.render.CopperPipeNozzleRenderer;
import com.kuronami.molta.machine.client.render.CrucibleMelterRenderer;
import com.kuronami.molta.machine.client.render.FluidPipeRenderer;
import com.kuronami.molta.machine.client.render.HighPressureBoilerMonumentRenderer;
import com.kuronami.molta.machine.client.render.MagmaBoilerRenderer;
import com.kuronami.molta.machine.client.render.SidePortRenderer;
import com.kuronami.molta.machine.client.render.WasteHeatBoilerRenderer;
import com.kuronami.molta.machine.client.render.HeavyBlastDoorRenderer;
import com.kuronami.molta.machine.client.render.MachinePlacementPreviewRenderer;
import com.kuronami.molta.machine.client.render.SteamBoilerRenderer;
import com.kuronami.molta.machine.client.render.SteamChargingStandRenderer;
import com.kuronami.molta.machine.client.render.SteamCrusherRenderer;
import com.kuronami.molta.machine.client.render.SteamFurnaceRenderer;
import com.kuronami.molta.machine.client.render.SteamRollerRenderer;
import com.kuronami.molta.machine.client.render.AnchorCoreRenderer;
import com.kuronami.molta.machine.client.render.SubterraneanRelayRenderer;
import com.kuronami.molta.machine.client.render.GreatForgePressRenderer;
import com.kuronami.molta.machine.client.render.PressureDrumRenderer;
import com.kuronami.molta.machine.client.render.SafetyReliefValveRenderer;
import com.kuronami.molta.machine.client.render.MoltenSpoutRenderer;
import com.kuronami.molta.machine.client.render.MoltenTroughRenderer;
import com.kuronami.molta.machine.client.render.OreWasherRenderer;
import com.kuronami.molta.machine.client.render.SteamSawRenderer;
import com.kuronami.molta.machine.client.render.SteamPumpRenderer;
import com.kuronami.molta.machine.client.render.SteamWhistleRenderer;
import com.kuronami.molta.machine.client.render.CoolingJacketRenderer;
import com.kuronami.molta.machine.client.render.DistillationAlembicRenderer;
import com.kuronami.molta.machine.client.render.QuenchingBathRenderer;
import com.kuronami.molta.machine.client.render.SubterraneanBoreRenderer;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.block.AnchorCoreBlock;
import com.kuronami.molta.registry.block.SubterraneanRelayBlock;
import com.kuronami.molta.registry.block.GreatForgePressBlock;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.machine.client.render.SteamCrafterRenderer;
import com.kuronami.molta.machine.client.render.SteamBreakerRenderer;
import com.kuronami.molta.machine.client.render.FluidBottlerRenderer;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.menu.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MachineClient {

    private MachineClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.STEAM_BUGGY.get(), SteamBuggyRenderer::new);
        event.registerEntityRenderer(ModEntities.STEAM_AUTOMATON.get(), SteamAutomatonRenderer::new);
        event.registerEntityRenderer(ModEntities.SCAVENGER_BOT.get(), ScavengerBotRenderer::new);
        event.registerEntityRenderer(ModEntities.HARVESTER_BOT.get(), HarvesterBotRenderer::new);
        event.registerEntityRenderer(ModEntities.STEAM_DRONE.get(), SteamDroneRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_BOILER.get(), SteamBoilerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_CRUSHER.get(), SteamCrusherRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_FURNACE.get(), SteamFurnaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_ROLLER.get(), SteamRollerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_BLAST_DOOR.get(), HeavyBlastDoorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COPPER_BELLOWS.get(), CopperBellowsRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COPPER_PIPE_NOZZLE.get(), CopperPipeNozzleRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRUCIBLE_MELTER.get(), CrucibleMelterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ALLOY_MIXER.get(), AlloyMixerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CASTING_STAMPER.get(), CastingStamperRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MAGMA_BOILER.get(), MagmaBoilerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WASTE_HEAT_BOILER.get(), WasteHeatBoilerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_CHARGING_STAND.get(), SteamChargingStandRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SIDE_PORT.get(), SidePortRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ORE_WASHER.get(), OreWasherRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_SAW.get(), SteamSawRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_PUMP.get(), SteamPumpRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_WHISTLE.get(), SteamWhistleRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DISTILLATION_ALEMBIC.get(), DistillationAlembicRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.QUENCHING_BATH.get(), QuenchingBathRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COOLING_JACKET.get(), CoolingJacketRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUBTERRANEAN_BORE.get(), SubterraneanBoreRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANCHOR_CORE.get(), AnchorCoreRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SUBTERRANEAN_RELAY.get(), SubterraneanRelayRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.GREAT_FORGE_PRESS.get(), GreatForgePressRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PRESSURE_DRUM.get(), PressureDrumRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                HighPressureBoilerMonumentRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SAFETY_RELIEF_VALVE.get(), SafetyReliefValveRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), MagmaCoreRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LARGE_BRONZE_TANK.get(),
                com.kuronami.molta.machine.client.render.LargeBronzeTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LARGE_BRONZE_VAULT.get(),
                com.kuronami.molta.machine.client.render.LargeBronzeVaultRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MOLTEN_TROUGH.get(), MoltenTroughRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MOLTEN_SPOUT.get(), MoltenSpoutRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_CRAFTER.get(), SteamCrafterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_BREAKER.get(), SteamBreakerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_BOTTLER.get(), FluidBottlerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_PIPE.get(), FluidPipeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BRONZE_FLUID_PIPE.get(), FluidPipeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get(), FluidPipeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_SCAVENGER_DOCK.get(),
                com.kuronami.molta.machine.client.render.SteamScavengerDockRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_HARVESTER_DOCK.get(),
                com.kuronami.molta.machine.client.render.SteamHarvesterDockRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_DRONE_PORT.get(),
                com.kuronami.molta.machine.client.render.SteamDronePortRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.METAL_CRATE.get(), MetalCrateRenderer::new);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_BOILER.get(), ModBlocks.STEAM_BOILER.get(),
                SteamBoilerBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_CRUSHER.get(), ModBlocks.STEAM_CRUSHER.get(),
                SteamCrusherBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_FURNACE.get(), ModBlocks.STEAM_FURNACE.get(),
                SteamFurnaceBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_ROLLER.get(), ModBlocks.STEAM_ROLLER.get(),
                SteamRollerBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.HEAVY_BLAST_DOOR.get(), ModBlocks.HEAVY_BLAST_DOOR.get(),
                HeavyBlastDoorBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.CRUCIBLE_MELTER.get(), ModBlocks.CRUCIBLE_MELTER.get(),
                CrucibleMelterBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.ALLOY_MIXER.get(), ModBlocks.ALLOY_MIXER.get(),
                AlloyMixerBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.CASTING_STAMPER.get(), ModBlocks.CASTING_STAMPER.get(),
                CastingStamperBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.MAGMA_BOILER.get(), ModBlocks.MAGMA_BOILER.get(),
                MagmaBoilerBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.ORE_WASHER.get(), ModBlocks.ORE_WASHER.get(),
                OreWasherBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_SAW.get(), ModBlocks.STEAM_SAW.get(),
                SteamSawBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_PUMP.get(), ModBlocks.STEAM_PUMP.get(),
                SteamPumpBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.DISTILLATION_ALEMBIC.get(), ModBlocks.DISTILLATION_ALEMBIC.get(),
                DistillationAlembicBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.QUENCHING_BATH.get(), ModBlocks.QUENCHING_BATH.get(),
                QuenchingBathBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.SUBTERRANEAN_BORE.get(), ModBlocks.SUBTERRANEAN_BORE.get(),
                SubterraneanBoreBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.ANCHOR_CORE.get(), ModBlocks.ANCHOR_CORE.get(),
                AnchorCoreBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.SUBTERRANEAN_RELAY.get(), ModBlocks.SUBTERRANEAN_RELAY.get(),
                SubterraneanRelayBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.GREAT_FORGE_PRESS.get(), ModBlocks.GREAT_FORGE_PRESS.get(),
                GreatForgePressBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.PRESSURE_DRUM.get(), ModBlocks.PRESSURE_DRUM.get(),
                com.kuronami.molta.registry.block.PressureDrumBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.MAGMA_CORE_CONTROLLER.get(),
                ModBlocks.MAGMA_CORE_CONTROLLER.get(), MagmaCoreControllerBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.LARGE_BRONZE_TANK.get(),
                ModBlocks.LARGE_BRONZE_TANK.get(),
                com.kuronami.molta.registry.block.LargeBronzeTankBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.LARGE_BRONZE_VAULT.get(),
                ModBlocks.LARGE_BRONZE_VAULT.get(),
                com.kuronami.molta.registry.block.LargeBronzeVaultBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_CRAFTER.get(), ModBlocks.STEAM_CRAFTER.get(),
                SteamCrafterBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.FLUID_BOTTLER.get(), ModBlocks.FLUID_BOTTLER.get(),
                FluidBottlerBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_SCAVENGER_DOCK.get(),
                ModBlocks.STEAM_SCAVENGER_DOCK.get(),
                com.kuronami.molta.registry.block.SteamScavengerDockBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_HARVESTER_DOCK.get(),
                ModBlocks.STEAM_HARVESTER_DOCK.get(),
                com.kuronami.molta.registry.block.SteamHarvesterDockBlock.FOOTPRINT);
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_DRONE_PORT.get(),
                ModBlocks.STEAM_DRONE_PORT.get(),
                com.kuronami.molta.registry.block.SteamDronePortBlock.FOOTPRINT);
    }

    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.STEAM_BOILER.get(), SteamBoilerScreen::new);
        event.register(ModMenus.STEAM_CRUSHER.get(), SteamCrusherScreen::new);
        event.register(ModMenus.STEAM_FURNACE.get(), SteamFurnaceScreen::new);
        event.register(ModMenus.STEAM_ROLLER.get(), SteamRollerScreen::new);
        event.register(ModMenus.CRUCIBLE_MELTER.get(), CrucibleMelterScreen::new);
        event.register(ModMenus.ALLOY_MIXER.get(), AlloyMixerScreen::new);
        event.register(ModMenus.CASTING_STAMPER.get(), CastingStamperScreen::new);
        event.register(ModMenus.MAGMA_BOILER.get(), MagmaBoilerScreen::new);
        event.register(ModMenus.ITEM_FILTER.get(), ItemFilterScreen::new);
        event.register(ModMenus.FLUID_FILTER.get(), FluidFilterScreen::new);
        event.register(ModMenus.ORE_WASHER.get(), OreWasherScreen::new);
        event.register(ModMenus.STEAM_SAW.get(), SteamSawScreen::new);
        event.register(ModMenus.STEAM_PUMP.get(), SteamPumpScreen::new);
        event.register(ModMenus.HIGH_PRESSURE_BOILER.get(), HighPressureBoilerScreen::new);
        event.register(ModMenus.DISTILLATION_ALEMBIC.get(), DistillationAlembicScreen::new);
        event.register(ModMenus.QUENCHING_BATH.get(), QuenchingBathScreen::new);
        event.register(ModMenus.SUBTERRANEAN_BORE.get(), SubterraneanBoreScreen::new);
        event.register(ModMenus.MAGMA_CORE.get(), MagmaCoreScreen::new);
        event.register(ModMenus.GREAT_FORGE_PRESS.get(), GreatForgePressScreen::new);
        event.register(ModMenus.LARGE_BRONZE_VAULT.get(), LargeBronzeVaultScreen::new);
        event.register(ModMenus.METAL_CRATE.get(), MetalCrateScreen::new);
        event.register(ModMenus.STEAM_CRAFTER.get(), SteamCrafterScreen::new);
        event.register(ModMenus.FLUID_BOTTLER.get(), FluidBottlerScreen::new);
        event.register(ModMenus.STEAM_DOCK.get(), SteamDockScreen::new);
        event.register(ModMenus.STEAM_HARVESTER_DOCK.get(), SteamHarvesterDockScreen::new);
        event.register(ModMenus.STEAM_DRONE_PORT.get(), SteamDronePortScreen::new);
        event.register(ModMenus.STEAM_AUTOMATON.get(), SteamAutomatonScreen::new);
    }
}
