package com.kuronami.molta.client;

import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Draws the buffered fluid inside a windowed fluid pipe. The column spans
 * 4.45..11.55 sixteenths, rises with the fill fraction, and reaches into
 * every connected arm. Molten fluids and lava glow at full brightness.
 */
public final class FluidPipeContentRenderer implements BlockEntityRenderer<FluidPipeBlockEntity> {

    private static final float MIN = 4.45F / 16.0F;
    private static final float MAX = 11.55F / 16.0F;

    private static final int FACE_DOWN = 1;
    private static final int FACE_UP = 2;
    private static final int FACE_NORTH = 4;
    private static final int FACE_SOUTH = 8;
    private static final int FACE_WEST = 16;
    private static final int FACE_EAST = 32;
    private static final int FACE_ALL = FACE_DOWN | FACE_UP | FACE_NORTH | FACE_SOUTH
            | FACE_WEST | FACE_EAST;

    public FluidPipeContentRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(FluidPipeBlockEntity pipe, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = pipe.getBlockState();
        if (!state.hasProperty(CastIronFluidPipeBlock.WINDOWED)
                || !state.getValue(CastIronFluidPipeBlock.WINDOWED)) {
            return;
        }
        FluidStack stack = pipe.getTank().getFluid();
        if (stack.isEmpty() || stack.getAmount() <= 0) {
            return;
        }
        float fraction = Math.max(0.0F, Math.min(1.0F,
                (float) stack.getAmount() / (float) FluidPipeBlockEntity.CAPACITY_MB));
        Fluid fluid = stack.getFluid();
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid);
        ResourceLocation texture = extensions.getStillTexture(stack);
        int tint = extensions.getTintColor(stack);
        String path = BuiltInRegistries.FLUID.getKey(fluid).getPath();
        boolean glowing = path.contains("lava") || path.contains("molten");
        boolean steam = path.contains("steam");
        int tintAlpha = (tint >>> 24) & 0xFF;
        int rgb = tint & 0xFFFFFF;
        if (steam) {
            rgb = 0xF2F2F2;
        }
        int alpha;
        if (glowing) {
            alpha = Math.round(255.0F * 0.96F);
        } else if (steam) {
            alpha = 160;
        } else {
            alpha = tintAlpha == 0 ? 200 : Math.min(tintAlpha, 210);
            if (path.contains("water")) {
                alpha = Math.min(alpha, 190);
            }
        }
        int sideColor = (alpha << 24) | rgb;
        int topColor = (alpha << 24) | lighten(rgb);
        int light = glowing ? LightTexture.FULL_BRIGHT : packedLight;
        float top = MIN + (MAX - MIN) * (0.25F + 0.75F * fraction);

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(texture);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));

        int coreFaces = FACE_ALL;
        for (Direction direction : Direction.values()) {
            if (connected(state, direction)) {
                coreFaces &= ~faceOf(direction);
            }
        }
        box(poseStack, consumer, sprite, MIN, MIN, MIN, MAX, top, MAX, sideColor, topColor, light, glowing, coreFaces);

        if (connected(state, Direction.NORTH)) {
            box(poseStack, consumer, sprite, MIN, MIN, 0.0F, MAX, top, MIN, sideColor, topColor, light, glowing,
                    FACE_ALL & ~(FACE_NORTH | FACE_SOUTH));
        }
        if (connected(state, Direction.SOUTH)) {
            box(poseStack, consumer, sprite, MIN, MIN, MAX, MAX, top, 1.0F, sideColor, topColor, light, glowing,
                    FACE_ALL & ~(FACE_NORTH | FACE_SOUTH));
        }
        if (connected(state, Direction.WEST)) {
            box(poseStack, consumer, sprite, 0.0F, MIN, MIN, MIN, top, MAX, sideColor, topColor, light, glowing,
                    FACE_ALL & ~(FACE_WEST | FACE_EAST));
        }
        if (connected(state, Direction.EAST)) {
            box(poseStack, consumer, sprite, MAX, MIN, MIN, 1.0F, top, MAX, sideColor, topColor, light, glowing,
                    FACE_ALL & ~(FACE_WEST | FACE_EAST));
        }
        if (connected(state, Direction.DOWN)) {
            box(poseStack, consumer, sprite, MIN, 0.0F, MIN, MAX, MIN, MAX, sideColor, topColor, light, glowing,
                    FACE_ALL & ~(FACE_DOWN | FACE_UP));
        }
        if (connected(state, Direction.UP)) {
            box(poseStack, consumer, sprite, MIN, MAX, MIN, MAX, 1.0F, MAX, sideColor, topColor, light, glowing,
                    FACE_ALL & ~(FACE_DOWN | FACE_UP));
        }
    }

    private static int lighten(int rgb) {
        int r = Math.min(255, ((rgb >>> 16) & 0xFF) + 32);
        int g = Math.min(255, ((rgb >>> 8) & 0xFF) + 32);
        int b = Math.min(255, (rgb & 0xFF) + 32);
        return (r << 16) | (g << 8) | b;
    }

    private static boolean connected(BlockState state, Direction direction) {
        return state.getValue(AbstractPipeBlock.property(direction)) != PipeConnection.NONE;
    }

    private static int faceOf(Direction direction) {
        return switch (direction) {
            case DOWN -> FACE_DOWN;
            case UP -> FACE_UP;
            case NORTH -> FACE_NORTH;
            case SOUTH -> FACE_SOUTH;
            case WEST -> FACE_WEST;
            case EAST -> FACE_EAST;
        };
    }

    private static void box(PoseStack poseStack, VertexConsumer consumer, TextureAtlasSprite sprite,
            float x0, float y0, float z0, float x1, float y1, float z1,
            int sideColor, int topColor, int light, boolean glowing, int faceMask) {
        if ((faceMask & FACE_DOWN) != 0) {
            quad(poseStack, consumer, sprite,
                    new float[]{x0, x1, x1, x0}, new float[]{y0, y0, y0, y0},
                    new float[]{z0, z0, z1, z1}, 0.0F, -1.0F, 0.0F, sideColor, light, glowing);
        }
        if ((faceMask & FACE_UP) != 0) {
            quad(poseStack, consumer, sprite,
                    new float[]{x0, x1, x1, x0}, new float[]{y1, y1, y1, y1},
                    new float[]{z1, z1, z0, z0}, 0.0F, 1.0F, 0.0F, topColor, light, glowing);
        }
        if ((faceMask & FACE_NORTH) != 0) {
            quad(poseStack, consumer, sprite,
                    new float[]{x1, x0, x0, x1}, new float[]{y0, y0, y1, y1},
                    new float[]{z0, z0, z0, z0}, 0.0F, 0.0F, -1.0F, sideColor, light, glowing);
        }
        if ((faceMask & FACE_SOUTH) != 0) {
            quad(poseStack, consumer, sprite,
                    new float[]{x0, x1, x1, x0}, new float[]{y0, y0, y1, y1},
                    new float[]{z1, z1, z1, z1}, 0.0F, 0.0F, 1.0F, sideColor, light, glowing);
        }
        if ((faceMask & FACE_WEST) != 0) {
            quad(poseStack, consumer, sprite,
                    new float[]{x0, x0, x0, x0}, new float[]{y0, y0, y1, y1},
                    new float[]{z0, z1, z1, z0}, -1.0F, 0.0F, 0.0F, sideColor, light, glowing);
        }
        if ((faceMask & FACE_EAST) != 0) {
            quad(poseStack, consumer, sprite,
                    new float[]{x1, x1, x1, x1}, new float[]{y0, y0, y1, y1},
                    new float[]{z1, z0, z0, z1}, 1.0F, 0.0F, 0.0F, sideColor, light, glowing);
        }
    }

    private static void quad(PoseStack poseStack, VertexConsumer consumer, TextureAtlasSprite sprite,
            float[] x, float[] y, float[] z,
            float normalX, float normalY, float normalZ, int color, int light, boolean glowing) {
        float nx = glowing ? 0.0F : normalX;
        float ny = glowing ? 1.0F : normalY;
        float nz = glowing ? 0.0F : normalZ;
        PoseStack.Pose pose = poseStack.last();
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float[] u = {u0, u1, u1, u0};
        float[] v = {v0, v0, v1, v1};
        for (int i = 0; i < 4; i++) {
            consumer.addVertex(pose, x[i], y[i], z[i])
                    .setColor((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF,
                            (color >> 24) & 0xFF)
                    .setUv(u[i], v[i])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }
}
