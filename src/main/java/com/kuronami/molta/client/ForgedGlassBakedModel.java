package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.ForgedGlassConnectionLogic;
import com.kuronami.molta.registry.block.ForgedGlassBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Baked-model wrapper for forged glass: keeps the framed all-edges model for
 * items and replaces world faces with a transparent center plus only the
 * 1px iron frame edges whose neighbour is not forged glass.
 */
public class ForgedGlassBakedModel extends BakedModelWrapper<BakedModel> {
    public static final ModelProperty<int[]> EDGE_MASKS = new ModelProperty<>();

    private static final ResourceLocation CENTER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/forged_glass_center");
    private static final ResourceLocation EDGE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/forged_glass_edge");

    public ForgedGlassBakedModel(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state,
            ModelData modelData) {
        int[] masks = ForgedGlassConnectionLogic.faceMasks(
                (x, y, z) -> level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof ForgedGlassBlock,
                pos.getX(), pos.getY(), pos.getZ());
        return ModelData.builder().with(EDGE_MASKS, masks).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        if (state == null || data == null || !data.has(EDGE_MASKS)) {
            return super.getQuads(state, side, rand, data, renderType);
        }
        if (side == null) {
            return List.of();
        }
        int[] masks = data.get(EDGE_MASKS);
        if (masks == null || masks.length != ForgedGlassConnectionLogic.FACE_COUNT) {
            return super.getQuads(state, side, rand, data, renderType);
        }
        TextureAtlasSprite center = sprite(CENTER_TEXTURE);
        TextureAtlasSprite edge = sprite(EDGE_TEXTURE);
        if (center == null || edge == null) {
            return super.getQuads(state, side, rand, data, renderType);
        }
        return buildFaceQuads(side, masks[side.ordinal()], center, edge);
    }

    @Nullable
    private static TextureAtlasSprite sprite(ResourceLocation location) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return null;
        }
        return minecraft.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(location);
    }

    private static List<BakedQuad> buildFaceQuads(Direction side, int mask,
            TextureAtlasSprite center, TextureAtlasSprite edge) {
        int face = side.ordinal();
        int[] u = ForgedGlassConnectionLogic.uAxis(face);
        int[] v = ForgedGlassConnectionLogic.vAxis(face);
        float ox = 0.5F + 0.5F * side.getStepX() - 0.5F * u[0] - 0.5F * v[0];
        float oy = 0.5F + 0.5F * side.getStepY() - 0.5F * u[1] - 0.5F * v[1];
        float oz = 0.5F + 0.5F * side.getStepZ() - 0.5F * u[2] - 0.5F * v[2];

        float cu0 = center.getU0();
        float cu1 = center.getU1();
        float cv0 = center.getV0();
        float cv1 = center.getV1();
        float eu0 = edge.getU0();
        float eu1 = edge.getU1();
        float ev0 = edge.getV0();
        float edgeU = (eu1 - eu0) / 16.0F;
        float edgeV = (edge.getV1() - ev0) / 16.0F;

        List<BakedQuad> quads = new ArrayList<>(5);
        quads.add(quad(side, center, ox, oy, oz, u, v,
                0.0F, 0.0F, 1.0F, 1.0F, cu0, cv0, cu1, cv1));
        if ((mask & ForgedGlassConnectionLogic.EDGE_TOP) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    0.0F, 15.0F / 16.0F, 1.0F, 1.0F, eu0, ev0, eu1, ev0 + edgeV));
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_BOTTOM) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    0.0F, 0.0F, 1.0F, 1.0F / 16.0F, eu0, ev0, eu1, ev0 + edgeV));
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_LEFT) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    0.0F, 1.0F / 16.0F, 1.0F / 16.0F, 15.0F / 16.0F,
                    eu0 + edgeU * 2.0F, ev0, eu0 + edgeU * 3.0F, ev0 + edgeV));
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_RIGHT) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    15.0F / 16.0F, 1.0F / 16.0F, 1.0F, 15.0F / 16.0F,
                    eu1 - edgeU * 3.0F, ev0, eu1 - edgeU * 2.0F, ev0 + edgeV));
        }
        return quads;
    }

    /**
     * Emits one face-local rectangle {@code [s0..s1] x [t0..t1]} and maps the
     * given sprite UV rectangle onto it (t=0 is the bottom of the face, which
     * is the bottom of the sprite).
     */
    private static BakedQuad quad(Direction side, TextureAtlasSprite sprite,
            float ox, float oy, float oz, int[] u, int[] v,
            float s0, float t0, float s1, float t1,
            float uu0, float vv0, float uu1, float vv1) {
        QuadBakingVertexConsumer consumer = new QuadBakingVertexConsumer();
        consumer.setDirection(side);
        consumer.setSprite(sprite);
        consumer.setTintIndex(-1);
        consumer.setShade(true);
        consumer.setHasAmbientOcclusion(false);

        vertex(consumer, side, ox, oy, oz, u, v, s0, t0, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        vertex(consumer, side, ox, oy, oz, u, v, s1, t0, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        vertex(consumer, side, ox, oy, oz, u, v, s1, t1, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        vertex(consumer, side, ox, oy, oz, u, v, s0, t1, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        return consumer.bakeQuad();
    }

    private static void vertex(QuadBakingVertexConsumer consumer, Direction side,
            float ox, float oy, float oz, int[] u, int[] v,
            float s, float t, float s0, float t0, float s1, float t1,
            float uu0, float vv0, float uu1, float vv1) {
        float x = ox + s * u[0] + t * v[0];
        float y = oy + s * u[1] + t * v[1];
        float z = oz + s * u[2] + t * v[2];
        float ns = (s - s0) / (s1 - s0);
        float nt = (t - t0) / (t1 - t0);
        float texU = uu0 + ns * (uu1 - uu0);
        float texV = vv0 + (1.0F - nt) * (vv1 - vv0);
        consumer.addVertex(x, y, z)
                .setColor(1.0F, 1.0F, 1.0F, 1.0F)
                .setUv(texU, texV)
                .setUv2(0, 0)
                .setNormal(side.getStepX(), side.getStepY(), side.getStepZ());
    }
}
