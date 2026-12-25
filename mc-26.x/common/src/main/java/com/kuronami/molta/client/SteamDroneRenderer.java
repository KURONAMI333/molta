package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamDroneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.Map;

/**
 * Steam drone renderer: GeckoLib model and animations (idle / fly) with
 * smooth yaw rotation between the previous and current entity yaw.
 */
public class SteamDroneRenderer
        extends GeoEntityRenderer<SteamDroneEntity, SteamDroneRenderer.DroneRenderState> {

    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_drone");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_drone.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_drone");

    private static final GeoModel<SteamDroneEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(SteamDroneEntity animatable) {
            return ANIM;
        }
    };

    public SteamDroneRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.shadowRadius = 0.4F;
    }

    @Override
    public DroneRenderState createRenderState(SteamDroneEntity animatable, Void relatedObject) {
        return new DroneRenderState();
    }

    @Override
    protected float calculateYRot(SteamDroneEntity animatable, float rotationYaw, float partialTick) {
        return Mth.rotLerp(partialTick, animatable.yRotO, animatable.getYRot());
    }

    /** Render state keeping all GeckoLib data operations on a single map. */
    static class DroneRenderState extends EntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> geckolibData = new Reference2ObjectOpenHashMap<>();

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
