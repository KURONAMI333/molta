package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public class CopperBellowsRenderer extends AbstractMoltaBlockRenderer<CopperBellowsBlockEntity> {
    public CopperBellowsRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "copper_bellows", false, false, CopperBellowsBlock.FACING);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CopperBellowsBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
