package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.GeoMachineBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GeckoLib item renderer for a {@link GeoMachineBlockItem}. Multi-block
 * machines are scaled down and centered so they fit inventory slots, JEI and
 * the player's hand without clipping.
 */
public class GeoMachineItemRenderer extends GeoItemRenderer<GeoMachineBlockItem> {

    private static final Map<String, GeoModel<GeoMachineBlockItem>> MODELS = new ConcurrentHashMap<>();

    private record ModelBounds(float cx, float cy, float cz, float normScale, float guiNormScale) {}

    private static final Map<String, ModelBounds> BOUNDS = new ConcurrentHashMap<>();

    /** Vanilla GUI item display rotation: 30 deg X, 140 deg Y, 0 deg Z. */
    private static final float GUI_ROT_X = (float) Math.toRadians(30.0);
    private static final float GUI_ROT_Y = (float) Math.toRadians(140.0);

    public GeoMachineItemRenderer(GeoMachineBlockItem item) {
        super(modelFor(item.machineId()));
    }

    /**
     * Fit scale for the GUI slot: keeps the rotated 2D projection's half width
     * within 0.44 of the model unit (14.08 of the 16 px slot at the vanilla
     * 0.625 GUI display scale), without magnifying small models beyond 115% of
     * their uniform normalization.
     */
    public static float computeGuiNormScale(float maxDim, float maxProjectedHalfExtent) {
        return GuiFit.computeGuiNormScale(maxDim, maxProjectedHalfExtent);
    }

    /**
     * Pure-Java fit math with no Minecraft or GeckoLib dependencies, kept in a
     * nested class so plain JUnit tests can exercise the exact production
     * formula without those classes on the test classpath.
     */
    public static final class GuiFit {
        private GuiFit() {
        }

        public static float computeGuiNormScale(float maxDim, float maxProjectedHalfExtent) {
            float baseNorm = 1.0F / Math.max(maxDim, 1.0F);
            if (maxProjectedHalfExtent <= 1.0E-4F) {
                return baseNorm;
            }
            float fitScale = (0.44F / 0.625F) / maxProjectedHalfExtent;
            return Math.min(fitScale, baseNorm * 1.15F);
        }
    }

    private static ModelBounds computeBounds(BakedGeoModel model) {
        List<Vector3f> vertices = new ArrayList<>();
        if (model != null && model.topLevelBones() != null) {
            for (GeoBone bone : model.topLevelBones()) {
                collectBoneVertices(bone, vertices);
            }
        }
        if (vertices.isEmpty()) {
            return new ModelBounds(0.0F, 0.5F, 0.0F, 1.0F, 1.0F);
        }
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        for (Vector3f v : vertices) {
            minX = Math.min(minX, v.x);
            maxX = Math.max(maxX, v.x);
            minY = Math.min(minY, v.y);
            maxY = Math.max(maxY, v.y);
            minZ = Math.min(minZ, v.z);
            maxZ = Math.max(maxZ, v.z);
        }
        float dx = maxX - minX;
        float dy = maxY - minY;
        float dz = maxZ - minZ;
        float cx = (minX + maxX) * 0.5F;
        float cy = (minY + maxY) * 0.5F;
        float cz = (minZ + maxZ) * 0.5F;
        float maxDim = Math.max(Math.max(dx, dy), Math.max(dz, 1.0F));
        float normScale = 1.0F / maxDim;
        Quaternionf guiRotation = new Quaternionf().rotationXYZ(GUI_ROT_X, GUI_ROT_Y, 0.0F);
        float maxAbsXY = 0.0F;
        Vector3f rotated = new Vector3f();
        for (Vector3f v : vertices) {
            rotated.set(v.x - cx, v.y - cy, v.z - cz);
            rotated.rotate(guiRotation);
            maxAbsXY = Math.max(maxAbsXY, Math.max(Math.abs(rotated.x), Math.abs(rotated.y)));
        }
        float guiNormScale = computeGuiNormScale(maxDim, maxAbsXY);
        return new ModelBounds(cx, cy, cz, normScale, guiNormScale);
    }

    private static void collectBoneVertices(GeoBone bone, List<Vector3f> vertices) {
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
                        vertices.add(new Vector3f(vertex.position().x(), vertex.position().y(),
                                vertex.position().z()));
                    }
                }
            }
        }
        if (bone.getChildBones() != null) {
            for (GeoBone child : bone.getChildBones()) {
                collectBoneVertices(child, vertices);
            }
        }
    }

    private static GeoModel<GeoMachineBlockItem> modelFor(String machineId) {
        return MODELS.computeIfAbsent(machineId, id -> new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(GeoMachineBlockItem animatable) {
                return new ResourceLocation(Molta.MODID, "geo/" + id + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(GeoMachineBlockItem animatable) {
                return new ResourceLocation(Molta.MODID, "textures/block/" + id + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(GeoMachineBlockItem animatable) {
                return new ResourceLocation(Molta.MODID,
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
            int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, red, green, blue, alpha);
        if (!isReRender) {
            ModelBounds bounds = BOUNDS.computeIfAbsent(animatable.machineId(), id -> computeBounds(model));
            // Cancel GeoItemRenderer's +0.01 Y shift so pivot is exact item-space (0, 0, 0)
            poseStack.translate(0.0F, -0.01F, 0.0F);
            float scale = this.renderPerspective == ItemDisplayContext.GUI
                    ? bounds.guiNormScale() : bounds.normScale();
            if (scale != 1.0F) {
                poseStack.scale(scale, scale, scale);
            }
            poseStack.translate(-bounds.cx(), -bounds.cy(), -bounds.cz());
        }
    }
}
