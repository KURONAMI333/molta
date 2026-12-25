package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.machine.client.sound.MachineLoopSound;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Steam buggy renderer: GeckoLib model with glow layer, engine loop while
 * running, and the four wheels rotated from the entity's tick-based wheel
 * angle (interpolated between the previous and current tick values).
 */
public class SteamBuggyRenderer
        extends GeoEntityRenderer<SteamBuggyEntity, SteamBuggyRenderer.BuggyRenderState> {

    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_buggy");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_buggy.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_buggy");
    private static final String[] WHEEL_BONES = {"wheel_fl", "wheel_fr", "wheel_rl", "wheel_rr"};

    private static final Map<UUID, MachineLoopSound> ENGINE_LOOPS = new HashMap<>();

    private static final GeoModel<SteamBuggyEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(SteamBuggyEntity animatable) {
            return ANIM;
        }
    };

    public SteamBuggyRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.withRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public BuggyRenderState createRenderState(SteamBuggyEntity animatable, Void relatedObject) {
        return new BuggyRenderState();
    }

    @Override
    public void extractRenderState(SteamBuggyEntity animatable, BuggyRenderState state, float partialTick) {
        super.extractRenderState(animatable, state, partialTick);
        float deg = Mth.rotLerp(partialTick, animatable.getPrevWheelDeg(), animatable.getWheelDeg());
        state.wheelRad = deg * Mth.DEG_TO_RAD;
        state.hasDrill = animatable.hasDrill();
        state.hasTank = animatable.hasTank();
        state.hasSonar = animatable.hasSonar();
        updateEngineLoop(animatable);
    }

    @Override
    protected float calculateYRot(SteamBuggyEntity animatable, float rotationYaw, float partialTick) {
        return Mth.rotLerp(partialTick, animatable.yRotO, animatable.getYRot());
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<BuggyRenderState> info, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(info, snapshots);
        BuggyRenderState state = info.renderState();
        for (String boneName : WHEEL_BONES) {
            snapshots.ifPresent(boneName, snapshot -> snapshot.setRotX(state.wheelRad));
        }
        snapshots.ifPresent("drill_module", snapshot -> snapshot.skipRender(!state.hasDrill));
        snapshots.ifPresent("drill_spinner", snapshot -> snapshot.skipRender(!state.hasDrill));
        snapshots.ifPresent("tank_module", snapshot -> snapshot.skipRender(!state.hasTank));
        snapshots.ifPresent("sonar_tower", snapshot -> snapshot.skipRender(!state.hasSonar));
    }

    private void updateEngineLoop(SteamBuggyEntity buggy) {
        boolean running = buggy.isLit() || buggy.isBoosting()
                || buggy.getWheelDeg() != buggy.getPrevWheelDeg();
        UUID id = buggy.getUUID();
        MachineLoopSound loop = ENGINE_LOOPS.get(id);
        if (loop != null && loop.isStopped()) {
            ENGINE_LOOPS.remove(id);
            loop = null;
        }
        if (running) {
            if (loop == null) {
                loop = MachineLoopSound.forEntity(ModSounds.BUGGY_ENGINE_LOOP.get(), buggy,
                        SoundSource.NEUTRAL, 0.20F, buggy.isBoosting() ? 1.15F : 1.0F);
                ENGINE_LOOPS.put(id, loop);
                Minecraft.getInstance().getSoundManager().play(loop);
            } else {
                loop.revive();
            }
        } else if (loop != null) {
            loop.requestQuiet();
        }
        ENGINE_LOOPS.values().removeIf(sound -> sound.isStopped());
    }

    /** Render state carrying the interpolated wheel angle and fitted modules. */
    static class BuggyRenderState extends EntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> geckolibData = new Reference2ObjectOpenHashMap<>();
        float wheelRad;
        boolean hasDrill;
        boolean hasTank;
        boolean hasSonar;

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
