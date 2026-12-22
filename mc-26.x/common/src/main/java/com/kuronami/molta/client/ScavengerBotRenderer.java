package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.ScavengerBotEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;

import java.util.HashMap;
import java.util.Map;

/**
 * Scavenger bot renderer: GeckoLib model with idle/walk/pickup animations.
 */
public class ScavengerBotRenderer extends GeoEntityRenderer<ScavengerBotEntity, ScavengerBotRenderer.BotRenderState> {
    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "scavenger_bot");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/entity/scavenger_bot.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "scavenger_bot");

    private static final GeoModel<ScavengerBotEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(ScavengerBotEntity animatable) {
            return ANIM;
        }
    };

    public ScavengerBotRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.shadowRadius = 0.22F;
        this.scaleWidth = 0.62F;
        this.scaleHeight = 0.62F;
    }

    @Override
    public BotRenderState createRenderState(ScavengerBotEntity animatable, Void relatedObject) {
        return new BotRenderState();
    }

    /** Living render state that can carry GeckoLib render data. */
    static class BotRenderState extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> geckolibData = new HashMap<>();

        @Override
        public int getPackedLight() {
            return this.getOrDefaultGeckolibData(DataTickets.PACKED_LIGHT, this.lightCoords);
        }

        @Override
        public Map<DataTicket<?>, Object> getDataMap() {
            return geckolibData;
        }
    }
}
