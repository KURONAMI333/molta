package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Safety relief valve renderer: GeckoLib model; the venting phase comes
 * from the block entity animation state.
 */
public class SafetyReliefValveRenderer extends GeoBlockRenderer<SafetyReliefValveBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/safety_relief_valve.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/safety_relief_valve.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/safety_relief_valve.animation.json");

    private static final GeoModel<SafetyReliefValveBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SafetyReliefValveBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SafetyReliefValveBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SafetyReliefValveBlockEntity animatable) {
            return ANIM;
        }
    };

    public SafetyReliefValveRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void render(SafetyReliefValveBlockEntity animatable, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.single(animatable.isBleeding()),
                new MachineLoopSounds.LoopSpec(ModSounds.RELIEF_HISS.get(), 0.36F), null);
    }

    @Override
    public boolean shouldRenderOffScreen(SafetyReliefValveBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SafetyReliefValveBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
