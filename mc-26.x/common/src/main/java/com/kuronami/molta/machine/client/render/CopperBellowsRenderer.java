package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class CopperBellowsRenderer extends AbstractMoltaBlockRenderer<CopperBellowsBlockEntity> {
    public CopperBellowsRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "copper_bellows", false, false, CopperBellowsBlock.FACING);
    }
}
