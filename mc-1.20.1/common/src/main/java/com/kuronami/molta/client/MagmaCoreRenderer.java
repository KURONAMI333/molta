package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Magma Core monument renderer: one GeckoLib model spans the whole 3x3x3
 * footprint from the bottom-centre controller, animated by the shared
 * {@link com.kuronami.molta.machine.MachineAnimation} phases
 * (deploy / idle / work / overclock). The emissive layer reads the deployed
 * {@code magma_core_controller_glowmask.png}, so no hand-tessellated shaders
 * are involved.
 */
public class MagmaCoreRenderer extends GeoBlockRenderer<MagmaCoreBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/magma_core_controller.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/magma_core_controller.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/magma_core_controller.animation.json");

    private static final GeoModel<MagmaCoreBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(MagmaCoreBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MagmaCoreBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MagmaCoreBlockEntity animatable) {
            return ANIM;
        }
    };

    public MagmaCoreRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(MagmaCoreBlockEntity be) {
        return be.getRenderBoundingBox();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public boolean shouldRenderOffScreen(MagmaCoreBlockEntity be) {
        return true;
    }
}
