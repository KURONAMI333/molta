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
import com.kuronami.molta.machine.client.render.SteamDigesterRenderer;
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
import com.kuronami.molta.registry.block.SteamDigesterBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.machine.client.render.SteamCrafterRenderer;
import com.kuronami.molta.machine.client.render.SteamBreakerRenderer;
import com.kuronami.molta.machine.client.render.SteamPlacerRenderer;
import com.kuronami.molta.machine.client.render.FluidBottlerRenderer;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.menu.ModMenus;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class MachineClient {

    @FunctionalInterface
    public interface EntityRendererRegistrar {
        <T extends Entity> void register(EntityType<? extends T> type, EntityRendererProvider<T> provider);
    }

    @FunctionalInterface
    public interface BlockEntityRendererRegistrar {
        <T extends BlockEntity> void register(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T> provider);
    }

    @FunctionalInterface
    public interface MenuScreenFactory<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> {
        U create(M menu, Inventory inventory, Component title);
    }

    @FunctionalInterface
    public interface MenuScreenRegistrar {
        <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                MenuType<? extends M> type, MenuScreenFactory<M, U> factory);
    }

    private MachineClient() {
    }

    public static void registerEntityRenderers(EntityRendererRegistrar registrar) {
        registrar.register(ModEntities.STEAM_BUGGY.get(), SteamBuggyRenderer::new);
        registrar.register(ModEntities.STEAM_AUTOMATON.get(), SteamAutomatonRenderer::new);
        registrar.register(ModEntities.SCAVENGER_BOT.get(), ScavengerBotRenderer::new);
        registrar.register(ModEntities.HARVESTER_BOT.get(), HarvesterBotRenderer::new);
        registrar.register(ModEntities.STEAM_DRONE.get(), SteamDroneRenderer::new);
    }

    public static void registerBlockEntityRenderers(BlockEntityRendererRegistrar registrar) {
        registrar.register(ModBlockEntities.STEAM_BOILER.get(), SteamBoilerRenderer::new);
        registrar.register(ModBlockEntities.STEAM_CRUSHER.get(), SteamCrusherRenderer::new);
        registrar.register(ModBlockEntities.STEAM_FURNACE.get(), SteamFurnaceRenderer::new);
        registrar.register(ModBlockEntities.STEAM_ROLLER.get(), SteamRollerRenderer::new);
        registrar.register(ModBlockEntities.HEAVY_BLAST_DOOR.get(), HeavyBlastDoorRenderer::new);
        registrar.register(ModBlockEntities.COPPER_BELLOWS.get(), CopperBellowsRenderer::new);
        registrar.register(ModBlockEntities.COPPER_PIPE_NOZZLE.get(), CopperPipeNozzleRenderer::new);
        registrar.register(ModBlockEntities.CRUCIBLE_MELTER.get(), CrucibleMelterRenderer::new);
        registrar.register(ModBlockEntities.ALLOY_MIXER.get(), AlloyMixerRenderer::new);
        registrar.register(ModBlockEntities.CASTING_STAMPER.get(), CastingStamperRenderer::new);
        registrar.register(ModBlockEntities.MAGMA_BOILER.get(), MagmaBoilerRenderer::new);
        registrar.register(ModBlockEntities.WASTE_HEAT_BOILER.get(), WasteHeatBoilerRenderer::new);
        registrar.register(ModBlockEntities.STEAM_CHARGING_STAND.get(), SteamChargingStandRenderer::new);
        registrar.register(ModBlockEntities.SIDE_PORT.get(), SidePortRenderer::new);
        registrar.register(ModBlockEntities.ORE_WASHER.get(), OreWasherRenderer::new);
        registrar.register(ModBlockEntities.STEAM_SAW.get(), SteamSawRenderer::new);
        registrar.register(ModBlockEntities.STEAM_PUMP.get(), SteamPumpRenderer::new);
        registrar.register(ModBlockEntities.STEAM_WHISTLE.get(), SteamWhistleRenderer::new);
        registrar.register(ModBlockEntities.DISTILLATION_ALEMBIC.get(), DistillationAlembicRenderer::new);
        registrar.register(ModBlockEntities.STEAM_DIGESTER.get(), SteamDigesterRenderer::new);
        registrar.register(ModBlockEntities.QUENCHING_BATH.get(), QuenchingBathRenderer::new);
        registrar.register(ModBlockEntities.COOLING_JACKET.get(), CoolingJacketRenderer::new);
        registrar.register(ModBlockEntities.SUBTERRANEAN_BORE.get(), SubterraneanBoreRenderer::new);
        registrar.register(ModBlockEntities.ANCHOR_CORE.get(), AnchorCoreRenderer::new);
        registrar.register(ModBlockEntities.SUBTERRANEAN_RELAY.get(), SubterraneanRelayRenderer::new);
        registrar.register(ModBlockEntities.GREAT_FORGE_PRESS.get(), GreatForgePressRenderer::new);
        registrar.register(ModBlockEntities.PRESSURE_DRUM.get(), PressureDrumRenderer::new);
        registrar.register(ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                HighPressureBoilerMonumentRenderer::new);
        registrar.register(ModBlockEntities.SAFETY_RELIEF_VALVE.get(), SafetyReliefValveRenderer::new);
        registrar.register(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), MagmaCoreRenderer::new);
        registrar.register(ModBlockEntities.LARGE_BRONZE_TANK.get(),
                com.kuronami.molta.machine.client.render.LargeBronzeTankRenderer::new);
        registrar.register(ModBlockEntities.LARGE_BRONZE_VAULT.get(),
                com.kuronami.molta.machine.client.render.LargeBronzeVaultRenderer::new);
        registrar.register(ModBlockEntities.MOLTEN_TROUGH.get(), MoltenTroughRenderer::new);
        registrar.register(ModBlockEntities.MOLTEN_SPOUT.get(), MoltenSpoutRenderer::new);
        registrar.register(ModBlockEntities.STEAM_CRAFTER.get(), SteamCrafterRenderer::new);
        registrar.register(ModBlockEntities.STEAM_BREAKER.get(), SteamBreakerRenderer::new);
        registrar.register(ModBlockEntities.STEAM_PLACER.get(), SteamPlacerRenderer::new);
        registrar.register(ModBlockEntities.FLUID_BOTTLER.get(), FluidBottlerRenderer::new);
        registrar.register(ModBlockEntities.FLUID_PIPE.get(), FluidPipeRenderer::new);
        registrar.register(ModBlockEntities.BRONZE_FLUID_PIPE.get(), FluidPipeRenderer::new);
        registrar.register(ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get(), FluidPipeRenderer::new);
        registrar.register(ModBlockEntities.STEAM_SCAVENGER_DOCK.get(),
                com.kuronami.molta.machine.client.render.SteamScavengerDockRenderer::new);
        registrar.register(ModBlockEntities.STEAM_HARVESTER_DOCK.get(),
                com.kuronami.molta.machine.client.render.SteamHarvesterDockRenderer::new);
        registrar.register(ModBlockEntities.STEAM_DRONE_PORT.get(),
                com.kuronami.molta.machine.client.render.SteamDronePortRenderer::new);
        registrar.register(ModBlockEntities.METAL_CRATE.get(), MetalCrateRenderer::new);
    }

    public static void registerPlacementPreviews() {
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
        MachinePlacementPreviewRenderer.register(ModItems.STEAM_DIGESTER.get(), ModBlocks.STEAM_DIGESTER.get(),
                SteamDigesterBlock.FOOTPRINT);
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

    public static void registerMenuScreens(MenuScreenRegistrar registrar) {
        registrar.register(ModMenus.STEAM_BOILER.get(), SteamBoilerScreen::new);
        registrar.register(ModMenus.STEAM_CRUSHER.get(), SteamCrusherScreen::new);
        registrar.register(ModMenus.STEAM_FURNACE.get(), SteamFurnaceScreen::new);
        registrar.register(ModMenus.STEAM_ROLLER.get(), SteamRollerScreen::new);
        registrar.register(ModMenus.CRUCIBLE_MELTER.get(), CrucibleMelterScreen::new);
        registrar.register(ModMenus.ALLOY_MIXER.get(), AlloyMixerScreen::new);
        registrar.register(ModMenus.CASTING_STAMPER.get(), CastingStamperScreen::new);
        registrar.register(ModMenus.MAGMA_BOILER.get(), MagmaBoilerScreen::new);
        registrar.register(ModMenus.ITEM_FILTER.get(), ItemFilterScreen::new);
        registrar.register(ModMenus.FLUID_FILTER.get(), FluidFilterScreen::new);
        registrar.register(ModMenus.ORE_WASHER.get(), OreWasherScreen::new);
        registrar.register(ModMenus.STEAM_SAW.get(), SteamSawScreen::new);
        registrar.register(ModMenus.STEAM_PUMP.get(), SteamPumpScreen::new);
        registrar.register(ModMenus.HIGH_PRESSURE_BOILER.get(), HighPressureBoilerScreen::new);
        registrar.register(ModMenus.DISTILLATION_ALEMBIC.get(), DistillationAlembicScreen::new);
        registrar.register(ModMenus.STEAM_DIGESTER.get(), SteamDigesterScreen::new);
        registrar.register(ModMenus.QUENCHING_BATH.get(), QuenchingBathScreen::new);
        registrar.register(ModMenus.SUBTERRANEAN_BORE.get(), SubterraneanBoreScreen::new);
        registrar.register(ModMenus.MAGMA_CORE.get(), MagmaCoreScreen::new);
        registrar.register(ModMenus.GREAT_FORGE_PRESS.get(), GreatForgePressScreen::new);
        registrar.register(ModMenus.LARGE_BRONZE_VAULT.get(), LargeBronzeVaultScreen::new);
        registrar.register(ModMenus.METAL_CRATE.get(), MetalCrateScreen::new);
        registrar.register(ModMenus.STEAM_CRAFTER.get(), SteamCrafterScreen::new);
        registrar.register(ModMenus.FLUID_BOTTLER.get(), FluidBottlerScreen::new);
        registrar.register(ModMenus.STEAM_DOCK.get(), SteamDockScreen::new);
        registrar.register(ModMenus.STEAM_HARVESTER_DOCK.get(), SteamHarvesterDockScreen::new);
        registrar.register(ModMenus.STEAM_DRONE_PORT.get(), SteamDronePortScreen::new);
        registrar.register(ModMenus.STEAM_AUTOMATON.get(), SteamAutomatonScreen::new);
    }
}
