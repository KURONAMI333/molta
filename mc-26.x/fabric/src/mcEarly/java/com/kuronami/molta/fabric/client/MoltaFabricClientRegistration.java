package com.kuronami.molta.fabric.client;

import com.kuronami.molta.client.DwarvenGogglesHud;
import com.kuronami.molta.client.MachineClient;
import com.kuronami.molta.client.TankClient;
import com.kuronami.molta.client.MultiblockOutlineClient;
import com.kuronami.molta.client.PneumaticTubeClientTracker;
import com.kuronami.molta.client.GrappleChainClientRenderer;
import com.kuronami.molta.client.SonarHighlightClient;
import com.kuronami.molta.client.particle.ModParticleProviders;
import com.kuronami.molta.fabric.adapter.FabricFluidRegistrar;
import com.kuronami.molta.machine.client.render.MachineClientSockets;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.Vec3;

/** 26.1.2/26.2 Fabric client registrations. */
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
            FluidRenderingRegistry.register(def.source().get(), def.flowing().get(), model);
        }
    }

    private static void registerRenderers() {
        MachineClient.registerEntityRenderers(EntityRendererRegistry::register);
        MachineClient.registerBlockEntityRenderers(BlockEntityRendererRegistry::register);
        TankClient.registerRenderers(BlockEntityRendererRegistry::register);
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
                    Holder<? extends ParticleType<T>> type, ModParticleProviders.SpriteParticleFactory<T> factory) {
                ParticleProviderRegistry.getInstance().register(type.value(),
                        (FabricSpriteSet sprites) -> factory.create(sprites));
            }
        });
    }

    private static void registerHud() {
        HudElementRegistry.addLast(DwarvenGogglesHud.LAYER_ID,
                (graphics, delta) -> DwarvenGogglesHud.render(graphics));
    }

    private static void registerLevelEvents() {
        LevelRenderEvents.COLLECT_SUBMITS.register(MoltaFabricClientRegistration::collectSubmits);
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(MoltaFabricClientRegistration::beforeBlockOutline);
    }

    private static void collectSubmits(
            net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        PoseStack poseStack = ctx.poseStack();
        SubmitNodeCollector collector = ctx.submitNodeCollector();
        if (poseStack == null || collector == null) {
            return;
        }
        Vec3 cameraPos = com.kuronami.molta.client.MoltaClientCompat.cameraPosition(minecraft);
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        GrappleChainClientRenderer.onRenderAfterEntities(poseStack, collector, cameraPos, partialTick);
        PneumaticTubeClientTracker.onRenderAfterEntities(poseStack, collector, cameraPos, partialTick);
        SonarHighlightClient.onRenderAfterTranslucent(poseStack, collector, cameraPos);
        MachineClientSockets.renderPlacementPreview(poseStack, collector, cameraPos);
    }

    private static boolean beforeBlockOutline(
            net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext ctx,
            net.minecraft.client.renderer.state.level.BlockOutlineRenderState outlineState) {
        if (outlineState != null && outlineState.pos() != null
                && ctx.poseStack() != null && ctx.submitNodeCollector() != null) {
            Vec3 cameraPos = com.kuronami.molta.client.MoltaClientCompat.cameraPosition(Minecraft.getInstance());
            if (MultiblockOutlineClient.onRenderBlockHighlight(
                    outlineState.pos(), cameraPos, ctx.poseStack(), ctx.submitNodeCollector())) {
                return false;
            }
        }
        return true;
    }
}
