package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.PressureDrumBlock;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Pressure drum renderer: GeckoLib model sized to the full footprint so
 * the 3x2x2 vessel renders from the controller block entity.
 */
public class PressureDrumRenderer extends AbstractMoltaBlockRenderer<PressureDrumBlockEntity> {

    public PressureDrumRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "pressure_drum", false, false, PressureDrumBlock.FACING);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(PressureDrumBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : PressureDrumBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
