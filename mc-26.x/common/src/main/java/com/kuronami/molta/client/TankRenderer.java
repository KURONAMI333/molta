package com.kuronami.molta.client;

import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;

/**
 * Draws the fluid surface inside the tank wall (1px inset) for the whole
 * structure. Only the controller renders; parts return immediately.
 */
public class TankRenderer implements BlockEntityRenderer<CastIronTankBlockEntity, TankRenderer.State> {
    private static final float MARGIN = 3.10F / 16.0F;
    private static final float BASE_MARGIN = 6.05F / 16.0F;
    private static final float TOP_MARGIN = 5.05F / 16.0F;
    private static final int FULL_BRIGHT = 15728880;

    public static class State extends BlockEntityRenderState {
        boolean controller;
        boolean hasFluid;
        Identifier fluidTexture;
        int red;
        int green;
        int blue;
        int alpha;
        float x0;
        float x1;
        float z0;
        float z1;
        float y0;
        float surfaceY;
        final List<FlangeBox> flanges = new ArrayList<>();
    }

    static final class FlangeBox {
        final float x0;
        final float y0;
        final float z0;
        final float x1;
        final float y1;
        final float z1;
        final int light;

        FlangeBox(float x0, float y0, float z0, float x1, float y1, float z1, int light) {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            this.light = light;
        }
    }

    public TankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CastIronTankBlockEntity be, State state, float partialTick,
            Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(be, state, breakProgress);
        state.controller = be.isController();
        state.hasFluid = false;
        state.flanges.clear();
        if (!state.controller) {
            return;
        }
        extractPipeFlanges(be, state);
        MoltaFluidStack stack = be.getCombinedFluid();
        if (stack.isEmpty() || stack.getAmount() <= 0) {
            return;
        }
        int capacity = be.getCapacityMb();
        if (capacity <= 0) {
            return;
        }
        var visual = MoltaFluidVisuals.resolve(stack);
        int tint = visual.argbTint();
        int alpha = (tint >>> 24) & 0xFF;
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
        state.fluidTexture = visual.stillTexture();
        state.red = (tint >>> 16) & 0xFF;
        state.green = (tint >>> 8) & 0xFF;
        state.blue = tint & 0xFF;
        state.alpha = alpha;
        state.x0 = x0;
        state.x1 = x1;
        state.z0 = z0;
        state.z1 = z1;
        state.y0 = y0;
        state.surfaceY = surfaceY;
        state.hasFluid = true;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (!state.controller) {
            return;
        }
        if (!state.flanges.isEmpty()) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                    .get(new SpriteId(TextureAtlas.LOCATION_BLOCKS,
                            Identifier.fromNamespaceAndPath("molta", "block/cast_iron_fluid_pipe_flange")));
            submitNodeCollector.submitCustomGeometry(poseStack,
                    RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS), (pose, consumer) -> {
                        float v1 = sprite.getV1();
                        for (FlangeBox box : state.flanges) {
                            flangeBox(pose, consumer, sprite, box.light, v1,
                                    box.x0, box.y0, box.z0, box.x1, box.y1, box.z1);
                        }
                    });
        }
        if (!state.hasFluid) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                .get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, state.fluidTexture));
        submitNodeCollector.submitCustomGeometry(poseStack,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (pose, consumer) -> {
                    int red = state.red;
                    int green = state.green;
                    int blue = state.blue;
                    int alpha = state.alpha;
                    int sideRed = (int) (red * 0.92F);
                    int sideGreen = (int) (green * 0.92F);
                    int sideBlue = (int) (blue * 0.92F);
                    float v0 = sprite.getV0();
                    float v1 = sprite.getV1();
                    // Top surface.
                    quad(pose, consumer, sprite, red, green, blue, alpha, FULL_BRIGHT, v1,
                            0.0F, 1.0F, 0.0F,
                            state.x0, state.surfaceY, state.z0, state.x1, state.surfaceY, state.z0,
                            state.x1, state.surfaceY, state.z1, state.x0, state.surfaceY, state.z1);
                    // Side walls tiled every 1.0 block so the texture keeps 1:1 density vertically.
                    for (float segY = state.y0; segY < state.surfaceY; ) {
                        float segTop = Math.min(segY + 1.0F, state.surfaceY);
                        float dh = segTop - segY;
                        float vTop = v0 + (v1 - v0) * dh;
                        // North winding runs BL,TL,TR,BR, so pass UVs per-vertex to keep v vertical.
                        quadUVs(pose, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT,
                                0.0F, 0.0F, -1.0F,
                                state.x0, segY, state.z0, sprite.getU0(), v0,
                                state.x0, segTop, state.z0, sprite.getU0(), vTop,
                                state.x1, segTop, state.z0, sprite.getU1(), vTop,
                                state.x1, segY, state.z0, sprite.getU1(), v0);
                        quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT, vTop,
                                0.0F, 0.0F, 1.0F,
                                state.x0, segY, state.z1, state.x1, segY, state.z1,
                                state.x1, segTop, state.z1, state.x0, segTop, state.z1);
                        quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT, vTop,
                                -1.0F, 0.0F, 0.0F,
                                state.x0, segY, state.z0, state.x0, segY, state.z1,
                                state.x0, segTop, state.z1, state.x0, segTop, state.z0);
                        quad(pose, consumer, sprite, sideRed, sideGreen, sideBlue, alpha, FULL_BRIGHT, vTop,
                                1.0F, 0.0F, 0.0F,
                                state.x1, segY, state.z1, state.x1, segY, state.z0,
                                state.x1, segTop, state.z0, state.x1, segTop, state.z1);
                        segY = segTop;
                    }
                });
    }

    /** Collects flange boxes bridging the 1px gap between the inset tank wall and a connected pipe on each segment face. */
    private void extractPipeFlanges(CastIronTankBlockEntity be, State state) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        int width = be.getWidth();
        int height = be.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        BlockPos base = be.getBlockPos();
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
                        int cellLight = MoltaLighting.lightCoords(level, tankCell);
                        state.flanges.add(new FlangeBox(bx0, y0, bz0, bx1, y1, bz1, cellLight));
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
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(pose, normalX, normalY, normalZ);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CastIronTankBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int width = be.getWidth();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + width, pos.getY() + be.getHeight(), pos.getZ() + width);
    }
}
