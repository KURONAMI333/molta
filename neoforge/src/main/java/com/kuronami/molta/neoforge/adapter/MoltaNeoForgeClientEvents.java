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
import com.kuronami.molta.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Central NeoForge client event wiring for renderers, screens, particles,
 * HUD layers, key mappings, models, fluid visuals and per-frame hooks.
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MoltaNeoForgeClientEvents {

    private MoltaNeoForgeClientEvents() {
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, DwarvenGogglesHud.LAYER_ID,
                (graphics, delta) -> DwarvenGogglesHud.render(graphics));
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        GearClientKeys.registerKeys(event::register);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        MachineClient.registerEntityRenderers(event::registerEntityRenderer);
        MachineClient.registerBlockEntityRenderers(event::registerBlockEntityRenderer);
        TankClient.registerRenderers(event::registerBlockEntityRenderer);
        MachineClient.registerPlacementPreviews();
    }

    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        MachineClient.registerMenuScreens(new MachineClient.MenuScreenRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MenuType<? extends M> type, MachineClient.MenuScreenFactory<M, U> factory) {
                event.register(type, factory::create);
            }
        });
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        ModParticleProviders.registerProviders(new ModParticleProviders.SpriteSetRegistrar() {
            @Override
            public <T extends ParticleOptions> void register(
                    ParticleType<T> type, ModParticleProviders.SpriteParticleFactory<T> factory) {
                event.registerSpriteSet(type, factory::create);
            }
        });
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(MachineClientSockets.reloadListener());
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        NeoFluidRegistrar.registerClientExtensions(event);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : ModBlocks.FORGED_GLASS.get().getStateDefinition().getPossibleStates()) {
            ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
            event.getModels().computeIfPresent(key, (location, model) -> new NeoForgedGlassBakedModel(model));
        }
    }

    @EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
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
        }

        @SubscribeEvent
        public static void onDimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
            PneumaticTubeClientTracker.onDimensionChanged();
        }

        @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                var cameraPos = event.getCamera().getPosition();
                var poseStack = event.getPoseStack();
                GrappleChainClientRenderer.onRenderAfterEntities(poseStack, cameraPos, partialTick);
                PneumaticTubeClientTracker.onRenderAfterEntities(poseStack, cameraPos, partialTick);
            } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                var cameraPos = event.getCamera().getPosition();
                var poseStack = event.getPoseStack();
                SonarHighlightClient.onRenderAfterTranslucent(poseStack, cameraPos);
                MachineClientSockets.renderPlacementPreview(poseStack,
                        Minecraft.getInstance().renderBuffers().bufferSource(), cameraPos);
            }
        }

        @SubscribeEvent
        public static void onRenderHighlight(RenderHighlightEvent.Block event) {
            if (MultiblockOutlineClient.onRenderBlockHighlight(
                    event.getTarget().getBlockPos(),
                    event.getCamera().getPosition(),
                    event.getPoseStack(),
                    event.getMultiBufferSource())) {
                event.setCanceled(true);
            }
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
    }
}
