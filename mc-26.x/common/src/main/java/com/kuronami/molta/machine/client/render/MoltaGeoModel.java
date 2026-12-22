package com.kuronami.molta.machine.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.kuronami.molta.Molta;
import net.minecraft.resources.Identifier;

/**
 * Shared GeckoLib 5.x {@link GeoModel} resolving Molta's bare model/animation IDs
 * under {@code assets/molta/geckolib/{models,animations}/} and textures under
 * {@code assets/molta/textures/<category>/<assetId>.png}.
 */
public class MoltaGeoModel<T extends GeoAnimatable> extends GeoModel<T> {

    private final Identifier modelId;
    private final Identifier textureId;
    private final Identifier animationId;

    public MoltaGeoModel(String category, String assetId) {
        this(assetId, "textures/" + category + "/" + assetId + ".png", assetId);
    }

    public MoltaGeoModel(String modelAssetId, String texturePath, String animationAssetId) {
        this.modelId = Identifier.fromNamespaceAndPath(Molta.MODID, modelAssetId);
        this.textureId = Identifier.fromNamespaceAndPath(Molta.MODID, texturePath);
        this.animationId = Identifier.fromNamespaceAndPath(Molta.MODID, animationAssetId);
    }

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return modelId;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return textureId;
    }

    @Override
    public Identifier getAnimationResource(T animatable) {
        return animationId;
    }
}
