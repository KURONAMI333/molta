package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.logic.SpoutSurfaceLogic;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.client.MoltaFluidVisuals;
import com.kuronami.molta.transfer.MoltaFluidStack;

/**
 * Full-bright falling column under the spout nozzle while a batch pour
 * runs: a 4 px square stream from the nozzle tip down to the target
 * block top, UV-scrolling downward.
 */
public class MoltenSpoutRenderer implements BlockEntityRenderer<MoltenSpoutBlockEntity, MoltenSpoutRenderer.State> {
    private static final int FULL_BRIGHT = 15728880;
    private static final int SEGMENTS = 12;

    public static class State extends BlockEntityRenderState {
        boolean visible;
        int distance;
        float bottomY;
        Identifier fluidTexture;
        int red;
        int green;
        int blue;
        int alpha;
        float scroll;
    }

    public MoltenSpoutRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MoltenSpoutBlockEntity be, State state, float partialTick,
            Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(be, state, breakProgress);
        state.visible = false;
        if (!be.isPouring()) {
            return;
        }
        MoltaFluidStack fluid = be.getRenderFluid();
        if (fluid == null || fluid.isEmpty() || be.getTargetPos() == null) {
            return;
        }
        state.distance = Math.max(1, be.getPourDistance());
        state.bottomY = SpoutSurfaceLogic.streamBottomY(state.distance, resolveClientSurfaceY(be));
        var visual = MoltaFluidVisuals.resolve(fluid);
        Identifier flowTex = visual.flowTexture();
        state.fluidTexture = flowTex != null ? flowTex : visual.stillTexture();
        int tint = visual.argbTint();
        int alpha = (tint >>> 24) & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        state.red = (tint >>> 16) & 0xFF;
        state.green = (tint >>> 8) & 0xFF;
        state.blue = tint & 0xFF;
        state.alpha = alpha;
        float time = be.getLevel() != null ? be.getLevel().getGameTime() + partialTick : partialTick;
        state.scroll = time * 0.08F;
        state.visible = true;
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(MoltenSpoutBlockEntity be) {
        var pos = be.getBlockPos();
        int drop = Math.max(1, be.getPourDistance());
        return new AABB(pos.getX(), pos.getY() - drop, pos.getZ(),
                pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0).inflate(1.0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (!state.visible) {
            return;
        }
        float topY = 1.5F / 16.0F;
        float bottomY = state.bottomY;
        float x0 = 6.0F / 16.0F;
        float x1 = 10.0F / 16.0F;
        float z0 = 6.0F / 16.0F;
        float z1 = 10.0F / 16.0F;
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                .get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, state.fluidTexture));
        submitNodeCollector.submitCustomGeometry(poseStack,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (pose, consumer) -> {
                    int red = state.red;
                    int green = state.green;
                    int blue = state.blue;
                    int alpha = state.alpha;
                    // North and south faces.
                    wall(pose, consumer, sprite, red, green, blue, alpha, topY, bottomY, state.scroll,
                            x0, z0, x1, z0, 0.0F, 0.0F, -1.0F);
                    wall(pose, consumer, sprite, red, green, blue, alpha, topY, bottomY, state.scroll,
                            x1, z1, x0, z1, 0.0F, 0.0F, 1.0F);
                    // West and east faces.
                    wall(pose, consumer, sprite, red, green, blue, alpha, topY, bottomY, state.scroll,
                            x0, z1, x0, z0, -1.0F, 0.0F, 0.0F);
                    wall(pose, consumer, sprite, red, green, blue, alpha, topY, bottomY, state.scroll,
                            x1, z0, x1, z1, 1.0F, 0.0F, 0.0F);
                });
    }

    /**
     * Recomputes the target's fluid surface on the client when the target
     * chunk is loaded so the stream follows live fill changes; otherwise uses
     * the server-synced value.
     */
    private static float resolveClientSurfaceY(MoltenSpoutBlockEntity be) {
        if (be.getLevel() != null && be.getTargetPos() != null
                && be.getLevel().isLoaded(be.getTargetPos())) {
            return MoltenSpoutBlockEntity.resolveTargetSurfaceY(be.getLevel(), be.getTargetPos());
        }
        return be.getTargetSurfaceY();
    }

    private static float wrap(float value) {
        return value - (float) Math.floor(value);
    }

    private static void wall(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int red, int green, int blue, int alpha, float topY, float bottomY, float scroll,
            float ax, float az, float bx, float bz, float nx, float ny, float nz) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) i / SEGMENTS;
            float a1 = (float) (i + 1) / SEGMENTS;
            float yTop = topY + (bottomY - topY) * a0;
            float yBot = topY + (bottomY - topY) * a1;
            float sv0 = wrap(a0 - scroll);
            float sv1 = Math.min(1.0F, sv0 + (1.0F / SEGMENTS));
            float vv0 = v0 + sv0 * (v1 - v0);
            float vv1 = v0 + sv1 * (v1 - v0);
            vertex(pose, consumer, red, green, blue, alpha, nx, ny, nz, ax, yTop, az, u0, vv0);
            vertex(pose, consumer, red, green, blue, alpha, nx, ny, nz, bx, yTop, bz, u1, vv0);
            vertex(pose, consumer, red, green, blue, alpha, nx, ny, nz, bx, yBot, bz, u1, vv1);
            vertex(pose, consumer, red, green, blue, alpha, nx, ny, nz, ax, yBot, az, u0, vv1);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, int red, int green, int blue,
            int alpha, float nx, float ny, float nz, float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(FULL_BRIGHT)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(pose, nx, ny, nz);
    }
}
