package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeVisual;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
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
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import com.kuronami.molta.neoforge.adapter.NeoFluidConverters;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaTransfer;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Fluid column inside a windowed straight pipe run. Only straight runs
 * ({@code STRAIGHT_X / Y / Z}) draw, inside the glass window bounds
 * (inner {@code 5.1..10.9} px across, {@code 2.5..13.5} px along the run).
 * Hot fluids (temperature at least 800, e.g. lava and molten metals) are
 * drawn full-bright so they glow through the window; cooler fluids use
 * the packed world light at the pipe.
 */
public class FluidPipeRenderer<T extends FluidPipeBlockEntity> implements BlockEntityRenderer<T> {
    private static final int FULL_BRIGHT = 15728880;
    private static final float INNER_MIN = 5.1F / 16.0F;
    private static final float INNER_MAX = 10.9F / 16.0F;
    private static final float RUN_MIN = 2.5F / 16.0F;
    private static final float RUN_MAX = 13.5F / 16.0F;

    public FluidPipeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void render(T be, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        var state = be.getBlockState();
        if (!state.getValue(AbstractPipeBlock.WINDOWED)) {
            return;
        }
        MoltaFluidStack fluid = be.getRenderFluid();
        if (fluid == null || fluid.isEmpty() || fluid.getAmount() <= 0) {
            return;
        }
        PipeVisual visual = state.getValue(AbstractPipeBlock.SHAPE);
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

        var extensions = IClientFluidTypeExtensions.of(fluid.getFluid());
        var neoFluid = NeoFluidConverters.toNeo(fluid);
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(extensions.getStillTexture(neoFluid));
        int tint = extensions.getTintColor(neoFluid);
        int alpha = (tint >>> 24) & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        int red = (tint >>> 16) & 0xFF;
        int green = (tint >>> 8) & 0xFF;
        int blue = tint & 0xFF;

        boolean hot = MoltaTransfer.get().getFluidTemperature(fluid) >= 800;
        int light = hot ? FULL_BRIGHT : packedLight;

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose poseState = pose.last();
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        // Six outward faces (same winding as the tank flange boxes).
        quad(poseState, consumer, red, green, blue, alpha, light, 0.0F, 0.0F, -1.0F,
                x0, y0, z0, u0, v0, x0, y1, z0, u0, v1, x1, y1, z0, u1, v1, x1, y0, z0, u1, v0);
        quad(poseState, consumer, red, green, blue, alpha, light, 0.0F, 0.0F, 1.0F,
                x0, y0, z1, u0, v0, x1, y0, z1, u1, v0, x1, y1, z1, u1, v1, x0, y1, z1, u0, v1);
        quad(poseState, consumer, red, green, blue, alpha, light, -1.0F, 0.0F, 0.0F,
                x0, y0, z0, u0, v0, x0, y0, z1, u1, v0, x0, y1, z1, u1, v1, x0, y1, z0, u0, v1);
        quad(poseState, consumer, red, green, blue, alpha, light, 1.0F, 0.0F, 0.0F,
                x1, y0, z1, u0, v0, x1, y0, z0, u1, v0, x1, y1, z0, u1, v1, x1, y1, z1, u0, v1);
        quad(poseState, consumer, red, green, blue, alpha, light, 0.0F, 1.0F, 0.0F,
                x0, y1, z0, u0, v0, x1, y1, z0, u1, v0, x1, y1, z1, u1, v1, x0, y1, z1, u0, v1);
        quad(poseState, consumer, red, green, blue, alpha, light, 0.0F, -1.0F, 0.0F,
                x0, y0, z0, u0, v0, x0, y0, z1, u1, v0, x1, y0, z1, u1, v1, x1, y0, z0, u1, v0);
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
