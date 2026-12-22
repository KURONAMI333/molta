package com.kuronami.molta.client;

import com.kuronami.molta.registry.MoltaFluids;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;

/**
 * Submits a fluid box (top surface plus four walls) inside a machine, in the
 * style of {@link TankRenderer}. Molten fluids and lava draw full-bright.
 * Coordinates are block-local: the pose stack sits at the block origin,
 * unrotated, and x/z are in block units.
 */
public final class MachineFluidRenderer {
    private static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;

    private MachineFluidRenderer() {
    }

    public static void submitFluidBox(PoseStack poseStack, SubmitNodeCollector collector, MoltaFluidStack stack,
            int capacityMb, float minX, float minY, float maxY, float minZ, float maxX, float maxZ,
            int packedLight) {
        if (stack == null || stack.isEmpty() || stack.getAmount() <= 0 || capacityMb <= 0) {
            return;
        }
        float fraction = Math.max(0.0F, Math.min(1.0F, (float) stack.getAmount() / (float) capacityMb));
        float surfaceY = minY + fraction * (maxY - minY);
        if (surfaceY <= minY) {
            return;
        }
        var fluid = stack.getFluid();
        var visual = MoltaFluidVisuals.resolve(stack);
        Identifier texture = visual.stillTexture();
        int tint = visual.argbTint();
        int alpha = (tint >>> 24) & 0xFF;
        int red = (tint >>> 16) & 0xFF;
        int green = (tint >>> 8) & 0xFF;
        int blue = tint & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        int light = isGlowing(BuiltInRegistries.FLUID.getKey(fluid)) ? FULL_BRIGHT : packedLight;

        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                .get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, texture));
        int sideRed = (int) (red * 0.75F);
        int sideGreen = (int) (green * 0.75F);
        int sideBlue = (int) (blue * 0.75F);
        int finalAlpha = alpha;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
                (pose, consumer) -> {
                    quad(pose, consumer, sprite, red, green, blue, finalAlpha, light, 0.0F, 1.0F, 0.0F,
                            minX, surfaceY, minZ, maxX, surfaceY, minZ, maxX, surfaceY, maxZ, minX, surfaceY, maxZ);
                    quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, finalAlpha, light, 0.0F, 0.0F, -1.0F,
                            minX, minY, minZ, minX, surfaceY, minZ, maxX, surfaceY, minZ, maxX, minY, minZ);
                    quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, finalAlpha, light, 0.0F, 0.0F, 1.0F,
                            minX, minY, maxZ, maxX, minY, maxZ, maxX, surfaceY, maxZ, minX, surfaceY, maxZ);
                    quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, finalAlpha, light, -1.0F, 0.0F, 0.0F,
                            minX, minY, minZ, minX, minY, maxZ, minX, surfaceY, maxZ, minX, surfaceY, minZ);
                    quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, finalAlpha, light, 1.0F, 0.0F, 0.0F,
                            maxX, minY, maxZ, maxX, minY, minZ, maxX, surfaceY, minZ, maxX, surfaceY, maxZ);
                });
    }

    /**
     * Same as {@link #submitFluidBox}, but the box is authored in the
     * machine's north-facing model frame and rotated to {@code facing}
     * around the controller block centre, matching
     * {@code GeoVoxelShapeLoader.rotateCW}.
     */
    public static void submitFluidBoxRotated(PoseStack poseStack, SubmitNodeCollector collector,
            MoltaFluidStack stack, int capacityMb, float minX, float minY, float maxY,
            float minZ, float maxX, float maxZ, int packedLight, Direction facing) {
        float rx0 = minX;
        float rz0 = minZ;
        float rx1 = maxX;
        float rz1 = maxZ;
        if (facing != null) {
            switch (facing) {
                case EAST -> {
                    rx0 = 1.0F - maxZ;
                    rx1 = 1.0F - minZ;
                    rz0 = minX;
                    rz1 = maxX;
                }
                case SOUTH -> {
                    rx0 = 1.0F - maxX;
                    rx1 = 1.0F - minX;
                    rz0 = 1.0F - maxZ;
                    rz1 = 1.0F - minZ;
                }
                case WEST -> {
                    rx0 = minZ;
                    rx1 = maxZ;
                    rz0 = 1.0F - maxX;
                    rz1 = 1.0F - minX;
                }
                default -> {
                }
            }
        }
        submitFluidBox(poseStack, collector, stack, capacityMb, rx0, minY, maxY, rz0, rx1, rz1, packedLight);
    }

    private static boolean isGlowing(Identifier fluidId) {
        if (fluidId == null) {
            return false;
        }
        if (MoltaFluids.isLavaId(fluidId)) {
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
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(pose, normalX, normalY, normalZ);
    }
}
