package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.render.AlloyMixerRenderer;
import com.kuronami.molta.machine.client.render.CastingStamperRenderer;
import com.kuronami.molta.machine.client.render.CopperBellowsRenderer;
import com.kuronami.molta.machine.client.render.CrucibleMelterRenderer;
import com.kuronami.molta.machine.client.render.GaugeDialRenderer;
import com.kuronami.molta.machine.client.render.HeavyBlastDoorRenderer;
import com.kuronami.molta.machine.client.render.MachinePlacementPreviewRenderer;
import com.kuronami.molta.machine.client.render.SteamBoilerRenderer;
import com.kuronami.molta.machine.client.render.SteamCrusherRenderer;
import com.kuronami.molta.machine.client.render.SteamFurnaceRenderer;
import com.kuronami.molta.machine.client.render.SteamRollerRenderer;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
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
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_BOILER.get(), SteamBoilerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_CRUSHER.get(), SteamCrusherRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_FURNACE.get(), SteamFurnaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_ROLLER.get(), SteamRollerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_BLAST_DOOR.get(), HeavyBlastDoorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COPPER_BELLOWS.get(), CopperBellowsRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.GAUGE_DIAL.get(), GaugeDialRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRUCIBLE_MELTER.get(), CrucibleMelterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ALLOY_MIXER.get(), AlloyMixerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CASTING_STAMPER.get(), CastingStamperRenderer::new);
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
    }
}
