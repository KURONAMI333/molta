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
 * Renders the living geothermal heart inside a formed Magma Core multiblock as
 * a four-layer landmark:
 * <ol>
 *   <li>a layered incandescent magma sphere with a pulsing translucent corona,
 *       shifting deep crimson to forge orange to white-gold with temperature;</li>
 *   <li>three counter-rotating multi-jointed gyro rings (bronze rivet band,
 *       cinder-gold ring, fast brass ring with glowing slits);</li>
 *   <li>four converging heat-flow beams from the corner pillars to the core;</li>
 *   <li>open-tower plume glow, drawn with cull-safe standard render types only.</li>
 * </ol>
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
        float heat = clamp01((tempK - 300.0F) / 1400.0F);
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float t = (float) (gameTime % 24000L) + partialTick;
        float speed = 0.8F + heat * 3.2F + (be.isActive() ? 0.6F : 0.0F);
        float pulse = 1.0F + 0.06F * (0.5F + heat) * (float) Math.sin(t * (0.12F + heat * 0.14F));

        float minInterior = Math.min(extX, Math.min(extY, extZ)) - 2.0F;
        float baseRadius = Math.min(2.05F, Math.max(0.98F, minInterior * 0.34F));

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite moltenSprite = atlas.apply(MOLTEN_TEX);
        TextureAtlasSprite bronzeSprite = atlas.apply(BRONZE_TEX);
        TextureAtlasSprite cinderSprite = atlas.apply(CINDER_TEX);
        // Standard cull-safe render types only (Iris/Oculus compatible).
        // A MultiBufferSource keeps one buffer open at a time: requesting the
        // next render type finishes the previous builder. Every solid quad is
        // therefore drawn before the translucent buffer is requested.
        VertexConsumer solid = bufferSource.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        float[] core = tempColor(tempK);

        poseStack.pushPose();
        poseStack.translate(cx, cy, cz);

        drawMagmaSphere(poseStack, solid, moltenSprite, baseRadius, pulse, t, speed, core);
        drawGyroRings(poseStack, solid, bronzeSprite, cinderSprite, baseRadius, t, speed, heat);
        drawHeatBeams(poseStack, solid, moltenSprite, extX, extY, extZ, heat, be.isOpenTower());

        VertexConsumer glow = bufferSource.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        drawCorona(poseStack, glow, moltenSprite, baseRadius, pulse, t, speed, heat, core);

        poseStack.popPose();
    }

    /** Layer 1a: three rotated incandescent shells (24-face look), opaque buffer. */
    private static void drawMagmaSphere(PoseStack pose, VertexConsumer solid,
            TextureAtlasSprite sprite, float baseRadius, float pulse, float t, float speed,
            float[] core) {
        int r = (int) (core[0] * 255.0F);
        int g = (int) (core[1] * 255.0F);
        int b = (int) (core[2] * 255.0F);

        float[] scales = {1.0F, 0.82F, 0.64F};
        float[] ySpin = {1.4F, -1.1F, 2.3F};
        float[] xSpin = {0.9F, 0.35F, -1.6F};
        for (int i = 0; i < scales.length; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees((t * speed * ySpin[i]) % 360.0F));
            pose.mulPose(Axis.XP.rotationDegrees((t * speed * xSpin[i] + i * 37.0F) % 360.0F));
            float radius = baseRadius * scales[i] * pulse;
            drawBox(pose.last(), solid, sprite,
                    -radius, -radius, -radius, radius, radius, radius,
                    r, g, b, 255, FULL_BRIGHT);
            pose.popPose();
        }
    }

    /** Layer 1b: pulsing translucent corona, drawn after every opaque quad. */
    private static void drawCorona(PoseStack pose, VertexConsumer glow,
            TextureAtlasSprite sprite, float baseRadius, float pulse, float t, float speed,
            float heat, float[] core) {
        int r = (int) (core[0] * 255.0F);
        int g = (int) (core[1] * 255.0F);
        int b = (int) (core[2] * 255.0F);

        // Pulsing corona: translucent, expands as the core cools and contracts as it heats.
        int coronaAlpha = (int) (45.0F + 70.0F * heat
                + 18.0F * (float) Math.sin(t * (0.18F + heat * 0.2F)));
        coronaAlpha = Math.max(20, Math.min(150, coronaAlpha));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees((-t * speed * 0.9F) % 360.0F));
        pose.mulPose(Axis.ZP.rotationDegrees((t * speed * 0.7F) % 360.0F));
        float outer = baseRadius * 1.16F * (2.0F - pulse);
        drawBox(pose.last(), glow, sprite,
                -outer, -outer, -outer, outer, outer, outer,
                Math.min(255, r + 20), Math.min(255, g + 40), Math.min(255, b + 30),
                coronaAlpha, FULL_BRIGHT);
        pose.popPose();
    }

    /** Layer 2: three independently counter-rotating, multi-jointed gyro rings. */
    private static void drawGyroRings(PoseStack pose, VertexConsumer solid,
            TextureAtlasSprite bronze, TextureAtlasSprite cinder,
            float baseRadius, float t, float speed, float heat) {
        // Outer: bronze rivet band with eight segment plates.
        float ring1 = baseRadius * 1.30F;
        float thick1 = Math.max(0.10F, baseRadius * 0.11F);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(32.0F));
        pose.mulPose(Axis.YP.rotationDegrees((t * speed * 1.6F) % 360.0F));
        drawRing(pose.last(), solid, bronze, ring1, thick1, 255, 255, 255, 255, FULL_BRIGHT);
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 45.0F));
            pose.translate(0.0F, 0.0F, ring1);
            float plate = thick1 * 1.4F;
            drawBox(pose.last(), solid, bronze,
                    -plate, -thick1 * 1.2F, -thick1 * 0.7F,
                    plate, thick1 * 1.2F, thick1 * 0.7F,
                    255, 226, 160, 255, FULL_BRIGHT);
            drawBox(pose.last(), solid, bronze,
                    -thick1 * 0.4F, -thick1 * 0.4F, thick1 * 0.7F,
                    thick1 * 0.4F, thick1 * 0.4F, thick1 * 1.4F,
                    255, 245, 210, 255, FULL_BRIGHT);
            pose.popPose();
        }
        pose.popPose();

        // Middle: cinder-gold ring, reverse spin, six heavier joints.
        float ring2 = baseRadius * 1.06F;
        float thick2 = Math.max(0.085F, baseRadius * 0.095F);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-48.0F));
        pose.mulPose(Axis.YP.rotationDegrees((-t * speed * 2.1F) % 360.0F));
        drawRing(pose.last(), solid, cinder, ring2, thick2, 255, 255, 255, 255, FULL_BRIGHT);
        for (int i = 0; i < 6; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 60.0F + 15.0F));
            pose.translate(0.0F, 0.0F, ring2);
            float plate = thick2 * 1.6F;
            drawBox(pose.last(), solid, cinder,
                    -plate, -thick2, -thick2 * 0.6F,
                    plate, thick2, thick2 * 0.6F,
                    255, 210, 150, 255, FULL_BRIGHT);
            pose.popPose();
        }
        pose.popPose();

        // Inner: fast brass ring with glowing emissive slits.
        float ring3 = baseRadius * 0.84F;
        float thick3 = Math.max(0.05F, baseRadius * 0.05F);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(-20.0F));
        pose.mulPose(Axis.YP.rotationDegrees((t * speed * 3.2F) % 360.0F));
        drawRing(pose.last(), solid, bronze, ring3, thick3, 255, 232, 150, 255, FULL_BRIGHT);
        int slitG = (int) (180.0F + 75.0F * heat);
        for (int i = 0; i < 12; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 30.0F));
            pose.translate(0.0F, 0.0F, ring3);
            drawBox(pose.last(), solid, bronze,
                    -thick3 * 0.5F, -thick3 * 1.8F, -thick3 * 0.5F,
                    thick3 * 0.5F, thick3 * 1.8F, thick3 * 0.5F,
                    255, slitG, 90, 255, FULL_BRIGHT);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Layer 3: four beams converging from the corner pillars into the core. */
    private static void drawHeatBeams(PoseStack pose, VertexConsumer solid, TextureAtlasSprite sprite,
            int extX, int extY, int extZ, float heat, boolean openTower) {
        if (heat <= 0.2F) {
            return;
        }
        float reach = clamp01((heat - 0.2F) / 0.8F);
        float half = 0.03F + 0.06F * reach;
        int r = 255;
        int g = (int) ((150.0F + 80.0F * reach) * (openTower ? 1.0F : 0.85F));
        int b = (int) (40.0F + 120.0F * reach * reach);
        float px = extX * 0.5F - 0.5F;
        float py = extY * 0.5F - 0.5F;
        float pz = extZ * 0.5F - 0.5F;
        int segments = 6;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int s = 0; s < segments; s++) {
                    float f = (s + 0.5F) / segments;
                    float x = sx * px * (1.0F - f);
                    float y = py * (1.0F - f) * 0.8F;
                    float z = sz * pz * (1.0F - f);
                    float h = half * (0.7F + f);
                    drawBox(pose.last(), solid, sprite,
                            x - h, y - h, z - h, x + h, y + h, z + h,
                            r, g, b, 255, FULL_BRIGHT);
                }
            }
        }
    }

    /** Deep crimson at 300 K, forge orange at 1200 K, white-gold at 1600 K and above. */
    private static float[] tempColor(int tempK) {
        float[] crimson = {0.62F, 0.06F, 0.03F};
        float[] orange = {1.0F, 0.42F, 0.08F};
        float[] whiteGold = {1.0F, 0.92F, 0.62F};
        if (tempK <= 1200) {
            return lerpColor(crimson, orange, clamp01((tempK - 300.0F) / 900.0F));
        }
        return lerpColor(orange, whiteGold, clamp01((tempK - 1200.0F) / 400.0F));
    }

    private static float[] lerpColor(float[] a, float[] b, float f) {
        return new float[] {
                a[0] + (b[0] - a[0]) * f,
                a[1] + (b[1] - a[1]) * f,
                a[2] + (b[2] - a[2]) * f};
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public boolean shouldRenderOffScreen(MagmaCoreBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(MagmaCoreBlockEntity be) {
        BlockPos origin = be.getOrigin();
        if (be.isFormed() && origin != null && be.getExtX() >= 5) {
            return new AABB(
                    origin.getX() - 2, origin.getY() - 2, origin.getZ() - 2,
                    origin.getX() + be.getExtX() + 2,
                    origin.getY() + be.getExtY() + 12,
                    origin.getZ() + be.getExtZ() + 2);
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
