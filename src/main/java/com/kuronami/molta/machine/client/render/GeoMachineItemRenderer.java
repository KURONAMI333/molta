package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.GeoMachineBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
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

    private record ModelBounds(float cx, float cy, float cz, float normScale) {}

    private static final Map<String, ModelBounds> BOUNDS = new ConcurrentHashMap<>();

    public GeoMachineItemRenderer(GeoMachineBlockItem item) {
        super(modelFor(item.machineId()));
    }

    private static ModelBounds computeBounds(BakedGeoModel model) {
        float[] acc = {Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
                Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY};
        int[] count = {0};
        if (model != null && model.topLevelBones() != null) {
            for (GeoBone bone : model.topLevelBones()) {
                collectBoneBounds(bone, acc, count);
            }
        }
        if (count[0] == 0) {
            return new ModelBounds(0.0F, 0.5F, 0.0F, 1.0F);
        }
        float minX = acc[0];
        float maxX = acc[1];
        float minY = acc[2];
        float maxY = acc[3];
        float minZ = acc[4];
        float maxZ = acc[5];
        float dx = maxX - minX;
        float dy = maxY - minY;
        float dz = maxZ - minZ;
        float cx = (minX + maxX) * 0.5F;
        float cy = (minY + maxY) * 0.5F;
        float cz = (minZ + maxZ) * 0.5F;
        float maxDim = Math.max(Math.max(dx, dy), Math.max(dz, 1.0F));
        float normScale = 1.0F / maxDim;
        return new ModelBounds(cx, cy, cz, normScale);
    }

    private static void collectBoneBounds(GeoBone bone, float[] acc, int[] count) {
        if (bone == null) {
            return;
        }
        if (bone.getCubes() != null) {
            for (GeoCube cube : bone.getCubes()) {
                if (cube == null || cube.quads() == null) {
                    continue;
                }
                for (GeoQuad quad : cube.quads()) {
                    if (quad == null || quad.vertices() == null) {
                        continue;
                    }
                    for (GeoVertex vertex : quad.vertices()) {
                        if (vertex == null || vertex.position() == null) {
                            continue;
                        }
                        float x = vertex.position().x();
                        float y = vertex.position().y();
                        float z = vertex.position().z();
                        acc[0] = Math.min(acc[0], x);
                        acc[1] = Math.max(acc[1], x);
                        acc[2] = Math.min(acc[2], y);
                        acc[3] = Math.max(acc[3], y);
                        acc[4] = Math.min(acc[4], z);
                        acc[5] = Math.max(acc[5], z);
                        count[0]++;
                    }
                }
            }
        }
        if (bone.getChildBones() != null) {
            for (GeoBone child : bone.getChildBones()) {
                collectBoneBounds(child, acc, count);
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
            ModelBounds bounds = BOUNDS.computeIfAbsent(animatable.machineId(), id -> computeBounds(model));
            // Cancel GeoItemRenderer's +0.01 Y shift so pivot is exact item-space (0, 0, 0)
            poseStack.translate(0.0F, -0.01F, 0.0F);
            if (bounds.normScale() != 1.0F) {
                poseStack.scale(bounds.normScale(), bounds.normScale(), bounds.normScale());
            }
            poseStack.translate(-bounds.cx(), -bounds.cy(), -bounds.cz());
        }
    }
}
