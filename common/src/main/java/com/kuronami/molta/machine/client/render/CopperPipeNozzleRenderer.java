package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public class CopperPipeNozzleRenderer extends GeoBlockRenderer<CopperPipeNozzleBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/copper_pipe_nozzle.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/copper_pipe_nozzle.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/copper_pipe_nozzle.animation.json");

    private static final GeoModel<CopperPipeNozzleBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(CopperPipeNozzleBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(CopperPipeNozzleBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(CopperPipeNozzleBlockEntity animatable) {
            return ANIM;
        }
    };

    public CopperPipeNozzleRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public boolean shouldRenderOffScreen(CopperPipeNozzleBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CopperPipeNozzleBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
