package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.CopperPipeNozzleBlock;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public class CopperPipeNozzleRenderer extends AbstractMoltaBlockRenderer<CopperPipeNozzleBlockEntity> {
    public CopperPipeNozzleRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "copper_pipe_nozzle", false, false, CopperPipeNozzleBlock.FACING);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CopperPipeNozzleBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
