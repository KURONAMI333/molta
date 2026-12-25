package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.logic.MoltenTroughLogic;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.client.MoltaFluidVisuals;
import com.kuronami.molta.transfer.MoltaFluidStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Full-bright fluid surface inside the trough channel: a centre slab plus
 * a short arm toward each OPEN side, UV-scrolling along the flow. The
 * surface sits above the static model layer so the two never z-fight.
 */
public class MoltenTroughRenderer implements BlockEntityRenderer<MoltenTroughBlockEntity> {
    private static final int FULL_BRIGHT = 15728880;
    private static final int SEGMENTS = 12;

    public MoltenTroughRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void render(MoltenTroughBlockEntity be, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        MoltaFluidStack fluid = be.getRenderFluid();
        if (fluid == null || fluid.isEmpty() || fluid.getAmount() <= 0) {
            return;
        }
        float fraction = Math.max(0.0F, Math.min(1.0F,
                (float) fluid.getAmount() / (float) MoltenTroughLogic.TROUGH_CAPACITY_MB));
        float y = (2.8F + fraction * (7.2F - 2.8F)) / 16.0F;
        if (be.isFlowHoldActive()) {
            y = Math.max(y, 2.8F / 16.0F);
        }

        var visual = MoltaFluidVisuals.resolve(fluid);
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(visual.stillTexture());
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

        var state = be.getBlockState();
        // Centre slab.
        topQuad(poseState, consumer, sprite, red, green, blue, alpha, y,
                3.0F / 16.0F, 3.0F / 16.0F, 13.0F / 16.0F, 13.0F / 16.0F, true, time * 0.015F);
        // Arms toward open sides, scrolling outward.
        if (state.getValue(MoltenTroughBlock.NORTH).allowsFlow()) {
            topQuad(poseState, consumer, sprite, red, green, blue, alpha, y,
                    3.0F / 16.0F, 0.0F, 13.0F / 16.0F, 3.0F / 16.0F, false, -time * 0.015F);
        }
        if (state.getValue(MoltenTroughBlock.SOUTH).allowsFlow()) {
            topQuad(poseState, consumer, sprite, red, green, blue, alpha, y,
                    3.0F / 16.0F, 13.0F / 16.0F, 13.0F / 16.0F, 1.0F, false, time * 0.015F);
        }
        if (state.getValue(MoltenTroughBlock.WEST).allowsFlow()) {
            topQuad(poseState, consumer, sprite, red, green, blue, alpha, y,
                    0.0F, 3.0F / 16.0F, 3.0F / 16.0F, 13.0F / 16.0F, true, -time * 0.015F);
        }
        if (state.getValue(MoltenTroughBlock.EAST).allowsFlow()) {
            topQuad(poseState, consumer, sprite, red, green, blue, alpha, y,
                    13.0F / 16.0F, 3.0F / 16.0F, 1.0F, 13.0F / 16.0F, true, time * 0.015F);
        }
    }

    private static float wrap(float value) {
        return value - (float) Math.floor(value);
    }

    private static void topQuad(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
            int red, int green, int blue, int alpha, float y,
            float x0, float z0, float x1, float z1, boolean scrollX, float scroll) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) i / SEGMENTS;
            float a1 = (float) (i + 1) / SEGMENTS;
            float ax0 = scrollX ? x0 + (x1 - x0) * a0 : x0;
            float ax1 = scrollX ? x0 + (x1 - x0) * a1 : x1;
            float az0 = scrollX ? z0 : z0 + (z1 - z0) * a0;
            float az1 = scrollX ? z1 : z0 + (z1 - z0) * a1;
            float su0 = scrollX ? wrap(a0 - scroll) : 0.0F;
            float su1 = scrollX ? Math.min(1.0F, su0 + (1.0F / SEGMENTS)) : 1.0F;
            float sv0 = scrollX ? 0.0F : wrap(a0 - scroll);
            float sv1 = scrollX ? 1.0F : Math.min(1.0F, sv0 + (1.0F / SEGMENTS));
            float uu0 = u0 + su0 * (u1 - u0);
            float uu1 = u0 + su1 * (u1 - u0);
            float vv0 = v0 + sv0 * (v1 - v0);
            float vv1 = v0 + sv1 * (v1 - v0);
            vertex(pose, consumer, red, green, blue, alpha, ax0, y, az0, uu0, vv0);
            vertex(pose, consumer, red, green, blue, alpha, ax1, y, az0, uu1, vv0);
            vertex(pose, consumer, red, green, blue, alpha, ax1, y, az1, uu1, vv1);
            vertex(pose, consumer, red, green, blue, alpha, ax0, y, az1, uu0, vv1);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, int red, int green, int blue,
            int alpha, float x, float y, float z, float u, float v) {
        Vector4f position = new Vector4f(x, y, z, 1.0F).mul(pose.pose());
        Vector3f normal = new Vector3f(0.0F, 1.0F, 0.0F).mul(pose.normal());
        consumer.addVertex(position.x, position.y, position.z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(FULL_BRIGHT)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(normal.x, normal.y, normal.z);
    }

    @Override
    public boolean shouldRenderOffScreen(MoltenTroughBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(MoltenTroughBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
