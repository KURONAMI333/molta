package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 2x1x2 steam drone port renderer: GeckoLib model shifted into its
 * right-hand footprint, emissive glow layer, and the deploy / idle /
 * idle_empty / takeoff / landing clips driven by the block entity's flight
 * state machine. The drone bones live in the port model itself and fly high
 * above the pad, so the render bounding box covers a large volume around the
 * footprint to keep the airborne drone from being frustum-culled.
 */
public class SteamDronePortRenderer extends GeoBlockRenderer<SteamDronePortBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_drone_port.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_drone_port.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_drone_port.animation.json");

    private static final GeoModel<SteamDronePortBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamDronePortBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamDronePortBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamDronePortBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamDronePortRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(SteamDronePortBlockEntity animatable, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Direction facing = animatable.getBlockState().getValue(SteamDronePortBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SteamDronePortBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(SteamDronePortBlock.FACING);
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Vec3i offset : SteamDronePortBlock.FOOTPRINT.worldOffsets(facing)) {
            minX = Math.min(minX, pos.getX() + offset.getX());
            minY = Math.min(minY, pos.getY() + offset.getY());
            minZ = Math.min(minZ, pos.getZ() + offset.getZ());
            maxX = Math.max(maxX, pos.getX() + offset.getX());
            maxY = Math.max(maxY, pos.getY() + offset.getY());
            maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(32.0);
    }
}
