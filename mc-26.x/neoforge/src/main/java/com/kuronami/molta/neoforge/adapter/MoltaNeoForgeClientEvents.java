package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.DwarvenGogglesHud;
import com.kuronami.molta.client.GearClient;
import com.kuronami.molta.client.GearClientKeys;
import com.kuronami.molta.client.GrappleChainClientRenderer;
import com.kuronami.molta.client.MachineClient;
import com.kuronami.molta.client.MoltaCameraShakeClient;
import com.kuronami.molta.client.MultiblockOutlineClient;
import com.kuronami.molta.client.PneumaticTubeClientTracker;
import com.kuronami.molta.client.SonarHighlightClient;
import com.kuronami.molta.client.StoredContentsTooltip;
import com.kuronami.molta.client.TankClient;
import com.kuronami.molta.client.particle.ModParticleProviders;
import com.kuronami.molta.machine.client.render.MachineClientSockets;
import com.kuronami.molta.recipe.MoltaClientRecipeCache;
import com.kuronami.molta.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.CustomBlockOutlineRenderer;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Central NeoForge client event wiring for renderers, screens, particles,
 * HUD layers, key mappings, models, fluid visuals and per-frame hooks.
 */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class MoltaNeoForgeClientEvents {

    private MoltaNeoForgeClientEvents() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        GearClientKeys.registerKeys(event::register);
    }

    @SubscribeEvent
    public static void registerReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(Molta.MODID, "machine_sockets"),
                MachineClientSockets.reloadListener());
    }

    @SubscribeEvent
    public static void registerFluidModels(RegisterFluidModelsEvent event) {
        NeoFluidClientModels.registerFluidModels(event);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Material.Baked center = MoltaNeoForgeBaking.bakedMaterial(event, "block/forged_glass_center");
        Material.Baked edge = MoltaNeoForgeBaking.bakedMaterial(event, "block/forged_glass_edge");
        var models = event.getBakingResult().blockStateModels();
        for (BlockState state : ModBlocks.FORGED_GLASS.get().getStateDefinition().getPossibleStates()) {
            models.computeIfPresent(state,
                    (location, model) -> new NeoForgedGlassBakedModel(model, center, edge));
        }
    }

    @SubscribeEvent
    public static void onRecipesReceived(RecipesReceivedEvent event) {
        MoltaClientRecipeCache.update(event.getRecipeMap().values());
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 cameraPos = MoltaNeoForgeRenderHooks.cameraPosition(minecraft);
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        GrappleChainClientRenderer.onRenderAfterEntities(poseStack, collector, cameraPos, partialTick);
        PneumaticTubeClientTracker.onRenderAfterEntities(poseStack, collector, cameraPos, partialTick);
        SonarHighlightClient.onRenderAfterTranslucent(poseStack, collector, cameraPos);
        MachineClientSockets.renderPlacementPreview(poseStack, collector, cameraPos);
    }

    @SubscribeEvent
    public static void onExtractBlockOutline(ExtractBlockOutlineRenderStateEvent event) {
        MoltaNeoForgeRenderHooks.registerOutline(event, event.getCamera().position());
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        MoltaCameraShakeClient.CameraAngles adjusted = MoltaCameraShakeClient.computeCameraAngles(
                (float) event.getPartialTick(), event.getPitch(), event.getYaw(), event.getRoll());
        if (adjusted != null) {
            event.setPitch(adjusted.pitch());
            event.setYaw(adjusted.yaw());
            event.setRoll(adjusted.roll());
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        StoredContentsTooltip.onItemTooltip(event.getItemStack(), event.getToolTip());
    }

    @EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
    public static final class GameBus {

        private GameBus() {
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            DwarvenGogglesHud.tickRequest();
            GearClient.onClientTick();
            MoltaCameraShakeClient.onClientTick();
        }

        @SubscribeEvent
        public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
            GearClient.onRightClickEmpty(event.getEntity(), event.getHand(), event.getItemStack());
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            GrappleChainClientRenderer.onLoggingOut();
            MoltaCameraShakeClient.onLoggingOut();
            PneumaticTubeClientTracker.onLoggingOut();
            MachineClientSockets.onLoggingOut();
            MoltaClientRecipeCache.clear();
        }

        @SubscribeEvent
        public static void onDimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
            PneumaticTubeClientTracker.onDimensionChanged();
        }
    }
}
