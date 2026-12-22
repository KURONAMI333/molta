package com.kuronami.molta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import com.kuronami.molta.neoforge.adapter.NeoFluidConverters;
import com.kuronami.molta.transfer.MoltaFluidStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Draws a fluid box (top surface plus four walls) inside a machine, in the
 * style of {@link TankRenderer}. Molten fluids and lava render full-bright.
 * Coordinates are block-local: the pose stack sits at the block origin,
 * unrotated, and x/z are in block units.
 */
public final class MachineFluidRenderer {
    private static final int FULL_BRIGHT = 15728880;

    private MachineFluidRenderer() {
    }

    public static void renderFluidBox(PoseStack pose, MultiBufferSource buffer, MoltaFluidStack stack,
            int capacity, float x0, float y0, float yMax, float z0, float x1, float z1,
            int packedLight) {
        if (stack == null || stack.isEmpty() || stack.getAmount() <= 0 || capacity <= 0) {
            return;
        }
        float fraction = Math.max(0.0F, Math.min(1.0F, (float) stack.getAmount() / (float) capacity));
        float surfaceY = y0 + fraction * (yMax - y0);
        if (surfaceY <= y0) {
            return;
        }
        var fluid = stack.getFluid();
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid);
        var neoStack = NeoFluidConverters.toNeo(stack);
        ResourceLocation texture = extensions.getStillTexture(neoStack);
        int tint = extensions.getTintColor(neoStack);
        int alpha = (tint >>> 24) & 0xFF;
        int red = (tint >>> 16) & 0xFF;
        int green = (tint >>> 8) & 0xFF;
        int blue = tint & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        int light = isGlowing(BuiltInRegistries.FLUID.getKey(fluid)) ? FULL_BRIGHT : packedLight;

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(texture);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose poseState = pose.last();
        int sideRed = (int) (red * 0.75F);
        int sideGreen = (int) (green * 0.75F);
        int sideBlue = (int) (blue * 0.75F);

        quad(poseState, consumer, sprite, red, green, blue, alpha, light, 0.0F, 1.0F, 0.0F,
                x0, surfaceY, z0, x1, surfaceY, z0, x1, surfaceY, z1, x0, surfaceY, z1);
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, light, 0.0F, 0.0F, -1.0F,
                x0, y0, z0, x0, surfaceY, z0, x1, surfaceY, z0, x1, y0, z0);
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, light, 0.0F, 0.0F, 1.0F,
                x0, y0, z1, x1, y0, z1, x1, surfaceY, z1, x0, surfaceY, z1);
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, light, -1.0F, 0.0F, 0.0F,
                x0, y0, z0, x0, y0, z1, x0, surfaceY, z1, x0, surfaceY, z0);
        quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, light, 1.0F, 0.0F, 0.0F,
                x1, y0, z1, x1, y0, z0, x1, surfaceY, z0, x1, surfaceY, z1);
    }

    /**
     * Same as {@link #renderFluidBox}, but the box is authored in the
     * machine's north-facing model frame and rotated to {@code facing}
     * around the controller block centre, matching
     * {@code GeoVoxelShapeLoader.rotateCW}.
     */
    public static void renderFluidBoxRotated(PoseStack pose, MultiBufferSource buffer, MoltaFluidStack stack,
            int capacity, float x0, float y0, float yMax, float z0, float x1, float z1,
            int packedLight, Direction facing) {
        float rx0 = x0;
        float rz0 = z0;
        float rx1 = x1;
        float rz1 = z1;
        if (facing != null) {
            switch (facing) {
                case EAST -> {
                    rx0 = 1.0F - z1;
                    rx1 = 1.0F - z0;
                    rz0 = x0;
                    rz1 = x1;
                }
                case SOUTH -> {
                    rx0 = 1.0F - x1;
                    rx1 = 1.0F - x0;
                    rz0 = 1.0F - z1;
                    rz1 = 1.0F - z0;
                }
                case WEST -> {
                    rx0 = z0;
                    rx1 = z1;
                    rz0 = 1.0F - x1;
                    rz1 = 1.0F - x0;
                }
                default -> {
                }
            }
        }
        renderFluidBox(pose, buffer, stack, capacity, rx0, y0, yMax, rz0, rx1, rz1, packedLight);
    }

    private static boolean isGlowing(ResourceLocation fluidId) {
        if (fluidId == null) {
            return false;
        }
        if (fluidId.equals(BuiltInRegistries.FLUID.getKey(Fluids.LAVA))
                || fluidId.equals(BuiltInRegistries.FLUID.getKey(Fluids.FLOWING_LAVA))) {
            return true;
        }
        return fluidId.getPath().startsWith("molten_");
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int red, int green, int blue, int alpha, int light,
            float normalX, float normalY, float normalZ,
            float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, ax, ay, az, u0, v0);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, bx, by, bz, u1, v0);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, cx, cy, cz, u1, v1);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, dx, dy, dz, u0, v1);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, int red, int green, int blue,
            int alpha, int light, float normalX, float normalY, float normalZ,
            float x, float y, float z, float u, float v) {
        Vector4f position = new Vector4f(x, y, z, 1.0F).mul(pose.pose());
        Vector3f normal = new Vector3f(normalX, normalY, normalZ).mul(pose.normal());
        consumer.addVertex(position.x, position.y, position.z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(normal.x, normal.y, normal.z);
    }
}
