package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeVisual;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.client.MoltaFluidVisuals;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaTransfer;

/**
 * Fluid column inside a windowed straight pipe run. Only straight runs
 * ({@code STRAIGHT_X / Y / Z}) draw, inside the glass window bounds
 * (inner {@code 5.1..10.9} px across, {@code 2.5..13.5} px along the run).
 * Hot fluids (temperature at least 800, e.g. lava and molten metals) are
 * drawn full-bright so they glow through the window; cooler fluids use
 * the packed world light at the pipe.
 */
public class FluidPipeRenderer<T extends FluidPipeBlockEntity>
        implements BlockEntityRenderer<T, FluidPipeRenderer.State> {
    private static final int FULL_BRIGHT = 15728880;
    private static final float INNER_MIN = 5.1F / 16.0F;
    private static final float INNER_MAX = 10.9F / 16.0F;
    private static final float RUN_MIN = 2.5F / 16.0F;
    private static final float RUN_MAX = 13.5F / 16.0F;

    public static class State extends BlockEntityRenderState {
        boolean visible;
        float x0;
        float y0;
        float z0;
        float x1;
        float y1;
        float z1;
        Identifier fluidTexture;
        int red;
        int green;
        int blue;
        int alpha;
        int light;
    }

    public FluidPipeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T be, State state, float partialTick, Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(be, state, breakProgress);
        state.visible = false;
        var blockState = be.getBlockState();
        if (!blockState.getValue(AbstractPipeBlock.WINDOWED)) {
            return;
        }
        MoltaFluidStack fluid = be.getRenderFluid();
        if (fluid == null || fluid.isEmpty() || fluid.getAmount() <= 0) {
            return;
        }
        PipeVisual visual = blockState.getValue(AbstractPipeBlock.SHAPE);
        float x0;
        float y0;
        float z0;
        float x1;
        float y1;
        float z1;
        switch (visual) {
            case STRAIGHT_X -> {
                x0 = RUN_MIN;
                x1 = RUN_MAX;
                y0 = INNER_MIN;
                y1 = INNER_MAX;
                z0 = INNER_MIN;
                z1 = INNER_MAX;
            }
            case STRAIGHT_Z -> {
                z0 = RUN_MIN;
                z1 = RUN_MAX;
                x0 = INNER_MIN;
                x1 = INNER_MAX;
                y0 = INNER_MIN;
                y1 = INNER_MAX;
            }
            case STRAIGHT_Y -> {
                y0 = RUN_MIN;
                y1 = RUN_MAX;
                x0 = INNER_MIN;
                x1 = INNER_MAX;
                z0 = INNER_MIN;
                z1 = INNER_MAX;
            }
            default -> {
                return;
            }
        }
        var fluidVisual = MoltaFluidVisuals.resolve(fluid);
        int tint = fluidVisual.argbTint();
        int alpha = (tint >>> 24) & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        boolean hot = MoltaTransfer.get().getFluidTemperature(fluid) >= 800;
        state.x0 = x0;
        state.y0 = y0;
        state.z0 = z0;
        state.x1 = x1;
        state.y1 = y1;
        state.z1 = z1;
        state.fluidTexture = fluidVisual.stillTexture();
        state.red = (tint >>> 16) & 0xFF;
        state.green = (tint >>> 8) & 0xFF;
        state.blue = tint & 0xFF;
        state.alpha = alpha;
        state.light = hot ? FULL_BRIGHT : state.lightCoords;
        state.visible = true;
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (!state.visible) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                .get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, state.fluidTexture));
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float x0 = state.x0;
        float y0 = state.y0;
        float z0 = state.z0;
        float x1 = state.x1;
        float y1 = state.y1;
        float z1 = state.z1;
        submitNodeCollector.submitCustomGeometry(poseStack,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (pose, consumer) -> {
                    int red = state.red;
                    int green = state.green;
                    int blue = state.blue;
                    int alpha = state.alpha;
                    int light = state.light;
                    // Six outward faces (same winding as the tank flange boxes).
                    quad(pose, consumer, red, green, blue, alpha, light, 0.0F, 0.0F, -1.0F,
                            x0, y0, z0, u0, v0, x0, y1, z0, u0, v1, x1, y1, z0, u1, v1, x1, y0, z0, u1, v0);
                    quad(pose, consumer, red, green, blue, alpha, light, 0.0F, 0.0F, 1.0F,
                            x0, y0, z1, u0, v0, x1, y0, z1, u1, v0, x1, y1, z1, u1, v1, x0, y1, z1, u0, v1);
                    quad(pose, consumer, red, green, blue, alpha, light, -1.0F, 0.0F, 0.0F,
                            x0, y0, z0, u0, v0, x0, y0, z1, u1, v0, x0, y1, z1, u1, v1, x0, y1, z0, u0, v1);
                    quad(pose, consumer, red, green, blue, alpha, light, 1.0F, 0.0F, 0.0F,
                            x1, y0, z1, u0, v0, x1, y0, z0, u1, v0, x1, y1, z0, u1, v1, x1, y1, z1, u0, v1);
                    quad(pose, consumer, red, green, blue, alpha, light, 0.0F, 1.0F, 0.0F,
                            x0, y1, z0, u0, v0, x1, y1, z0, u1, v0, x1, y1, z1, u1, v1, x0, y1, z1, u0, v1);
                    quad(pose, consumer, red, green, blue, alpha, light, 0.0F, -1.0F, 0.0F,
                            x0, y0, z0, u0, v0, x0, y0, z1, u1, v0, x1, y0, z1, u1, v1, x1, y0, z0, u1, v0);
                });
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer,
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

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer,
            int red, int green, int blue, int alpha, int light,
            float normalX, float normalY, float normalZ,
            float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(pose, normalX, normalY, normalZ);
    }
}
