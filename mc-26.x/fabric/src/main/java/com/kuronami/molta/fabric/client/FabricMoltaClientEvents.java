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
import com.kuronami.molta.recipe.MoltaClientRecipeCache;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Central Fabric client registration and event wiring: fluid render models,
 * entity/block-entity renderers, menu screens, particles, HUD, keybindings,
 * tooltips, reload listeners, recipe sync, world render stages and client
 * tick hooks.
 */
public final class FabricMoltaClientEvents {

    private static boolean wasUseKeyDown;
    private static ClientLevel lastClientLevel;

    private FabricMoltaClientEvents() {
    }

    public static void registerAll() {
        MoltaFabricClientRegistration.register();
        registerKeyMappings();
        registerReloadListeners();
        registerRecipeSync();
        registerClientEvents();
    }

    private static void registerKeyMappings() {
        GearClientKeys.registerKeys(KeyMappingHelper::registerKeyMapping);
    }

    private static void registerReloadListeners() {
        PreparableReloadListener delegate = MachineClientSockets.reloadListener();
        Identifier id = Identifier.fromNamespaceAndPath(Molta.MODID, "machine_sockets");
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new IdentifiableResourceReloadListener() {
                    @Override
                    public Identifier getFabricId() {
                        return id;
                    }

                    @Override
                    public CompletableFuture<Void> reload(PreparableReloadListener.SharedState state,
                            Executor backgroundExecutor, PreparableReloadListener.PreparationBarrier barrier,
                            Executor gameExecutor) {
                        return delegate.reload(state, backgroundExecutor, barrier, gameExecutor);
                    }
                });
    }

    private static void registerRecipeSync() {
        ClientRecipeSynchronizedEvent.EVENT.register(
                (minecraft, synced) -> MoltaClientRecipeCache.update(synced.recipes()));
    }

    private static void registerClientEvents() {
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
            boolean useDown = com.kuronami.molta.client.MoltaClientCompat.currentScreen() == null && minecraft.options.keyUse.isDown();
            if (useDown && !wasUseKeyDown && minecraft.player != null
                    && (minecraft.hitResult == null
                            || minecraft.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.MISS)) {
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
            MoltaClientRecipeCache.clear();
        });
    }
}
