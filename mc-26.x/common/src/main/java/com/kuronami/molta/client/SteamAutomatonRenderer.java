package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.Map;

/**
 * Steam automaton renderer: GeckoLib model with the glowing chest grate and
 * eye lens picked up by the auto glowing layer. The glow is suppressed while
 * dormant; the retired role bones stay hidden and the shield bone shows
 * while a shield is fitted in the shield slot.
 */
public class SteamAutomatonRenderer
        extends GeoEntityRenderer<SteamAutomatonEntity, SteamAutomatonRenderer.AutomatonRenderState> {

    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_automaton");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_automaton.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_automaton");

    private static final GeoModel<SteamAutomatonEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(SteamAutomatonEntity animatable) {
            return ANIM;
        }
    };

    /** Glowing layer that goes dark while the automaton is dormant. */
    private static final class DormantAwareGlowLayer
            extends AutoGlowingGeoLayer<SteamAutomatonEntity, Void, AutomatonRenderState> {
        DormantAwareGlowLayer(GeoEntityRenderer<SteamAutomatonEntity, AutomatonRenderState> renderer) {
            super(renderer);
        }

        @Override
        protected RenderType getRenderType(AutomatonRenderState renderState) {
            return renderState.dormant ? null : super.getRenderType(renderState);
        }
    }

    public SteamAutomatonRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.withRenderLayer(new DormantAwareGlowLayer(this));
        this.shadowRadius = 0.55F;
    }

    @Override
    public AutomatonRenderState createRenderState(SteamAutomatonEntity animatable, Void relatedObject) {
        return new AutomatonRenderState();
    }

    @Override
    public void extractRenderState(SteamAutomatonEntity animatable, AutomatonRenderState state, float partialTick) {
        super.extractRenderState(animatable, state, partialTick);
        state.dormant = animatable.isDormant();
        state.hasShield = animatable.hasShield();
        int max = animatable.getMaxSteamMb();
        state.steamRatio = max <= 0 ? 0.0F
                : Math.max(0.0F, Math.min(1.0F, animatable.getSteamMb() / (float) max));
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<AutomatonRenderState> info, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(info, snapshots);
        AutomatonRenderState state = info.renderState();
        snapshots.ifPresent("steam_level", snapshot -> {
            snapshot.setScaleY(state.steamRatio);
            snapshot.skipRender(state.steamRatio <= 0.01F);
        });
        snapshots.ifPresent("stoker_shovel", snapshot -> snapshot.skipRender(true));
        snapshots.ifPresent("porter_harness", snapshot -> snapshot.skipRender(true));
        snapshots.ifPresent("drill_arm", snapshot -> snapshot.skipRender(true));
        snapshots.ifPresent("brass_buckler", snapshot -> snapshot.skipRender(!state.hasShield));
    }

    /** Living render state carrying the automaton's per-frame display data. */
    static class AutomatonRenderState extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> geckolibData = new Reference2ObjectOpenHashMap<>();
        boolean dormant;
        boolean hasShield;
        float steamRatio;

        @Override
        public <D> void addGeckolibData(DataTicket<D> dataTicket, D data) {
            this.geckolibData.put(dataTicket, data);
        }

        @Override
        public boolean hasGeckolibData(DataTicket<?> dataTicket) {
            return this.geckolibData.containsKey(dataTicket);
        }

        @Override
        public int getPackedLight() {
            return this.getOrDefaultGeckolibData(DataTickets.PACKED_LIGHT, this.lightCoords);
        }

        @Override
        public Map<DataTicket<?>, Object> getDataMap() {
            return this.geckolibData;
        }
    }
}
