package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public class CopperBellowsRenderer extends GeoBlockRenderer<CopperBellowsBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/copper_bellows.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/copper_bellows.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/copper_bellows.animation.json");

    private static final GeoModel<CopperBellowsBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(CopperBellowsBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(CopperBellowsBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(CopperBellowsBlockEntity animatable) {
            return ANIM;
        }
    };

    public CopperBellowsRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public boolean shouldRenderOffScreen(CopperBellowsBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CopperBellowsBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
