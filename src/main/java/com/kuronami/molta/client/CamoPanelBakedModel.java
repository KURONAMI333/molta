package com.kuronami.molta.client;

import com.kuronami.molta.registry.blockentity.CamoPistonPanelBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Baked-model wrapper for the extended camo panel: when the block entity
 * carries a valid mimic, quads and render types delegate to the mimicked
 * block's baked model. Falls back to the panel model otherwise.
 */
public class CamoPanelBakedModel extends BakedModelWrapper<BakedModel> {

    public CamoPanelBakedModel(BakedModel original) {
        super(original);
    }

    @Nullable
    private BakedModel resolveMimicModel(BlockState state, ModelData data) {
        if (data == null) {
            return null;
        }
        Block mimic = data.get(CamoPistonPanelBlockEntity.MIMIC_STATE);
        if (mimic == null) {
            return null;
        }
        BlockState mimicState = mimic.defaultBlockState();
        if (mimicState == state) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getModelManager() == null) {
            return null;
        }
        BakedModel copied = mc.getModelManager().getBlockModelShaper().getBlockModel(mimicState);
        if (copied == null || copied == this || copied instanceof CamoPanelBakedModel) {
            return null;
        }
        return copied;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            RandomSource rand, ModelData extraData, @Nullable RenderType renderType) {
        Block mimic = extraData != null
                ? extraData.get(CamoPistonPanelBlockEntity.MIMIC_STATE) : null;
        if (mimic != null) {
            BakedModel copied = resolveMimicModel(state, extraData);
            if (copied != null) {
                return copied.getQuads(mimic.defaultBlockState(), side, rand, ModelData.EMPTY,
                        renderType);
            }
        }
        return super.getQuads(state, side, rand, extraData, renderType);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        Block mimic = data != null ? data.get(CamoPistonPanelBlockEntity.MIMIC_STATE) : null;
        if (mimic != null) {
            BakedModel copied = resolveMimicModel(state, data);
            if (copied != null) {
                return copied.getRenderTypes(mimic.defaultBlockState(), rand, ModelData.EMPTY);
            }
        }
        return super.getRenderTypes(state, rand, data);
    }

    @Override
    public net.neoforged.neoforge.common.util.TriState useAmbientOcclusion(BlockState state,
            ModelData data, RenderType renderType) {
        Block mimic = data != null ? data.get(CamoPistonPanelBlockEntity.MIMIC_STATE) : null;
        if (mimic != null) {
            BakedModel copied = resolveMimicModel(state, data);
            if (copied != null) {
                return copied.useAmbientOcclusion(mimic.defaultBlockState(), ModelData.EMPTY, renderType);
            }
        }
        return super.useAmbientOcclusion(state, data, renderType);
    }
}
