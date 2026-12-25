package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.registry.block.LargeBronzeVaultBlock;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Large Bronze Vault monument renderer: one GeckoLib model spans the whole
 * 3x3x3 footprint from the bottom-centre controller, animated by the shared
 * {@link com.kuronami.molta.machine.MachineAnimation} phases.
 */
public class LargeBronzeVaultRenderer extends AbstractMoltaBlockRenderer<LargeBronzeVaultBlockEntity> {

    public LargeBronzeVaultRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "large_bronze_vault", false, false, LargeBronzeVaultBlock.FACING);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(LargeBronzeVaultBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : LargeBronzeVaultBlock.FOOTPRINT.worldOffsets(dir)) {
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

    @Override
    public int getViewDistance() {
        return 128;
    }
}
