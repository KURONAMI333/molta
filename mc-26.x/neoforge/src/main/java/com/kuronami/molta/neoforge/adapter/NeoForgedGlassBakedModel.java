package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.logic.ForgedGlassConnectionLogic;
import com.kuronami.molta.registry.block.ForgedGlassBlock;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * NeoForge block state model wrapper for forged glass: keeps the framed
 * all-edges model for items and replaces world geometry with a transparent
 * center plus only the 1px iron frame edges whose neighbour is not forged
 * glass.
 */
public class NeoForgedGlassBakedModel extends DelegateBlockStateModel {
    private static final int EDGE_TOP = ForgedGlassConnectionLogic.EDGE_TOP;
    private static final int EDGE_BOTTOM = ForgedGlassConnectionLogic.EDGE_BOTTOM;
    private static final int EDGE_LEFT = ForgedGlassConnectionLogic.EDGE_LEFT;
    private static final int EDGE_RIGHT = ForgedGlassConnectionLogic.EDGE_RIGHT;

    private final Material.Baked center;
    private final Material.Baked edge;

    public NeoForgedGlassBakedModel(BlockStateModel delegate, Material.Baked center, Material.Baked edge) {
        super(delegate);
        this.center = center;
        this.edge = edge;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random, List<BlockStateModelPart> parts) {
        int[] masks = ForgedGlassConnectionLogic.faceMasks(
                (x, y, z) -> level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof ForgedGlassBlock,
                pos.getX(), pos.getY(), pos.getZ());
        parts.add(new GlassPart(masks, this.center, this.edge));
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return this.center;
    }

    private record GlassPart(int[] masks, Material.Baked center, Material.Baked edge)
            implements BlockStateModelPart {

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            if (direction == null || this.masks == null
                    || this.masks.length != ForgedGlassConnectionLogic.FACE_COUNT) {
                return List.of();
            }
            return buildFaceQuads(direction, this.masks[direction.ordinal()], this.center, this.edge);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public Material.Baked particleMaterial() {
            return this.center;
        }

        @Override
        public int materialFlags() {
            return BakedQuad.FLAG_TRANSLUCENT;
        }
    }

    private static List<BakedQuad> buildFaceQuads(Direction side, int mask,
            Material.Baked center, Material.Baked edge) {
        int face = side.ordinal();
        int[] u = ForgedGlassConnectionLogic.uAxis(face);
        int[] v = ForgedGlassConnectionLogic.vAxis(face);
        float ox = 0.5F + 0.5F * side.getStepX() - 0.5F * u[0] - 0.5F * v[0];
        float oy = 0.5F + 0.5F * side.getStepY() - 0.5F * u[1] - 0.5F * v[1];
        float oz = 0.5F + 0.5F * side.getStepZ() - 0.5F * u[2] - 0.5F * v[2];

        float cu0 = center.sprite().getU0();
        float cu1 = center.sprite().getU1();
        float cv0 = center.sprite().getV0();
        float cv1 = center.sprite().getV1();
        float eu0 = edge.sprite().getU0();
        float eu1 = edge.sprite().getU1();
        float ev0 = edge.sprite().getV0();
        float edgeU = (eu1 - eu0) / 16.0F;
        float edgeV = (edge.sprite().getV1() - ev0) / 16.0F;

        List<BakedQuad> quads = new ArrayList<>(5);
        quads.add(quad(side, center, ox, oy, oz, u, v,
                0.0F, 0.0F, 1.0F, 1.0F, cu0, cv0, cu1, cv1));
        if ((mask & EDGE_TOP) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    0.0F, 15.0F / 16.0F, 1.0F, 1.0F, eu0, ev0, eu1, ev0 + edgeV));
        }
        if ((mask & EDGE_BOTTOM) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    0.0F, 0.0F, 1.0F, 1.0F / 16.0F, eu0, ev0, eu1, ev0 + edgeV));
        }
        if ((mask & EDGE_LEFT) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    0.0F, 1.0F / 16.0F, 1.0F / 16.0F, 15.0F / 16.0F,
                    eu0 + edgeU * 2.0F, ev0, eu0 + edgeU * 3.0F, ev0 + edgeV));
        }
        if ((mask & EDGE_RIGHT) != 0) {
            quads.add(quad(side, edge, ox, oy, oz, u, v,
                    15.0F / 16.0F, 1.0F / 16.0F, 1.0F, 15.0F / 16.0F,
                    eu1 - edgeU * 3.0F, ev0, eu1 - edgeU * 2.0F, ev0 + edgeV));
        }
        return quads;
    }

    private static BakedQuad quad(Direction side, Material.Baked material,
            float ox, float oy, float oz, int[] u, int[] v,
            float s0, float t0, float s1, float t1,
            float uu0, float vv0, float uu1, float vv1) {
        QuadBakingVertexConsumer consumer = new QuadBakingVertexConsumer();
        consumer.setDirection(side);
        consumer.setSprite(material);
        consumer.setTintIndex(-1);
        consumer.setAmbientOcclusion(false);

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
