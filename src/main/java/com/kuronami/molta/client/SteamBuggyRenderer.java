package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.machine.client.sound.MachineLoopSound;
import com.kuronami.molta.registry.ModSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Steam buggy renderer: GeckoLib model with glow layer, engine loop while
 * running, and the four wheels rotated from the entity's tick-based wheel
 * angle (interpolated between the previous and current tick values).
 */
public class SteamBuggyRenderer extends GeoEntityRenderer<SteamBuggyEntity> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_buggy.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/entity/steam_buggy.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_buggy.animation.json");
    private static final String[] WHEEL_BONES = {"wheel_fl", "wheel_fr", "wheel_rl", "wheel_rr"};

    private static final Map<UUID, MachineLoopSound> ENGINE_LOOPS = new HashMap<>();

    private static final GeoModel<SteamBuggyEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamBuggyEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamBuggyEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamBuggyEntity animatable) {
            return ANIM;
        }

        @Override
        public void setCustomAnimations(SteamBuggyEntity animatable, long instanceId,
                software.bernie.geckolib.animation.AnimationState<SteamBuggyEntity> state) {
            float deg = Mth.rotLerp(state.getPartialTick(),
                    animatable.getPrevWheelDeg(), animatable.getWheelDeg());
            float rad = deg * Mth.DEG_TO_RAD;
            for (String boneName : WHEEL_BONES) {
                getBone(boneName).ifPresent(bone -> bone.setRotX(rad));
            }
            boolean hasDrill = animatable.hasDrill();
            getBone("drill_module").ifPresent(bone -> bone.setHidden(!hasDrill));
            getBone("drill_spinner").ifPresent(bone -> bone.setHidden(!hasDrill));
            getBone("tank_module").ifPresent(bone -> bone.setHidden(!animatable.hasTank()));
            getBone("sonar_tower").ifPresent(bone -> bone.setHidden(!animatable.hasSonar()));
        }
    };

    public SteamBuggyRenderer(EntityRendererProvider.Context context) {
        super(context, GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void applyRotations(SteamBuggyEntity animatable, PoseStack poseStack,
            float ageInTicks, float rotationYaw, float partialTick, float scale) {
        float yaw = Mth.rotLerp(partialTick, animatable.yRotO, animatable.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
    }

    @Override
    public void render(SteamBuggyEntity animatable, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(animatable, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        updateEngineLoop(animatable);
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
}
