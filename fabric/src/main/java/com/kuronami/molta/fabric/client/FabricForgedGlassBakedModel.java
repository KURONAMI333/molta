package com.kuronami.molta.fabric.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.ForgedGlassConnectionLogic;
import com.kuronami.molta.registry.block.ForgedGlassBlock;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Fabric baked-model wrapper for forged glass using {@link ForwardingBakedModel}
 * and {@link QuadEmitter}: keeps the framed all-edges model for items and emits
 * a transparent center plus only the 1px iron frame edges whose neighbour is
 * not forged glass in world rendering.
 */
public final class FabricForgedGlassBakedModel extends ForwardingBakedModel {

    private static final ResourceLocation CENTER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/forged_glass_center");
    private static final ResourceLocation EDGE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/forged_glass_edge");

    public FabricForgedGlassBakedModel(BakedModel original) {
        this.wrapped = original;
    }

    /** Registers the {@link ModelLoadingPlugin} that wraps world block models of {@code molta:forged_glass}. */
    public static void registerModelPlugin() {
        ModelLoadingPlugin.register(pluginContext ->
                pluginContext.modifyModelAfterBake().register((original, context) -> {
                    if (original == null) {
                        return null;
                    }
                    ModelResourceLocation topLevel = context.topLevelId();
                    if (topLevel != null
                            && Molta.MODID.equals(topLevel.id().getNamespace())
                            && "forged_glass".equals(topLevel.id().getPath())
                            && !"inventory".equals(topLevel.getVariant())) {
                        return new FabricForgedGlassBakedModel(original);
                    }
                    return original;
                }));
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter blockView, BlockState state, BlockPos pos,
            Supplier<RandomSource> randomSupplier, RenderContext context) {
        TextureAtlasSprite center = sprite(CENTER_TEXTURE);
        TextureAtlasSprite edge = sprite(EDGE_TEXTURE);
        if (center == null || edge == null) {
            super.emitBlockQuads(blockView, state, pos, randomSupplier, context);
            return;
        }
        int[] masks = ForgedGlassConnectionLogic.faceMasks(
                (x, y, z) -> blockView.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof ForgedGlassBlock,
                pos.getX(), pos.getY(), pos.getZ());
        QuadEmitter emitter = context.getEmitter();
        for (Direction side : Direction.values()) {
            emitFaceQuads(emitter, side, masks[side.ordinal()], center, edge);
        }
    }

    @Nullable
    private static TextureAtlasSprite sprite(ResourceLocation location) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return null;
        }
        return minecraft.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(location);
    }

    private static void emitFaceQuads(QuadEmitter emitter, Direction side, int mask,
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

        emitQuad(emitter, side, ox, oy, oz, u, v,
                0.0F, 0.0F, 1.0F, 1.0F, cu0, cv0, cu1, cv1);
        if ((mask & ForgedGlassConnectionLogic.EDGE_TOP) != 0) {
            emitQuad(emitter, side, ox, oy, oz, u, v,
                    0.0F, 15.0F / 16.0F, 1.0F, 1.0F, eu0, ev0, eu1, ev0 + edgeV);
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_BOTTOM) != 0) {
            emitQuad(emitter, side, ox, oy, oz, u, v,
                    0.0F, 0.0F, 1.0F, 1.0F / 16.0F, eu0, ev0, eu1, ev0 + edgeV);
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_LEFT) != 0) {
            emitQuad(emitter, side, ox, oy, oz, u, v,
                    0.0F, 1.0F / 16.0F, 1.0F / 16.0F, 15.0F / 16.0F,
                    eu0 + edgeU * 2.0F, ev0, eu0 + edgeU * 3.0F, ev0 + edgeV);
        }
        if ((mask & ForgedGlassConnectionLogic.EDGE_RIGHT) != 0) {
            emitQuad(emitter, side, ox, oy, oz, u, v,
                    15.0F / 16.0F, 1.0F / 16.0F, 1.0F, 15.0F / 16.0F,
                    eu1 - edgeU * 3.0F, ev0, eu1 - edgeU * 2.0F, ev0 + edgeV);
        }
    }

    private static void emitQuad(QuadEmitter emitter, Direction side,
            float ox, float oy, float oz, int[] u, int[] v,
            float s0, float t0, float s1, float t1,
            float uu0, float vv0, float uu1, float vv1) {
        emitter.nominalFace(side);
        emitter.cullFace(side);
        emitter.colorIndex(-1);
        putVertex(emitter, 0, side, ox, oy, oz, u, v, s0, t0, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        putVertex(emitter, 1, side, ox, oy, oz, u, v, s1, t0, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        putVertex(emitter, 2, side, ox, oy, oz, u, v, s1, t1, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        putVertex(emitter, 3, side, ox, oy, oz, u, v, s0, t1, s0, t0, s1, t1, uu0, vv0, uu1, vv1);
        emitter.emit();
    }

    private static void putVertex(QuadEmitter emitter, int index, Direction side,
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
        emitter.pos(index, x, y, z);
        emitter.uv(index, texU, texV);
        emitter.color(index, 0xFFFFFFFF);
        emitter.normal(index, side.getStepX(), side.getStepY(), side.getStepZ());
    }
}
