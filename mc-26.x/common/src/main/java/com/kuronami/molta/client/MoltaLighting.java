package com.kuronami.molta.client;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Version-neutral replacement for {@code LightCoordsUtil.getLightCoords},
 * which 26.1.2 does not have yet. Computes the packed light of a position and
 * lifts it to the block's own emission, matching the later vanilla helper
 * minus its emissive-rendering shortcut.
 */
public final class MoltaLighting {

    private MoltaLighting() {
    }

    public static int lightCoords(BlockAndLightGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        int sky = level.getBrightness(LightLayer.SKY, pos);
        int block = level.getBrightness(LightLayer.BLOCK, pos);
        int packed = LightCoordsUtil.pack(block, sky);
        int emission = state.getLightEmission();
        return block < emission ? LightCoordsUtil.withBlock(packed, emission) : packed;
    }
}
