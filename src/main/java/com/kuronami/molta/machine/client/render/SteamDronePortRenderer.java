package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Steam drone port renderer: centered 1x1x1 GeckoLib model with the
 * deploy / idle / working / overclock clips driven by the block entity.
 */
public class SteamDronePortRenderer extends GeoBlockRenderer<SteamDronePortBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_drone_port.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_drone_port.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_drone_port.animation.json");

    private static final GeoModel<SteamDronePortBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamDronePortBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamDronePortBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamDronePortBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamDronePortRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public AABB getRenderBoundingBox(SteamDronePortBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(0.5);
    }
}
