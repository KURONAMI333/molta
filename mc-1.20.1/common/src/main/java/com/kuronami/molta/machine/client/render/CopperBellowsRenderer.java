package com.kuronami.molta.machine.client.render;

import net.minecraft.world.phys.AABB;
import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public class CopperBellowsRenderer extends GeoBlockRenderer<CopperBellowsBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/copper_bellows.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/copper_bellows.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/copper_bellows.animation.json");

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

    public AABB getRenderBoundingBox(CopperBellowsBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
