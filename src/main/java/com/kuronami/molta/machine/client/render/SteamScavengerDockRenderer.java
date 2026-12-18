package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Steam scavenger dock renderer: centered 1x1x1 GeckoLib model with the
 * deploy/idle/working/overclock animation set.
 */
public class SteamScavengerDockRenderer extends GeoBlockRenderer<SteamScavengerDockBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_scavenger_dock.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_scavenger_dock.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_scavenger_dock.animation.json");

    private static final GeoModel<SteamScavengerDockBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamScavengerDockBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamScavengerDockBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamScavengerDockBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamScavengerDockRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public AABB getRenderBoundingBox(SteamScavengerDockBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(0.5);
    }
}
