package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Steam harvester dock renderer: 1x1x1 GeckoLib model whose gate opens
 * while the bot is working, plus the quiet machine loop while active.
 */
public class SteamHarvesterDockRenderer extends GeoBlockRenderer<SteamHarvesterDockBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_harvester_dock.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/steam_harvester_dock.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_harvester_dock.animation.json");

    private static final GeoModel<SteamHarvesterDockBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamHarvesterDockBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamHarvesterDockBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamHarvesterDockBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamHarvesterDockRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    /**
     * The placed dock always has a live HarvesterBotEntity bound to it, so the
     * model's parked {@code docked_bot} bones are hidden in the world to avoid
     * drawing a duplicate bot. Item rendering keeps them visible so the dock is
     * identifiable in inventory.
     */
    @Override
    public void renderRecursively(PoseStack poseStack, SteamHarvesterDockBlockEntity animatable, GeoBone bone,
            RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
            float partialTick, int packedLight, int packedOverlay,
            float red, float green, float blue, float alpha) {
        if (bone != null && bone.getName() != null && bone.getName().startsWith("docked_bot")) {
            return;
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void defaultRender(PoseStack poseStack, SteamHarvesterDockBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        updateLoopSound(animatable);
        }


    private void updateLoopSound(SteamHarvesterDockBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), 0),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.14F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(SteamHarvesterDockBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamHarvesterDockBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(1.0);
        }
}
