package com.kuronami.molta.forge.adapter;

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
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Central Forge 1.20.1 client event wiring for renderers, screens, particles,
 * HUD overlays, key mappings, models, fluid visuals and per-frame hooks.
 */
@Mod.EventBusSubscriber(modid = Molta.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MoltaForgeClientEvents {

    private MoltaForgeClientEvents() {
    }

    @SubscribeEvent
    public static void registerGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), DwarvenGogglesHud.LAYER_ID.getPath(),
                (gui, graphics, partialTick, screenWidth, screenHeight) -> DwarvenGogglesHud.render(graphics));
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
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MachineClient.registerMenuScreens(new MachineClient.MenuScreenRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MenuType<? extends M> type, MachineClient.MenuScreenFactory<M, U> factory) {
                MenuScreens.register(type, factory::create);
            }
        }));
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
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : ModBlocks.FORGED_GLASS.get().getStateDefinition().getPossibleStates()) {
            ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
            event.getModels().computeIfPresent(key, (location, model) -> new ForgeForgedGlassBakedModel(model));
        }
    }

    @Mod.EventBusSubscriber(modid = Molta.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class GameBus {

        private GameBus() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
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
                float partialTick = event.getPartialTick();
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
