package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.logic.SpoutSurfaceLogic;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.client.MoltaFluidVisuals;
import com.kuronami.molta.transfer.MoltaFluidStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Full-bright falling column under the spout nozzle while a batch pour
 * runs: a 4 px square stream from the nozzle tip down to the target
 * block top, UV-scrolling downward.
 */
public class MoltenSpoutRenderer implements BlockEntityRenderer<MoltenSpoutBlockEntity> {
    private static final int FULL_BRIGHT = 15728880;
    private static final int SEGMENTS = 12;

    public MoltenSpoutRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRenderOffScreen(MoltenSpoutBlockEntity blockEntity) {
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
    public void render(MoltenSpoutBlockEntity be, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!be.isPouring()) {
            return;
        }
        MoltaFluidStack fluid = be.getRenderFluid();
        if (fluid == null || fluid.isEmpty() || be.getTargetPos() == null) {
            return;
        }
        int distance = Math.max(1, be.getPourDistance());
        float topY = 1.5F / 16.0F;
        float bottomY = SpoutSurfaceLogic.streamBottomY(distance, resolveClientSurfaceY(be));
        float x0 = 6.0F / 16.0F;
        float x1 = 10.0F / 16.0F;
        float z0 = 6.0F / 16.0F;
        float z1 = 10.0F / 16.0F;

        var visual = MoltaFluidVisuals.resolve(fluid);
        var flowTex = visual.flowTexture();
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(flowTex != null ? flowTex : visual.stillTexture());
        int tint = visual.argbTint();
        int alpha = (tint >>> 24) & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        int red = (tint >>> 16) & 0xFF;
        int green = (tint >>> 8) & 0xFF;
        int blue = tint & 0xFF;

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose poseState = pose.last();
        float time = be.getLevel() != null ? be.getLevel().getGameTime() + partialTick : partialTick;
        float scroll = time * 0.08F;

        // North and south faces.
        wall(poseState, consumer, sprite, red, green, blue, alpha, topY, bottomY, scroll,
                x0, z0, x1, z0, 0.0F, 0.0F, -1.0F);
        wall(poseState, consumer, sprite, red, green, blue, alpha, topY, bottomY, scroll,
                x1, z1, x0, z1, 0.0F, 0.0F, 1.0F);
        // West and east faces.
        wall(poseState, consumer, sprite, red, green, blue, alpha, topY, bottomY, scroll,
                x0, z1, x0, z0, -1.0F, 0.0F, 0.0F);
        wall(poseState, consumer, sprite, red, green, blue, alpha, topY, bottomY, scroll,
                x1, z0, x1, z1, 1.0F, 0.0F, 0.0F);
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
        Vector4f position = new Vector4f(x, y, z, 1.0F).mul(pose.pose());
        Vector3f normal = new Vector3f(nx, ny, nz).mul(pose.normal());
        consumer.vertex(position.x, position.y, position.z)
                .color(red, green, blue, alpha)
                .uv(u, v)
                .uv2(FULL_BRIGHT)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .normal(normal.x, normal.y, normal.z).endVertex();
    }
}
