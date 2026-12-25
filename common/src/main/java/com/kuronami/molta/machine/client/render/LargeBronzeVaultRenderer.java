package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.LargeBronzeVaultBlock;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Large Bronze Vault monument renderer: one GeckoLib model spans the whole
 * 3x3x3 footprint from the bottom-centre controller, animated by the shared
 * {@link com.kuronami.molta.machine.MachineAnimation} phases.
 */
public class LargeBronzeVaultRenderer extends GeoBlockRenderer<LargeBronzeVaultBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/large_bronze_vault.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/large_bronze_vault.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/large_bronze_vault.animation.json");

    private static final GeoModel<LargeBronzeVaultBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(LargeBronzeVaultBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(LargeBronzeVaultBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(LargeBronzeVaultBlockEntity animatable) {
            return ANIM;
        }
    };

    public LargeBronzeVaultRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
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

    @Override
    public boolean shouldRenderOffScreen(LargeBronzeVaultBlockEntity be) {
        return true;
    }
}
