package com.kuronami.molta.fabric.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.ForgedGlassConnectionLogic;
import com.kuronami.molta.registry.block.ForgedGlassBlock;
import com.mojang.blaze3d.platform.Transparency;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.ShadeMode;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.function.Predicate;

/**
 * Fabric block state model wrapper for forged glass: keeps the framed
 * all-edges model for items and replaces world geometry with a transparent
 * center plus only the 1px iron frame edges whose neighbour is not forged
 * glass.
 */
public final class FabricForgedGlassBakedModel extends WrapperBlockStateModel {

    private static final Identifier CENTER_TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "block/forged_glass_center");
    private static final Identifier EDGE_TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "block/forged_glass_edge");
    private static final float[] CORNER_S = {0.0F, 1.0F, 1.0F, 0.0F};
    private static final float[] CORNER_T = {0.0F, 0.0F, 1.0F, 1.0F};

    private final Material.Baked center;
    private final Material.Baked edge;

    public FabricForgedGlassBakedModel(BlockStateModel delegate, Material.Baked center, Material.Baked edge) {
        super(delegate);
        this.center = center;
        this.edge = edge;
    }

    /** Registers the {@link ModelLoadingPlugin} that wraps world block models of {@code molta:forged_glass}. */
    public static void registerModelPlugin() {
        ModelLoadingPlugin.register(pluginContext ->
                pluginContext.modifyBlockModelAfterBake().register((original, context) -> {
                    if (original == null || !(context.state().getBlock() instanceof ForgedGlassBlock)) {
                        return original;
                    }
                    Material.Baked center = context.baker().materials().get(
                            new Material(CENTER_TEXTURE).withForceTranslucent(true),
                            () -> "forged_glass_center");
                    Material.Baked edge = context.baker().materials().get(
                            new Material(EDGE_TEXTURE).withForceTranslucent(true),
                            () -> "forged_glass_edge");
                    return new FabricForgedGlassBakedModel(original, center, edge);
                }));
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random, Predicate<Direction> cullTest) {
        if (this.center == null || this.edge == null) {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
            return;
        }
        int[] masks = ForgedGlassConnectionLogic.faceMasks(
                (x, y, z) -> level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof ForgedGlassBlock,
                pos.getX(), pos.getY(), pos.getZ());
        for (Direction side : Direction.values()) {
            if (cullTest.test(side)) {
                continue;
            }
            emitFaceQuads(emitter, side, masks[side.ordinal()], this.center, this.edge);
        }
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return this.center != null ? this.center : super.particleMaterial(level, pos, state);
    }

    @Override
    public int materialFlags() {
        return BakedQuad.FLAG_TRANSLUCENT;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return BakedQuad.FLAG_TRANSLUCENT;
    }

    private static void emitFaceQuads(QuadEmitter emitter, Direction side, int mask,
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

        emitQuad(emitter, side, center, ox, oy, oz, u, v,
                0.0F, 0.0F, 1.0F, 1.0F, cu0, cv0, cu1, cv1);
        if ((mask & ForgedGlassConnectionLogic.EDGE_TOP) != 0) {
            emitQuad(emitter, side, edge, ox, oy, oz, u, v,
                    0.0F, 15.0F / 16.0F, 1.0F, 1.0F, eu0, ev0, eu1, ev0 + edgeV);
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_BOTTOM) != 0) {
            emitQuad(emitter, side, edge, ox, oy, oz, u, v,
                    0.0F, 0.0F, 1.0F, 1.0F / 16.0F, eu0, ev0, eu1, ev0 + edgeV);
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_LEFT) != 0) {
            emitQuad(emitter, side, edge, ox, oy, oz, u, v,
                    0.0F, 1.0F / 16.0F, 1.0F / 16.0F, 15.0F / 16.0F,
                    eu0 + edgeU * 2.0F, ev0, eu0 + edgeU * 3.0F, ev0 + edgeV);
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_RIGHT) != 0) {
            emitQuad(emitter, side, edge, ox, oy, oz, u, v,
                    15.0F / 16.0F, 1.0F / 16.0F, 1.0F, 15.0F / 16.0F,
                    eu1 - edgeU * 3.0F, ev0, eu1 - edgeU * 2.0F, ev0 + edgeV);
        }
    }

    private static void emitQuad(QuadEmitter emitter, Direction side, Material.Baked material,
            float ox, float oy, float oz, int[] u, int[] v,
            float s0, float t0, float s1, float t1,
            float uu0, float vv0, float uu1, float vv1) {
        BakedQuad quad = buildQuad(side, material, ox, oy, oz, u, v,
                s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        emitter.cullFace(side);
        emitter.fromBakedQuad(quad);
        emitter.ambientOcclusion(TriState.FALSE);
        emitter.shadeMode(ShadeMode.VANILLA);
        emitter.emit();
    }

    private static BakedQuad buildQuad(Direction side, Material.Baked material,
            float ox, float oy, float oz, int[] u, int[] v,
            float s0, float t0, float s1, float t1,
            float uu0, float vv0, float uu1, float vv1) {
        Vector3f[] positions = new Vector3f[4];
        long[] packedUv = new long[4];
        for (int i = 0; i < 4; i++) {
            float s = CORNER_S[i];
            float t = CORNER_T[i];
            float x = ox + s * u[0] + t * v[0];
            float y = oy + s * u[1] + t * v[1];
            float z = oz + s * u[2] + t * v[2];
            float ns = (s - s0) / (s1 - s0);
            float nt = (t - t0) / (t1 - t0);
            float texU = uu0 + ns * (uu1 - uu0);
            float texV = vv0 + (1.0F - nt) * (vv1 - vv0);
            positions[i] = new Vector3f(x, y, z);
            packedUv[i] = UVPair.pack(texU, texV);
        }
        BakedQuad.MaterialInfo info = MoltaFabricQuadInfo.materialInfo(
                material, Transparency.TRANSLUCENT, -1, 0);
        return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
                packedUv[0], packedUv[1], packedUv[2], packedUv[3], side, info);
    }
}
