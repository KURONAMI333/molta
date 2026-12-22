package com.kuronami.molta.fabric.client;

import com.kuronami.molta.client.DwarvenGogglesHud;
import com.kuronami.molta.client.GrappleChainClientRenderer;
import com.kuronami.molta.client.MachineClient;
import com.kuronami.molta.client.MultiblockOutlineClient;
import com.kuronami.molta.client.PneumaticTubeClientTracker;
import com.kuronami.molta.client.SonarHighlightClient;
import com.kuronami.molta.client.TankClient;
import com.kuronami.molta.client.particle.ModParticleProviders;
import com.kuronami.molta.fabric.adapter.FabricFluidRegistrar;
import com.kuronami.molta.machine.client.render.MachineClientSockets;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;

/** 26.4 Fabric client registrations: client renderers live in Minecraft's client registries. */
public final class MoltaFabricClientRegistration {

    private MoltaFabricClientRegistration() {
    }

    public static void register() {
        registerFluidRenderers();
        registerRenderers();
        registerMenuScreens();
        registerParticles();
        registerHud();
        registerLevelEvents();
    }

    private static void registerFluidRenderers() {
        for (MoltaFluidDef def : FabricFluidRegistrar.registeredDefs()) {
            Material still = new Material(def.stillTex());
            Material flowing = new Material(def.flowTex());
            if (def.category() == MoltaFluidDef.Category.DISTILLED) {
                still = still.withForceTranslucent(true);
                flowing = flowing.withForceTranslucent(true);
            }
            FluidModel.Unbaked model = new FluidModel.Unbaked(
                    still, flowing, null, BlockTintSources.constant(def.tintArgb()));
            FluidRenderingRegistry.register(def.source().get(), model);
            FluidRenderingRegistry.register(def.flowing().get(), model);
        }
    }

    private static void registerRenderers() {
        MachineClient.registerEntityRenderers(new MachineClient.EntityRendererRegistrar() {
            @Override
            public <T extends Entity> void register(EntityType<? extends T> type,
                    EntityRendererProvider<T> provider) {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                        ResourceKey.create(ClientRegistries.ENTITY_RENDERER, id), provider);
            }
        });
        MachineClient.BlockEntityRendererRegistrar berRegistrar =
                new MachineClient.BlockEntityRendererRegistrar() {
                    @Override
                    public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
                        Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
                        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                                ResourceKey.create(ClientRegistries.BLOCK_ENTITY_RENDERER, id), provider);
                    }
                };
        MachineClient.registerBlockEntityRenderers(berRegistrar);
        TankClient.registerRenderers(berRegistrar);
        MachineClient.registerPlacementPreviews();
    }

    private static void registerMenuScreens() {
        MachineClient.registerMenuScreens(new MachineClient.MenuScreenRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MenuType<? extends M> type, MachineClient.MenuScreenFactory<M, U> factory) {
                Identifier id = BuiltInRegistries.MENU.getKey(type);
                Registry.register(BuiltInClientRegistries.MENU_SCREEN,
                        ResourceKey.create(ClientRegistries.MENU_SCREEN, id),
                        new MenuScreens.ScreenConstructor<M, U>() {
                            @Override
                            public U create(M menu, net.minecraft.world.entity.player.Inventory inventory,
                                    net.minecraft.network.chat.Component title) {
                                return factory.create(menu, inventory, title);
                            }
                        });
            }
        });
    }

    private static void registerParticles() {
        ModParticleProviders.registerProviders(new ModParticleProviders.SpriteSetRegistrar() {
            @Override
            public <T extends ParticleOptions> void register(
                    Holder<? extends ParticleType<T>> type, ModParticleProviders.SpriteParticleFactory<T> factory) {
                ParticleProviderRegistry.getInstance().register(type.value(),
                        (FabricSpriteSet sprites) -> factory.create(sprites));
            }
        });
    }

    private static void registerHud() {
        HudElementRegistry.addLast(DwarvenGogglesHud.LAYER_ID,
                graphics -> DwarvenGogglesHud.render(graphics));
    }

    private static void registerLevelEvents() {
        LevelRenderEvents.COLLECT_SUBMITS.register(MoltaFabricClientRegistration::collectSubmits);
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(MoltaFabricClientRegistration::beforeBlockOutline);
    }

    private static void collectSubmits(
            net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        PoseStack poseStack = ctx.poseStack();
        SubmitNodeCollector collector = ctx.submitNodeCollector();
        if (poseStack == null || collector == null) {
            return;
        }
        Vec3 cameraPos = minecraft.gameRenderer.mainCamera().position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        GrappleChainClientRenderer.onRenderAfterEntities(poseStack, collector, cameraPos, partialTick);
        PneumaticTubeClientTracker.onRenderAfterEntities(poseStack, collector, cameraPos, partialTick);
        SonarHighlightClient.onRenderAfterTranslucent(poseStack, collector, cameraPos);
        MachineClientSockets.renderPlacementPreview(poseStack, collector, cameraPos);
    }

    private static boolean beforeBlockOutline(
            net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext ctx,
            net.minecraft.client.renderer.state.level.BlockOutlineRenderState outlineState) {
        if (outlineState != null && outlineState.pos() != null
                && ctx.poseStack() != null && ctx.submitNodeCollector() != null) {
            Vec3 cameraPos = Minecraft.getInstance().gameRenderer.mainCamera().position();
            if (MultiblockOutlineClient.onRenderBlockHighlight(
                    outlineState.pos(), cameraPos, ctx.poseStack(), ctx.submitNodeCollector())) {
                return false;
            }
        }
        return true;
    }
}
