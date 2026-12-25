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
import com.kuronami.molta.machine.client.render.FluidBottlerRenderer;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.menu.ModMenus;
import com.kuronami.molta.registry.bridge.MoltaReg;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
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
    public interface EntityRendererRegRegistrar {
        <T extends Entity> void register(MoltaReg<EntityType<T>> type, EntityRendererProvider<T> provider);
    }

    @FunctionalInterface
    public interface BlockEntityRendererRegistrar {
        <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider);
    }

    @FunctionalInterface
    public interface BlockEntityRendererRegRegistrar {
        <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                MoltaReg<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider);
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

    @FunctionalInterface
    public interface MenuScreenRegRegistrar {
        <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                MoltaReg<MenuType<M>> type, MenuScreenFactory<M, U> factory);
    }

    private MachineClient() {
    }

    public static void registerEntityRenderers(EntityRendererRegistrar registrar) {
        registerEntityRendererRegs(new EntityRendererRegRegistrar() {
            @Override
            public <T extends Entity> void register(MoltaReg<EntityType<T>> type,
                    EntityRendererProvider<T> provider) {
                registrar.register(type.get(), provider);
            }
        });
    }

    public static void registerEntityRendererRegs(EntityRendererRegRegistrar registrar) {
        registrar.register(ModEntities.STEAM_BUGGY, SteamBuggyRenderer::new);
        registrar.register(ModEntities.STEAM_AUTOMATON, SteamAutomatonRenderer::new);
        registrar.register(ModEntities.SCAVENGER_BOT, ScavengerBotRenderer::new);
        registrar.register(ModEntities.HARVESTER_BOT, HarvesterBotRenderer::new);
        registrar.register(ModEntities.STEAM_DRONE, SteamDroneRenderer::new);
    }

    public static void registerBlockEntityRenderers(BlockEntityRendererRegistrar registrar) {
        registerBlockEntityRendererRegs(new BlockEntityRendererRegRegistrar() {
            @Override
            public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                    MoltaReg<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
                registrar.register(type.get(), provider);
            }
        });
    }

    public static void registerBlockEntityRendererRegs(BlockEntityRendererRegRegistrar registrar) {
        registrar.register(ModBlockEntities.STEAM_BOILER, SteamBoilerRenderer::new);
        registrar.register(ModBlockEntities.STEAM_CRUSHER, SteamCrusherRenderer::new);
        registrar.register(ModBlockEntities.STEAM_FURNACE, SteamFurnaceRenderer::new);
        registrar.register(ModBlockEntities.STEAM_ROLLER, SteamRollerRenderer::new);
        registrar.register(ModBlockEntities.HEAVY_BLAST_DOOR, HeavyBlastDoorRenderer::new);
        registrar.register(ModBlockEntities.COPPER_BELLOWS, CopperBellowsRenderer::new);
        registrar.register(ModBlockEntities.COPPER_PIPE_NOZZLE, CopperPipeNozzleRenderer::new);
        registrar.register(ModBlockEntities.CRUCIBLE_MELTER, CrucibleMelterRenderer::new);
        registrar.register(ModBlockEntities.ALLOY_MIXER, AlloyMixerRenderer::new);
        registrar.register(ModBlockEntities.CASTING_STAMPER, CastingStamperRenderer::new);
        registrar.register(ModBlockEntities.MAGMA_BOILER, MagmaBoilerRenderer::new);
        registrar.register(ModBlockEntities.WASTE_HEAT_BOILER, WasteHeatBoilerRenderer::new);
        registrar.register(ModBlockEntities.STEAM_CHARGING_STAND, SteamChargingStandRenderer::new);
        registrar.register(ModBlockEntities.SIDE_PORT, SidePortRenderer::new);
        registrar.register(ModBlockEntities.ORE_WASHER, OreWasherRenderer::new);
        registrar.register(ModBlockEntities.STEAM_SAW, SteamSawRenderer::new);
        registrar.register(ModBlockEntities.STEAM_PUMP, SteamPumpRenderer::new);
        registrar.register(ModBlockEntities.STEAM_WHISTLE, SteamWhistleRenderer::new);
        registrar.register(ModBlockEntities.DISTILLATION_ALEMBIC, DistillationAlembicRenderer::new);
        registrar.register(ModBlockEntities.STEAM_DIGESTER, SteamDigesterRenderer::new);
        registrar.register(ModBlockEntities.QUENCHING_BATH, QuenchingBathRenderer::new);
        registrar.register(ModBlockEntities.COOLING_JACKET, CoolingJacketRenderer::new);
        registrar.register(ModBlockEntities.SUBTERRANEAN_BORE, SubterraneanBoreRenderer::new);
        registrar.register(ModBlockEntities.ANCHOR_CORE, AnchorCoreRenderer::new);
        registrar.register(ModBlockEntities.SUBTERRANEAN_RELAY, SubterraneanRelayRenderer::new);
        registrar.register(ModBlockEntities.GREAT_FORGE_PRESS, GreatForgePressRenderer::new);
        registrar.register(ModBlockEntities.PRESSURE_DRUM, PressureDrumRenderer::new);
        registrar.register(ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER,
                HighPressureBoilerMonumentRenderer::new);
        registrar.register(ModBlockEntities.SAFETY_RELIEF_VALVE, SafetyReliefValveRenderer::new);
        registrar.register(ModBlockEntities.MAGMA_CORE_CONTROLLER, MagmaCoreRenderer::new);
        registrar.register(ModBlockEntities.LARGE_BRONZE_TANK,
                com.kuronami.molta.machine.client.render.LargeBronzeTankRenderer::new);
        registrar.register(ModBlockEntities.LARGE_BRONZE_VAULT,
                com.kuronami.molta.machine.client.render.LargeBronzeVaultRenderer::new);
        registrar.register(ModBlockEntities.MOLTEN_TROUGH, MoltenTroughRenderer::new);
        registrar.register(ModBlockEntities.MOLTEN_SPOUT, MoltenSpoutRenderer::new);
        registrar.register(ModBlockEntities.STEAM_CRAFTER, SteamCrafterRenderer::new);
        registrar.register(ModBlockEntities.STEAM_BREAKER, SteamBreakerRenderer::new);
        registrar.register(ModBlockEntities.STEAM_PLACER,
                com.kuronami.molta.machine.client.render.SteamPlacerRenderer::new);
        registrar.register(ModBlockEntities.FLUID_BOTTLER, FluidBottlerRenderer::new);
        registrar.register(ModBlockEntities.FLUID_PIPE, FluidPipeRenderer::new);
        registrar.register(ModBlockEntities.BRONZE_FLUID_PIPE, FluidPipeRenderer::new);
        registrar.register(ModBlockEntities.CINDER_GOLD_FLUID_PIPE, FluidPipeRenderer::new);
        registrar.register(ModBlockEntities.STEAM_SCAVENGER_DOCK,
                com.kuronami.molta.machine.client.render.SteamScavengerDockRenderer::new);
        registrar.register(ModBlockEntities.STEAM_HARVESTER_DOCK,
                com.kuronami.molta.machine.client.render.SteamHarvesterDockRenderer::new);
        registrar.register(ModBlockEntities.STEAM_DRONE_PORT,
                com.kuronami.molta.machine.client.render.SteamDronePortRenderer::new);
        registrar.register(ModBlockEntities.METAL_CRATE, MetalCrateRenderer::new);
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
        registerMenuScreenRegs(new MenuScreenRegRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MoltaReg<MenuType<M>> type, MenuScreenFactory<M, U> factory) {
                registrar.register(type.get(), factory);
            }
        });
    }

    public static void registerMenuScreenRegs(MenuScreenRegRegistrar registrar) {
        registrar.register(ModMenus.STEAM_BOILER, SteamBoilerScreen::new);
        registrar.register(ModMenus.STEAM_CRUSHER, SteamCrusherScreen::new);
        registrar.register(ModMenus.STEAM_FURNACE, SteamFurnaceScreen::new);
        registrar.register(ModMenus.STEAM_ROLLER, SteamRollerScreen::new);
        registrar.register(ModMenus.CRUCIBLE_MELTER, CrucibleMelterScreen::new);
        registrar.register(ModMenus.ALLOY_MIXER, AlloyMixerScreen::new);
        registrar.register(ModMenus.CASTING_STAMPER, CastingStamperScreen::new);
        registrar.register(ModMenus.MAGMA_BOILER, MagmaBoilerScreen::new);
        registrar.register(ModMenus.ITEM_FILTER, ItemFilterScreen::new);
        registrar.register(ModMenus.FLUID_FILTER, FluidFilterScreen::new);
        registrar.register(ModMenus.ORE_WASHER, OreWasherScreen::new);
        registrar.register(ModMenus.STEAM_SAW, SteamSawScreen::new);
        registrar.register(ModMenus.STEAM_PUMP, SteamPumpScreen::new);
        registrar.register(ModMenus.HIGH_PRESSURE_BOILER, HighPressureBoilerScreen::new);
        registrar.register(ModMenus.DISTILLATION_ALEMBIC, DistillationAlembicScreen::new);
        registrar.register(ModMenus.STEAM_DIGESTER, SteamDigesterScreen::new);
        registrar.register(ModMenus.QUENCHING_BATH, QuenchingBathScreen::new);
        registrar.register(ModMenus.SUBTERRANEAN_BORE, SubterraneanBoreScreen::new);
        registrar.register(ModMenus.MAGMA_CORE, MagmaCoreScreen::new);
        registrar.register(ModMenus.GREAT_FORGE_PRESS, GreatForgePressScreen::new);
        registrar.register(ModMenus.LARGE_BRONZE_VAULT, LargeBronzeVaultScreen::new);
        registrar.register(ModMenus.METAL_CRATE, MetalCrateScreen::new);
        registrar.register(ModMenus.STEAM_CRAFTER, SteamCrafterScreen::new);
        registrar.register(ModMenus.FLUID_BOTTLER, FluidBottlerScreen::new);
        registrar.register(ModMenus.STEAM_DOCK, SteamDockScreen::new);
        registrar.register(ModMenus.STEAM_HARVESTER_DOCK, SteamHarvesterDockScreen::new);
        registrar.register(ModMenus.STEAM_DRONE_PORT, SteamDronePortScreen::new);
        registrar.register(ModMenus.STEAM_AUTOMATON, SteamAutomatonScreen::new);
    }
}
