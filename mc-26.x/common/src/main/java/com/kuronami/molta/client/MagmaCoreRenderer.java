package com.kuronami.molta.client;

import com.kuronami.molta.machine.client.render.AbstractMoltaBlockRenderer;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Magma Core monument renderer: one GeckoLib model spans the whole 3x3x3
 * footprint from the bottom-centre controller, animated by the shared
 * {@link com.kuronami.molta.machine.MachineAnimation} phases
 * (deploy / idle / work / overclock). The emissive layer reads the deployed
 * {@code magma_core_controller_glowmask.png}, so no hand-tessellated shaders
 * are involved.
 */
public class MagmaCoreRenderer extends AbstractMoltaBlockRenderer<MagmaCoreBlockEntity> {

    public MagmaCoreRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "magma_core_controller", true, false, MagmaCoreControllerBlock.FACING);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(MagmaCoreBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(MagmaCoreControllerBlock.FACING);
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Vec3i offset : MagmaCoreControllerBlock.FOOTPRINT.worldOffsets(facing)) {
            minX = Math.min(minX, pos.getX() + offset.getX());
            minY = Math.min(minY, pos.getY() + offset.getY());
            minZ = Math.min(minZ, pos.getZ() + offset.getZ());
            maxX = Math.max(maxX, pos.getX() + offset.getX());
            maxY = Math.max(maxY, pos.getY() + offset.getY());
            maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(0.5);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
