package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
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
 * Harvester bot renderer: the small crop drone model with its idle, walk
 * and harvest clips.
 */
public class HarvesterBotRenderer extends GeoEntityRenderer<HarvesterBotEntity, HarvesterBotRenderer.BotRenderState> {
    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "harvester_bot");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/entity/harvester_bot.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "harvester_bot");

    private static final GeoModel<HarvesterBotEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(HarvesterBotEntity animatable) {
            return ANIM;
        }
    };

    public HarvesterBotRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.shadowRadius = 0.24F;
        this.scaleWidth = 0.64F;
        this.scaleHeight = 0.64F;
    }

    @Override
    public BotRenderState createRenderState(HarvesterBotEntity animatable, Void relatedObject) {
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
