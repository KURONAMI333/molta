package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.GeoMachineBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GeckoLib item renderer for a {@link GeoMachineBlockItem}. Multi-block
 * machines are scaled down and centered so they fit inventory slots, JEI and
 * the player's hand without clipping.
 */
public class GeoMachineItemRenderer extends GeoItemRenderer<GeoMachineBlockItem> {

    private static final Map<String, GeoModel<GeoMachineBlockItem>> MODELS = new ConcurrentHashMap<>();

    private final float itemScale;
    private final float yOffset;

    public GeoMachineItemRenderer(GeoMachineBlockItem item) {
        super(modelFor(item.machineId()));
        switch (item.machineId()) {
            case "steam_boiler", "steam_crusher", "steam_furnace", "metal_crystal_grower" -> {
                // 1x2x1 machines: half scale fits the 1-block item slot
                this.itemScale = 0.5F;
                this.yOffset = -0.51F;
            }
            case "steam_roller", "distillation_alembic", "quenching_bath", "steam_dynamo" -> {
                // 2x1x1 machine, centered at origin: half scale fits the slot
                this.itemScale = 0.5F;
                this.yOffset = -0.25F;
            }
            case "heavy_blast_door", "subterranean_bore" -> {
                // 3x3x1 door: third scale fits the slot
                this.itemScale = 0.34F;
                this.yOffset = -0.51F;
            }
            default -> {
                // 1x1x1 machines (copper bellows, gauge dial)
                this.itemScale = 1.0F;
                this.yOffset = -0.51F;
            }
        }
    }

    private static GeoModel<GeoMachineBlockItem> modelFor(String machineId) {
        return MODELS.computeIfAbsent(machineId, id -> new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(GeoMachineBlockItem animatable) {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/" + id + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(GeoMachineBlockItem animatable) {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/" + id + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(GeoMachineBlockItem animatable) {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID,
                        "animations/" + id + ".animation.json");
            }
        });
    }

    /**
     * Cancels the unconditional GeckoLib upward shift and centers scaled
     * multi-block items for the main pass.
     */
    @Override
    public void preRender(PoseStack poseStack, GeoMachineBlockItem animatable, BakedGeoModel model,
            MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick,
            int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, colour);
        if (!isReRender) {
            poseStack.translate(0.0F, yOffset, 0.0F);
            if (itemScale != 1.0F) {
                poseStack.scale(itemScale, itemScale, itemScale);
            }
        }
    }
}
