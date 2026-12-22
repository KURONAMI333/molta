package com.kuronami.molta.client;

import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import com.kuronami.molta.neoforge.adapter.NeoFluidConverters;
import com.kuronami.molta.transfer.MoltaFluidStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Draws the fluid surface inside the tank wall (1px inset) for the whole
 * structure. Only the controller renders; parts return immediately.
 */
public class TankRenderer implements BlockEntityRenderer<CastIronTankBlockEntity> {
    private static final float MARGIN = 3.10F / 16.0F;
    private static final float BASE_MARGIN = 6.05F / 16.0F;
    private static final float TOP_MARGIN = 5.05F / 16.0F;
    private static final int FULL_BRIGHT = 15728880;

    public TankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CastIronTankBlockEntity be, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!be.isController()) {
            return;
        }
        renderPipeFlanges(be, pose, buffer, packedLight);
        MoltaFluidStack stack = be.getCombinedFluid();
        if (stack.isEmpty() || stack.getAmount() <= 0) {
            return;
        }
        int capacity = be.getCapacityMb();
        if (capacity <= 0) {
            return;
        }
        Fluid fluid = stack.getFluid();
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
        int sideRed = (int) (red * 0.92F);
        int sideGreen = (int) (green * 0.92F);
        int sideBlue = (int) (blue * 0.92F);

        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        // Top surface.
        quad(poseState, consumer, sprite, red, green, blue, alpha, FULL_BRIGHT, v1, 0.0F, 1.0F, 0.0F,
                x0, surfaceY, z0, x1, surfaceY, z0, x1, surfaceY, z1, x0, surfaceY, z1);
        // Side walls tiled every 1.0 block so the texture keeps 1:1 density vertically.
        for (float segY = y0; segY < surfaceY; ) {
            float segTop = Math.min(segY + 1.0F, surfaceY);
            float dh = segTop - segY;
            float vTop = v0 + (v1 - v0) * dh;
            // North winding runs BL,TL,TR,BR, so pass UVs per-vertex to keep v vertical.
            quadUVs(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT,
                    0.0F, 0.0F, -1.0F,
                    x0, segY, z0, sprite.getU0(), v0,
                    x0, segTop, z0, sprite.getU0(), vTop,
                    x1, segTop, z0, sprite.getU1(), vTop,
                    x1, segY, z0, sprite.getU1(), v0);
            quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT, vTop,
                    0.0F, 0.0F, 1.0F,
                    x0, segY, z1, x1, segY, z1, x1, segTop, z1, x0, segTop, z1);
            quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT, vTop,
                    -1.0F, 0.0F, 0.0F,
                    x0, segY, z0, x0, segY, z1, x0, segTop, z1, x0, segTop, z0);
            quad(poseState, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT, vTop,
                    1.0F, 0.0F, 0.0F,
                    x1, segY, z1, x1, segY, z0, x1, segTop, z0, x1, segTop, z1);
            segY = segTop;
        }
    }

    /** Bridges the 1px gap between the inset tank wall and a connected pipe on each segment face. */
    private void renderPipeFlanges(CastIronTankBlockEntity be, PoseStack pose,
            MultiBufferSource buffer, int packedLight) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        int width = be.getWidth();
        int height = be.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath("molta", "block/cast_iron_fluid_pipe_flange"));
        VertexConsumer consumer = buffer.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose poseState = pose.last();
        BlockPos base = be.getBlockPos();
        float v1 = sprite.getV1();
        for (int dy = 0; dy < height; dy++) {
            for (int cx = 0; cx < width; cx++) {
                for (int cz = 0; cz < width; cz++) {
                    for (Direction dir : new Direction[] {Direction.NORTH, Direction.SOUTH,
                            Direction.WEST, Direction.EAST}) {
                        if ((dir == Direction.NORTH && cz != 0) || (dir == Direction.SOUTH && cz != width - 1)
                                || (dir == Direction.WEST && cx != 0) || (dir == Direction.EAST && cx != width - 1)) {
                            continue;
                        }
                        BlockPos tankCell = base.offset(cx, dy, cz);
                        BlockPos neighborPos = tankCell.relative(dir);
                        BlockState neighborState = level.getBlockState(neighborPos);
                        if (!(neighborState.getBlock() instanceof AbstractPipeBlock)
                                || neighborState.getValue(AbstractPipeBlock.property(dir.getOpposite()))
                                        == PipeConnection.NONE) {
                            continue;
                        }
                        float y0 = dy + 3.5F / 16.0F;
                        float y1 = dy + 12.5F / 16.0F;
                        float bx0;
                        float bx1;
                        float bz0;
                        float bz1;
                        switch (dir) {
                            case NORTH -> {
                                bx0 = cx + 3.5F / 16.0F;
                                bx1 = cx + 12.5F / 16.0F;
                                bz0 = cz;
                                bz1 = cz + 1.0F / 16.0F;
                            }
                            case SOUTH -> {
                                bx0 = cx + 3.5F / 16.0F;
                                bx1 = cx + 12.5F / 16.0F;
                                bz0 = cz + 15.0F / 16.0F;
                                bz1 = cz + 1.0F;
                            }
                            case WEST -> {
                                bx0 = cx;
                                bx1 = cx + 1.0F / 16.0F;
                                bz0 = cz + 3.5F / 16.0F;
                                bz1 = cz + 12.5F / 16.0F;
                            }
                            default -> {
                                bx0 = cx + 15.0F / 16.0F;
                                bx1 = cx + 1.0F;
                                bz0 = cz + 3.5F / 16.0F;
                                bz1 = cz + 12.5F / 16.0F;
                            }
                        }
                        int cellLight = LevelRenderer.getLightColor(level, tankCell);
                        flangeBox(poseState, consumer, sprite, cellLight, v1, bx0, y0, bz0, bx1, y1, bz1);
                    }
                }
            }
        }
    }

    private void flangeBox(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int light, float v1, float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(pose, consumer, sprite, 255, 255, 255, 255, light, v1, 0.0F, 0.0F, -1.0F,
                x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(pose, consumer, sprite, 255, 255, 255, 255, light, v1, 0.0F, 0.0F, 1.0F,
                x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(pose, consumer, sprite, 255, 255, 255, 255, light, v1, -1.0F, 0.0F, 0.0F,
                x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(pose, consumer, sprite, 255, 255, 255, 255, light, v1, 1.0F, 0.0F, 0.0F,
                x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        quad(pose, consumer, sprite, 255, 255, 255, 255, light, v1, 0.0F, 1.0F, 0.0F,
                x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(pose, consumer, sprite, 255, 255, 255, 255, light, v1, 0.0F, -1.0F, 0.0F,
                x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    }

    private void quad(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int red, int green, int blue, int alpha, int light, float vTop,
            float normalX, float normalY, float normalZ,
            float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        quadUVs(pose, consumer, sprite, red, green, blue, alpha, light, normalX, normalY, normalZ,
                ax, ay, az, u0, v0, bx, by, bz, u1, v0, cx, cy, cz, u1, vTop, dx, dy, dz, u0, vTop);
    }

    private void quadUVs(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int red, int green, int blue, int alpha, int light,
            float normalX, float normalY, float normalZ,
            float ax, float ay, float az, float au, float av,
            float bx, float by, float bz, float bu, float bv,
            float cx, float cy, float cz, float cu, float cv,
            float dx, float dy, float dz, float du, float dv) {
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, ax, ay, az, au, av);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, bx, by, bz, bu, bv);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, cx, cy, cz, cu, cv);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, dx, dy, dz, du, dv);
    }

    private void vertex(PoseStack.Pose pose, VertexConsumer consumer, int red, int green, int blue, int alpha,
            int light, float normalX, float normalY, float normalZ, float x, float y, float z, float u, float v) {
        Vector4f position = new Vector4f(x, y, z, 1.0F).mul(pose.pose());
        Vector3f normal = new Vector3f(normalX, normalY, normalZ).mul(pose.normal());
        consumer.addVertex(position.x, position.y, position.z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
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
