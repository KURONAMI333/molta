package com.kuronami.molta.fabric.client;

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
import com.kuronami.molta.event.ForgeTemperEvents;
import com.kuronami.molta.fabric.adapter.FabricFluidRegistrar;
import com.kuronami.molta.machine.client.render.MachineClientSockets;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Central Fabric client registration and event wiring: fluid render handlers,
 * cutout/cutout_mipped block render layers (all 22 models across 8 blocks),
 * entity/block-entity renderers, menu screens, particles, HUD, keybindings,
 * tooltips, reload listeners, world render stages and client tick hooks.
 */
public final class FabricMoltaClientEvents {

    private static boolean wasUseKeyDown;
    private static ClientLevel lastClientLevel;

    private FabricMoltaClientEvents() {
    }

    public static void registerAll() {
        registerFluidRenderers();
        registerBlockRenderLayers();
        registerRenderers();
        registerMenuScreens();
        registerParticles();
        registerKeyMappings();
        registerReloadListeners();
        registerClientEvents();
    }

    private static void registerFluidRenderers() {
        for (MoltaFluidDef def : FabricFluidRegistrar.registeredDefs()) {
            FluidRenderHandlerRegistry.INSTANCE.register(
                    def.source().get(),
                    def.flowing().get(),
                    new SimpleFluidRenderHandler(def.stillTex(), def.flowTex(), def.tintArgb()));
            if (def.category() == MoltaFluidDef.Category.DISTILLED) {
                BlockRenderLayerMap.INSTANCE.putFluids(
                        RenderType.translucent(), def.source().get(), def.flowing().get());
            }
        }
    }

    /**
     * Registers all 8 blocks covering all 22 generated models that carry
     * NeoForge's {@code "render_type"} key (7 {@code cutout}, 15
     * {@code cutout_mipped}).
     */
    private static void registerBlockRenderLayers() {
        // cutout (9 models: cast_iron_grate, cast_iron_tank x5, forged_glass, steam_lantern x2)
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CAST_IRON_GRATE.get(), RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CAST_IRON_TANK.get(), RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FORGED_GLASS.get(), RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.STEAM_LANTERN.get(), RenderType.cutout());

        // cutout_mipped (15 models: 5 windowed pipes x 3 axes)
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BRONZE_FLUID_PIPE.get(), RenderType.cutoutMipped());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BRONZE_ITEM_PIPE.get(), RenderType.cutoutMipped());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CAST_IRON_FLUID_PIPE.get(), RenderType.cutoutMipped());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CAST_IRON_ITEM_PIPE.get(), RenderType.cutoutMipped());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CINDER_GOLD_FLUID_PIPE.get(), RenderType.cutoutMipped());
    }

    private static void registerRenderers() {
        MachineClient.registerEntityRenderers(EntityRendererRegistry::register);
        MachineClient.registerBlockEntityRenderers(BlockEntityRenderers::register);
        TankClient.registerRenderers(BlockEntityRenderers::register);
        MachineClient.registerPlacementPreviews();
    }

    private static void registerMenuScreens() {
        MachineClient.registerMenuScreens(new MachineClient.MenuScreenRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MenuType<? extends M> type, MachineClient.MenuScreenFactory<M, U> factory) {
                MenuScreens.register(type, factory::create);
            }
        });
    }

    private static void registerParticles() {
        ModParticleProviders.registerProviders(new ModParticleProviders.SpriteSetRegistrar() {
            @Override
            public <T extends ParticleOptions> void register(
                    ParticleType<T> type, ModParticleProviders.SpriteParticleFactory<T> factory) {
                ParticleFactoryRegistry.getInstance().register(type, factory::create);
            }
        });
    }

    private static void registerKeyMappings() {
        GearClientKeys.registerKeys(KeyBindingHelper::registerKeyBinding);
    }

    private static void registerReloadListeners() {
        PreparableReloadListener delegate = MachineClientSockets.reloadListener();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Molta.MODID, "machine_sockets");
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new IdentifiableResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return id;
                    }

                    @Override
                    public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                            ProfilerFiller prepareProfiler, ProfilerFiller applyProfiler,
                            Executor backgroundExecutor, Executor gameExecutor) {
                        return delegate.reload(barrier, manager, prepareProfiler, applyProfiler,
                                backgroundExecutor, gameExecutor);
                    }
                });
    }

    private static void registerClientEvents() {
        HudRenderCallback.EVENT.register((graphics, deltaTracker) -> DwarvenGogglesHud.render(graphics));

        ItemTooltipCallback.EVENT.register((stack, tooltipContext, tooltipType, lines) -> {
            ForgeTemperEvents.onTooltip(stack, lines);
            StoredContentsTooltip.onItemTooltip(stack, lines);
        });

        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            if (minecraft.level != lastClientLevel) {
                if (lastClientLevel != null) {
                    PneumaticTubeClientTracker.onDimensionChanged();
                }
                lastClientLevel = minecraft.level;
            }

            DwarvenGogglesHud.tickRequest();
            GearClient.onClientTick();
            MoltaCameraShakeClient.onClientTick();

            // Bare-handed right-click into air edge detection (replaces NeoForge RightClickEmpty).
            boolean useDown = minecraft.screen == null && minecraft.options.keyUse.isDown();
            if (useDown && !wasUseKeyDown && minecraft.player != null
                    && (minecraft.hitResult == null || minecraft.hitResult.getType() == HitResult.Type.MISS)) {
                GearClient.onRightClickEmpty(
                        minecraft.player, InteractionHand.MAIN_HAND, minecraft.player.getMainHandItem());
            }
            wasUseKeyDown = useDown;
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            wasUseKeyDown = false;
            lastClientLevel = null;
            GrappleChainClientRenderer.onLoggingOut();
            MoltaCameraShakeClient.onLoggingOut();
            PneumaticTubeClientTracker.onLoggingOut();
            MachineClientSockets.onLoggingOut();
        });

        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            float partialTick = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
            var cameraPos = ctx.camera().getPosition();
            var poseStack = ctx.matrixStack();
            if (poseStack != null) {
                GrappleChainClientRenderer.onRenderAfterEntities(poseStack, cameraPos, partialTick);
                PneumaticTubeClientTracker.onRenderAfterEntities(poseStack, cameraPos, partialTick);
            }
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
            var cameraPos = ctx.camera().getPosition();
            var poseStack = ctx.matrixStack();
            if (poseStack != null) {
                SonarHighlightClient.onRenderAfterTranslucent(poseStack, cameraPos);
                MachineClientSockets.renderPlacementPreview(poseStack,
                        Minecraft.getInstance().renderBuffers().bufferSource(), cameraPos);
            }
        });

        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, hitResult) -> {
            if (hitResult instanceof BlockHitResult blockHit && ctx.matrixStack() != null) {
                var consumers = ctx.consumers() != null
                        ? ctx.consumers()
                        : Minecraft.getInstance().renderBuffers().bufferSource();
                if (MultiblockOutlineClient.onRenderBlockHighlight(
                        blockHit.getBlockPos(),
                        ctx.camera().getPosition(),
                        ctx.matrixStack(),
                        consumers)) {
                    return false;
                }
            }
            return true;
        });
    }
}
