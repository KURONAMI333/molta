package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.LargeBronzeTankBlock;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import com.kuronami.molta.neoforge.adapter.NeoFluidConverters;
import com.kuronami.molta.transfer.MoltaFluidStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Large Bronze Tank monument renderer. The GeckoLib model spans the 3x3x3
 * footprint from the bottom-centre controller; the glass window uses a
 * cutout-no-cull render type so its fully transparent pixels let the interior
 * through. After the model pass, the stored fluid is drawn 1:1 block-tiled
 * inside the vessel (X/Z {@code [-17.5, +17.5]} px, Y {@code [9.05, 38.95]} px
 * relative to the controller) at the current fill level.
 */
public class LargeBronzeTankRenderer extends GeoBlockRenderer<LargeBronzeTankBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/large_bronze_tank.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/large_bronze_tank.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/large_bronze_tank.animation.json");

    /** Interior bounds in block pixels, relative to the controller block centre (+0.5, 0, +0.5). */
    private static final float INNER_X = 17.5F / 16.0F;
    private static final float INNER_Z = 17.5F / 16.0F;
    private static final float INNER_BOTTOM = 9.05F / 16.0F;
    private static final float INNER_TOP = 37.95F / 16.0F;

    private static final GeoModel<LargeBronzeTankBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(LargeBronzeTankBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(LargeBronzeTankBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(LargeBronzeTankBlockEntity animatable) {
            return ANIM;
        }
    };

    public LargeBronzeTankRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public RenderType getRenderType(LargeBronzeTankBlockEntity animatable, ResourceLocation texture,
            MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void render(LargeBronzeTankBlockEntity be, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        MoltaFluidStack fluid = be.getFluid();
        if (!fluid.isEmpty() && fluid.getAmount() > 0) {
            renderFluidInside(be, fluid, pose, buffer, packedLight);
        }
        super.render(be, partialTick, pose, buffer, packedLight, packedOverlay);
    }

    // ------------------------------------------------------------------
    // Fluid interior
    // ------------------------------------------------------------------

    private void renderFluidInside(LargeBronzeTankBlockEntity be, MoltaFluidStack stack, PoseStack pose,
            MultiBufferSource buffer, int packedLight) {
        int capacity = LargeBronzeTankBlockEntity.CAPACITY_MB;
        if (capacity <= 0) {
            return;
        }
        float ratio = Math.max(0.0F, Math.min(1.0F, (float) stack.getAmount() / capacity));
        float surfaceY = INNER_BOTTOM + ratio * (INNER_TOP - INNER_BOTTOM);
        if (surfaceY <= INNER_BOTTOM + 1.0E-4F) {
            return;
        }
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(stack.getFluid());
        var neoStack = NeoFluidConverters.toNeo(stack);
        ResourceLocation still = extensions.getStillTexture(neoStack);
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
        int tint = extensions.getTintColor(neoStack);
        int alpha = (tint >>> 24) & 0xFF;
        int red = (tint >>> 16) & 0xFF;
        int green = (tint >>> 8) & 0xFF;
        int blue = tint & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        // Match GeoBlockRenderer's +0.5/+0.5 block-centre origin so the fluid stays inside the 3x3 glass vessel.
        pose.translate(0.5, 0.0, 0.5);
        PoseStack.Pose poseState = pose.last();

        float x0 = -INNER_X;
        float x1 = INNER_X;
        float z0 = -INNER_Z;
        float z1 = INNER_Z;

        // Top surface: 1:1 tiling per block in both directions.
        for (float[] xs : segments(x0, x1)) {
            for (float[] zs : segments(z0, z1)) {
                float ua = uAt(sprite, xs[0] - x0);
                float ub = uAtEnd(sprite, xs[0] - x0, xs[1] - x0);
                float va = vAt(sprite, zs[0] - z0);
                float vb = vAtEnd(sprite, zs[0] - z0, zs[1] - z0);
                quad(poseState, consumer, red, green, blue, alpha, packedLight, 0.0F, 1.0F, 0.0F,
                        xs[0], surfaceY, zs[0], ua, va,
                        xs[1], surfaceY, zs[0], ub, va,
                        xs[1], surfaceY, zs[1], ub, vb,
                        xs[0], surfaceY, zs[1], ua, vb);
            }
        }

        float sideRed = (int) (red * 0.92F);
        float sideGreen = (int) (green * 0.92F);
        float sideBlue = (int) (blue * 0.92F);
        for (float[] ys : segments(INNER_BOTTOM, surfaceY)) {
            float va = wallV(sprite, ys[0] - INNER_BOTTOM);
            float vb = wallVEnd(sprite, ys[0] - INNER_BOTTOM, ys[1] - INNER_BOTTOM);
            // North wall (z = z0), facing -Z.
            for (float[] xs : segments(x0, x1)) {
                float ua = uAt(sprite, xs[0] - x0);
                float ub = uAtEnd(sprite, xs[0] - x0, xs[1] - x0);
                quad(poseState, consumer, (int) sideRed, (int) sideGreen, (int) sideBlue, alpha, packedLight,
                        0.0F, 0.0F, -1.0F,
                        xs[0], ys[0], z0, ua, va,
                        xs[0], ys[1], z0, ua, vb,
                        xs[1], ys[1], z0, ub, vb,
                        xs[1], ys[0], z0, ub, va);
            }
            // South wall (z = z1), facing +Z.
            for (float[] xs : segments(x0, x1)) {
                float ua = uAt(sprite, xs[0] - x0);
                float ub = uAtEnd(sprite, xs[0] - x0, xs[1] - x0);
                quad(poseState, consumer, (int) sideRed, (int) sideGreen, (int) sideBlue, alpha, packedLight,
                        0.0F, 0.0F, 1.0F,
                        xs[0], ys[0], z1, ua, va,
                        xs[1], ys[0], z1, ub, va,
                        xs[1], ys[1], z1, ub, vb,
                        xs[0], ys[1], z1, ua, vb);
            }
            // West wall (x = x0), facing -X.
            for (float[] zs : segments(z0, z1)) {
                float ua = uAt(sprite, zs[0] - z0);
                float ub = uAtEnd(sprite, zs[0] - z0, zs[1] - z0);
                quad(poseState, consumer, (int) sideRed, (int) sideGreen, (int) sideBlue, alpha, packedLight,
                        -1.0F, 0.0F, 0.0F,
                        x0, ys[0], zs[0], ua, va,
                        x0, ys[0], zs[1], ub, va,
                        x0, ys[1], zs[1], ub, vb,
                        x0, ys[1], zs[0], ua, vb);
            }
            // East wall (x = x1), facing +X.
            for (float[] zs : segments(z0, z1)) {
                float ua = uAt(sprite, zs[0] - z0);
                float ub = uAtEnd(sprite, zs[0] - z0, zs[1] - z0);
                quad(poseState, consumer, (int) sideRed, (int) sideGreen, (int) sideBlue, alpha, packedLight,
                        1.0F, 0.0F, 0.0F,
                        x1, ys[0], zs[1], ub, va,
                        x1, ys[0], zs[0], ua, va,
                        x1, ys[1], zs[0], ua, vb,
                        x1, ys[1], zs[1], ub, vb);
            }
        }
        pose.popPose();
    }

    /** Splits {@code [a, b]} at every integer boundary so each piece tiles 1:1. */
    private static List<float[]> segments(float a, float b) {
        List<float[]> result = new ArrayList<>();
        float cursor = a;
        while (cursor < b - 1.0E-4F) {
            float nextBoundary = (float) Math.floor(cursor) + 1.0F;
            float end = Math.min(b, nextBoundary);
            if (end - cursor > 1.0E-4F) {
                result.add(new float[] {cursor, end});
            }
            cursor = end;
        }
        if (result.isEmpty()) {
            result.add(new float[] {a, b});
        }
        return result;
    }

    /** Horizontal texture coordinate at {@code offset} blocks, tiling 1:1 per block. */
    private static float uAt(TextureAtlasSprite sprite, float offset) {
        float frac = offset - (float) Math.floor(offset);
        return sprite.getU0() + frac * (sprite.getU1() - sprite.getU0());
    }

    /** End horizontal UV for one tile span {@code [startOffset, endOffset]} (never wraps back to U0 at 1.0). */
    private static float uAtEnd(TextureAtlasSprite sprite, float startOffset, float endOffset) {
        float startFrac = startOffset - (float) Math.floor(startOffset);
        float endFrac = Math.min(1.0F, startFrac + (endOffset - startOffset));
        return sprite.getU0() + endFrac * (sprite.getU1() - sprite.getU0());
    }

    /** Vertical texture coordinate for the wall at {@code offset} above the fluid base. */
    private static float wallV(TextureAtlasSprite sprite, float offset) {
        float tile = offset - (float) Math.floor(offset);
        return sprite.getV1() - tile * (sprite.getV1() - sprite.getV0());
    }

    /** End vertical UV for one wall tile span (never wraps back to V1 at 1.0). */
    private static float wallVEnd(TextureAtlasSprite sprite, float startOffset, float endOffset) {
        float startFrac = startOffset - (float) Math.floor(startOffset);
        float endFrac = Math.min(1.0F, startFrac + (endOffset - startOffset));
        return sprite.getV1() - endFrac * (sprite.getV1() - sprite.getV0());
    }

    /** Surface texture coordinate at {@code offset} blocks, tiling 1:1 per block. */
    private static float vAt(TextureAtlasSprite sprite, float offset) {
        float frac = offset - (float) Math.floor(offset);
        return sprite.getV0() + frac * (sprite.getV1() - sprite.getV0());
    }

    /** End surface V for one tile span (never wraps back to V0 at 1.0). */
    private static float vAtEnd(TextureAtlasSprite sprite, float startOffset, float endOffset) {
        float startFrac = startOffset - (float) Math.floor(startOffset);
        float endFrac = Math.min(1.0F, startFrac + (endOffset - startOffset));
        return sprite.getV0() + endFrac * (sprite.getV1() - sprite.getV0());
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer,
            int red, int green, int blue, int alpha, int light,
            float nx, float ny, float nz,
            float ax, float ay, float az, float au, float av,
            float bx, float by, float bz, float bu, float bv,
            float cx, float cy, float cz, float cu, float cv,
            float dx, float dy, float dz, float du, float dv) {
        vertex(pose, consumer, red, green, blue, alpha, light, nx, ny, nz, ax, ay, az, au, av);
        vertex(pose, consumer, red, green, blue, alpha, light, nx, ny, nz, bx, by, bz, bu, bv);
        vertex(pose, consumer, red, green, blue, alpha, light, nx, ny, nz, cx, cy, cz, cu, cv);
        vertex(pose, consumer, red, green, blue, alpha, light, nx, ny, nz, dx, dy, dz, du, dv);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer,
            int red, int green, int blue, int alpha, int light,
            float nx, float ny, float nz, float x, float y, float z, float u, float v) {
        Vector3f normal = new Vector3f(nx, ny, nz).mul(pose.normal());
        Matrix4f matrix = pose.pose();
        consumer.addVertex(matrix, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(normal.x, normal.y, normal.z);
    }

    // ------------------------------------------------------------------
    // Coverage
    // ------------------------------------------------------------------

    @Override
    public AABB getRenderBoundingBox(LargeBronzeTankBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(LargeBronzeTankBlock.FACING);
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Vec3i offset : LargeBronzeTankBlock.FOOTPRINT.worldOffsets(facing)) {
            minX = Math.min(minX, pos.getX() + offset.getX());
            minY = Math.min(minY, pos.getY() + offset.getY());
            minZ = Math.min(minZ, pos.getZ() + offset.getZ());
            maxX = Math.max(maxX, pos.getX() + offset.getX());
            maxY = Math.max(maxY, pos.getY() + offset.getY());
            maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(0.5);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public boolean shouldRenderOffScreen(LargeBronzeTankBlockEntity be) {
        return true;
    }
}
