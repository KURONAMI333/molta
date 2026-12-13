package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Renders the living geothermal heart inside a formed Magma Core multiblock:
 * a pulsing incandescent molten core surrounded by two counter-rotating bronze
 * and cinder-gold containment gyro-rings visible through Forged Glass and Cast
 * Iron Grate walls. Colour and spin speed track live core temperature.
 */
public class MagmaCoreRenderer implements BlockEntityRenderer<MagmaCoreBlockEntity> {
    private static final int FULL_BRIGHT = 15728880;
    private static final ResourceLocation MOLTEN_TEX =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/molten_metal_still");
    private static final ResourceLocation BRONZE_TEX =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/bronze_block");
    private static final ResourceLocation CINDER_TEX =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/cinder_gold_block");

    public MagmaCoreRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MagmaCoreBlockEntity be, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (!be.isFormed()) {
            return;
        }
        BlockPos origin = be.getOrigin();
        int extX = be.getExtX();
        int extY = be.getExtY();
        int extZ = be.getExtZ();
        if (origin == null || extX < 5 || extY < 5 || extZ < 5) {
            return;
        }

        BlockPos pos = be.getBlockPos();
        double cx = (origin.getX() + extX * 0.5) - pos.getX();
        double cy = (origin.getY() + extY * 0.5) - pos.getY();
        double cz = (origin.getZ() + extZ * 0.5) - pos.getZ();

        int tempK = be.getMaxTempK();
        float heat = Math.max(0.0F, Math.min(1.0F, (tempK - 300.0F) / 1700.0F));
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float t = (float) (gameTime % 24000L) + partialTick;
        float speed = 0.8F + heat * 3.2F + (be.isActive() ? 0.6F : 0.0F);
        float pulse = 1.0F + 0.06F * (0.5F + heat) * (float) Math.sin(t * (0.12F + heat * 0.14F));

        // Core radius scales with multiblock interior so 5x5x5..9x9x7 fills the glass cathedral dramatically
        float minInterior = Math.min(extX, Math.min(extY, extZ)) - 2.0F;
        float baseRadius = Math.min(2.05F, Math.max(0.98F, minInterior * 0.34F));

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite moltenSprite = atlas.apply(MOLTEN_TEX);
        TextureAtlasSprite bronzeSprite = atlas.apply(BRONZE_TEX);
        TextureAtlasSprite cinderSprite = atlas.apply(CINDER_TEX);
        // Solid opaque cutout for core + rings so they always write depth cleanly behind Forged Glass.
        // Fetch each buffer right before use because MultiBufferSource may flush the previous active buffer.
        VertexConsumer solid = bufferSource.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        // Temperature-mapped core colour: deep molten ember -> bright forge orange -> radiant white-gold plasma
        int innerR = 255;
        int innerG = (int) (155 + heat * 98);
        int innerB = (int) (45 + heat * heat * 185);
        int outerR = 255;
        int outerG = (int) (96 + heat * 115);
        int outerB = (int) (24 + heat * 65);

        poseStack.pushPose();
        poseStack.translate(cx, cy, cz);

        // 1. Inner incandescent rotating molten heart (solid fullbright)
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees((t * speed * 1.4F) % 360.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees((t * speed * 0.9F) % 360.0F));
        float rInner = baseRadius * 0.50F * pulse;
        drawBox(poseStack.last(), solid, moltenSprite, -rInner, -rInner, -rInner, rInner, rInner, rInner,
                innerR, innerG, innerB, 255, FULL_BRIGHT);
        poseStack.popPose();

        // 2. Outer counter-rotating bronze containment gyro-ring (true bronze texture, fullbright rim)
        float ring1 = baseRadius * 1.24F;
        float thick1 = Math.max(0.10F, baseRadius * 0.115F);
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(32.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees((t * speed * 1.6F) % 360.0F));
        drawRing(poseStack.last(), solid, bronzeSprite, ring1, thick1, 255, 255, 255, 255, FULL_BRIGHT);
        poseStack.popPose();

        // 3. Inner tilted cinder-gold gyro-ring spinning in reverse (true cinder-gold texture)
        float ring2 = baseRadius * 1.04F;
        float thick2 = Math.max(0.085F, baseRadius * 0.095F);
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(-48.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees((-t * speed * 2.1F) % 360.0F));
        drawRing(poseStack.last(), solid, cinderSprite, ring2, thick2, 255, 255, 255, 255, FULL_BRIGHT);
        poseStack.popPose();

        // 4. Counter-rotating translucent emissive thermal plasma mantle around the heart
        VertexConsumer glow = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees((-t * speed * 0.9F) % 360.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees((t * speed * 0.7F) % 360.0F));
        float rOuter = baseRadius * 0.76F * (2.0F - pulse);
        drawBox(poseStack.last(), glow, moltenSprite, -rOuter, -rOuter, -rOuter, rOuter, rOuter, rOuter,
                outerR, outerG, outerB, 140, FULL_BRIGHT);
        poseStack.popPose();

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(MagmaCoreBlockEntity be) {
        BlockPos origin = be.getOrigin();
        if (be.isFormed() && origin != null && be.getExtX() >= 5) {
            return new AABB(
                    origin.getX() - 1, origin.getY() - 1, origin.getZ() - 1,
                    origin.getX() + be.getExtX() + 1,
                    origin.getY() + be.getExtY() + 1,
                    origin.getZ() + be.getExtZ() + 1);
        }
        return new AABB(be.getBlockPos()).inflate(1.0);
    }

    private static void drawRing(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            float radius, float halfThick, int r, int g, int b, int a, int light) {
        // 4-bar square containment gyro-frame around the XZ plane
        drawBox(pose, consumer, sprite, -radius, -halfThick, -radius, radius, halfThick, -radius + halfThick * 2, r, g, b, a, light);
        drawBox(pose, consumer, sprite, -radius, -halfThick, radius - halfThick * 2, radius, halfThick, radius, r, g, b, a, light);
        drawBox(pose, consumer, sprite, -radius, -halfThick, -radius + halfThick * 2, -radius + halfThick * 2, halfThick, radius - halfThick * 2, r, g, b, a, light);
        drawBox(pose, consumer, sprite, radius - halfThick * 2, -halfThick, -radius + halfThick * 2, radius, halfThick, radius - halfThick * 2, r, g, b, a, light);
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            float x0, float y0, float z0, float x1, float y1, float z1,
            int r, int g, int b, int a, int light) {
        int sr = (int) (r * 0.82F);
        int sg = (int) (g * 0.82F);
        int sb = (int) (b * 0.82F);
        // Outward-facing counter-clockwise quads for all 6 faces
        quad(pose, consumer, sprite, r, g, b, a, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(pose, consumer, sprite, sr, sg, sb, a, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(pose, consumer, sprite, sr, sg, sb, a, light, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(pose, consumer, sprite, sr, sg, sb, a, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(pose, consumer, sprite, sr, sg, sb, a, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(pose, consumer, sprite, sr, sg, sb, a, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int r, int g, int b, int a, int light, float nx, float ny, float nz,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        Vector3f normal = new Vector3f(nx, ny, nz);
        pose.normal().transform(normal);
        vertex(pose, consumer, x0, y0, z0, r, g, b, a, u0, v0, light, normal);
        vertex(pose, consumer, x1, y1, z1, r, g, b, a, u1, v0, light, normal);
        vertex(pose, consumer, x2, y2, z2, r, g, b, a, u1, v1, light, normal);
        vertex(pose, consumer, x3, y3, z3, r, g, b, a, u0, v1, light, normal);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer,
            float x, float y, float z, int r, int g, int b, int a,
            float u, float v, int light, Vector3f normal) {
        Vector4f pos = new Vector4f(x, y, z, 1.0F);
        pose.pose().transform(pos);
        consumer.addVertex(pos.x, pos.y, pos.z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(normal.x, normal.y, normal.z);
    }
}
