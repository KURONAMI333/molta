package com.kuronami.molta.client;

import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Draws the fluid surface inside the tank wall (1px inset) for the whole
 * structure. Only the controller renders; parts return immediately.
 */
public class TankRenderer implements BlockEntityRenderer<CastIronTankBlockEntity> {
    private static final float MARGIN = 2.15F / 16.0F;
    private static final float BASE_MARGIN = 4.10F / 16.0F;
    private static final float TOP_MARGIN = 4.10F / 16.0F;
    private static final int FULL_BRIGHT = 15728880;

    public TankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CastIronTankBlockEntity be, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!be.isController()) {
            return;
        }
        FluidStack stack = be.getCombinedFluid();
        if (stack.isEmpty() || stack.getAmount() <= 0) {
            return;
        }
        int capacity = be.getCapacityMb();
        if (capacity <= 0) {
            return;
        }
        Fluid fluid = stack.getFluid();
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid);
        ResourceLocation texture = extensions.getStillTexture(stack);
        int tint = extensions.getTintColor(stack);
        int alpha = (tint >>> 24) & 0xFF;
        int red = (tint >>> 16) & 0xFF;
        int green = (tint >>> 8) & 0xFF;
        int blue = tint & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }

        float width = be.getWidth();
        float height = be.getHeight();
        float depth = width;
        float x0 = MARGIN;
        float x1 = width - MARGIN;
        float z0 = MARGIN;
        float z1 = depth - MARGIN;
        float y0 = BASE_MARGIN;
        float topInner = height - TOP_MARGIN;
        float fraction = (float) stack.getAmount() / (float) capacity;
        float surfaceY = y0 + Math.max(0.0F, Math.min(1.0F, fraction)) * (topInner - y0);
        if (surfaceY <= y0) {
            return;
        }

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(texture);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose poseState = pose.last();
        int sideRed = (int) (red * 0.75F);
        int sideGreen = (int) (green * 0.75F);
        int sideBlue = (int) (blue * 0.75F);

        // Top surface.
        quad(poseState, consumer, sprite, red, green, blue, alpha, 0.0F, 1.0F, 0.0F,
                x0, surfaceY, z0, x1, surfaceY, z0, x1, surfaceY, z1, x0, surfaceY, z1);
        // North and south walls.
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, 0.0F, 0.0F, -1.0F,
                x0, y0, z0, x0, surfaceY, z0, x1, surfaceY, z0, x1, y0, z0);
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, 0.0F, 0.0F, 1.0F,
                x0, y0, z1, x1, y0, z1, x1, surfaceY, z1, x0, surfaceY, z1);
        // West and east walls.
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, -1.0F, 0.0F, 0.0F,
                x0, y0, z0, x0, y0, z1, x0, surfaceY, z1, x0, surfaceY, z0);
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, 1.0F, 0.0F, 0.0F,
                x1, y0, z1, x1, y0, z0, x1, surfaceY, z0, x1, surfaceY, z1);
    }

    private void quad(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int red, int green, int blue, int alpha,
            float normalX, float normalY, float normalZ,
            float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        vertex(pose, consumer, red, green, blue, alpha, normalX, normalY, normalZ, ax, ay, az, u0, v0);
        vertex(pose, consumer, red, green, blue, alpha, normalX, normalY, normalZ, bx, by, bz, u1, v0);
        vertex(pose, consumer, red, green, blue, alpha, normalX, normalY, normalZ, cx, cy, cz, u1, v1);
        vertex(pose, consumer, red, green, blue, alpha, normalX, normalY, normalZ, dx, dy, dz, u0, v1);
    }

    private void vertex(PoseStack.Pose pose, VertexConsumer consumer, int red, int green, int blue, int alpha,
            float normalX, float normalY, float normalZ, float x, float y, float z, float u, float v) {
        Vector4f position = new Vector4f(x, y, z, 1.0F).mul(pose.pose());
        Vector3f normal = new Vector3f(normalX, normalY, normalZ).mul(pose.normal());
        consumer.addVertex(position.x, position.y, position.z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(FULL_BRIGHT)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(normal.x, normal.y, normal.z);
    }

    @Override
    public boolean shouldRenderOffScreen(CastIronTankBlockEntity be) {
        return be.isController();
    }

    @Override
    public AABB getRenderBoundingBox(CastIronTankBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int width = be.getWidth();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + width, pos.getY() + be.getHeight(), pos.getZ() + width);
    }
}
