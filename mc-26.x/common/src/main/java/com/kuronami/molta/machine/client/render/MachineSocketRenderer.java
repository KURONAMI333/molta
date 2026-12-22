package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.client.render.MachineSocketData.LocalFace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Submits the pipe sockets of one machine: where a pipe actually joins a cell face (decided by
 * the {@link MachinePipeDetector} passed to {@link #submit}), a short tube of that pipe's own stock
 * runs from the block boundary inward to the machine body, ending in a wider flange plate against
 * the body, so the pipe's mouth meets the machine without a gap. Faces whose socket length is
 * {@code 0} need nothing (the body already reaches the boundary), and faces without a pipe joining
 * them stay empty.
 *
 * <p>The pose stack must sit at the controller block's origin, unrotated; cell offsets and facings
 * are applied here against the machine's facing. Light follows each cell when a level is given,
 * falling back to the supplied packed light otherwise.
 */
public final class MachineSocketRenderer {


    /** Flange plate width in pixels: 1px wider than the tube on every side. */
    private static final double FLANGE_HALF_PX = 5.0;
    /** Flange plate thickness in pixels. */
    private static final double FLANGE_THICKNESS_PX = 1.0;

    // Corner bits of one box: x=1, y=2, z=4. Each face is four corners with a constant normal.
    private static final int[][] FACES = {
        {1, 3, 7, 5}, // +x
        {0, 4, 6, 2}, // -x
        {2, 3, 7, 6}, // +y
        {0, 1, 5, 4}, // -y
        {4, 5, 7, 6}, // +z
        {0, 2, 3, 1}, // -z
    };
    private static final float[][] NORMALS = {
        {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1},
    };

    private MachineSocketRenderer() {
    }

    /** Maps one corner position on one face to a texture coordinate. */
    @FunctionalInterface
    private interface UvMapper {
        float[] map(float[] pos, float[] normal);
    }

    /**
     * Submits every socket of the machine {@code machineId} whose controller sits at {@code masterPos}
     * facing {@code facing}. Machines without socket data draw nothing.
     *
     * @param store    the loaded socket data (owned by the reload listener; see the template README)
     * @param detector decides which neighbour blocks count as pipes and which textures they use
     */
    public static void submit(MachineSocketStore store, MachinePipeDetector detector, String machineId,
            BlockPos masterPos, Direction facing, @Nullable Level level,
            PoseStack poseStack, SubmitNodeCollector collector) {
        submit(store, detector, machineId, masterPos, facing, level, poseStack, collector,
                LightCoordsUtil.FULL_BRIGHT);
    }

    /** Same as {@link #submit} with an explicit fallback light for cells whose level is unavailable. */
    public static void submit(MachineSocketStore store, MachinePipeDetector detector, String machineId,
            BlockPos masterPos, Direction facing, @Nullable Level level,
            PoseStack poseStack, SubmitNodeCollector collector, int packedLight) {
        if (level == null || facing == null || facing.getAxis().isVertical()) {
            return;
        }
        if (store == null || detector == null) {
            return;
        }
        var sockets = store.find(machineId).orElse(null);
        if (sockets == null) {
            return;
        }
        for (var cell : sockets.cells()) {
            var offset = cell.worldOffset(facing);
            BlockPos cellPos = masterPos.offset(offset);
            int light = com.kuronami.molta.client.MoltaLighting.lightCoords(level, cellPos);
            poseStack.pushPose();
            poseStack.translate(offset.getX(), offset.getY(), offset.getZ());
            for (Map.Entry<LocalFace, Double> face : cell.faceLengthsPx().entrySet()) {
                double lengthPx = face.getValue();
                if (lengthPx <= 0.0) {
                    continue;
                }
                Direction towardPipe = face.getKey().worldDirection(facing);
                BlockPos neighborPos = cellPos.relative(towardPipe);
                if (!level.isLoaded(neighborPos)) {
                    continue;
                }
                MachinePipeDetector.PipeKind pipe = detector.detect(
                        level.getBlockState(neighborPos), towardPipe.getOpposite()).orElse(null);
                if (pipe == null) {
                    continue;
                }
                submitSocket(poseStack, collector, pipe, towardPipe, lengthPx,
                        sockets.socketHalfPx(), light);
            }
            poseStack.popPose();
        }
    }

    private static void submitSocket(PoseStack poseStack, SubmitNodeCollector collector,
            MachinePipeDetector.PipeKind pipe, Direction towardPipe, double lengthPx, double halfPx, int light) {
        int axis = axisIndex(towardPipe);
        int step = stepOf(towardPipe);
        float length = (float) (lengthPx / 16.0);
        float half = (float) (halfPx / 16.0);

        float[] tubeMin = centred(half);
        float[] tubeMax = centred(-half);
        // The tube runs from the boundary (the face toward the pipe) inward by the socket length.
        if (step > 0) {
            tubeMin[axis] = 1.0F - length;
            tubeMax[axis] = 1.0F;
        } else {
            tubeMin[axis] = 0.0F;
            tubeMax[axis] = length;
        }
        submitBox(poseStack, collector, RenderTypes.entityCutout(pipe.tube()), tubeMin, tubeMax, light,
                (pos, normal) -> tubeUv(pos, normal, axis, step));

        // The flange plate caps the body end of the tube, overlapping its last pixel.
        float flangeHalf = (float) (FLANGE_HALF_PX / 16.0);
        float flangeThickness = (float) (FLANGE_THICKNESS_PX / 16.0);
        float[] flangeMin = centred(flangeHalf);
        float[] flangeMax = centred(-flangeHalf);
        if (step > 0) {
            flangeMin[axis] = 1.0F - length;
            flangeMax[axis] = Math.min(1.0F, flangeMin[axis] + flangeThickness);
        } else {
            flangeMax[axis] = length;
            flangeMin[axis] = Math.max(0.0F, flangeMax[axis] - flangeThickness);
        }
        submitBox(poseStack, collector, RenderTypes.entityCutout(pipe.flange()), flangeMin, flangeMax, light,
                (pos, normal) -> stretchedUv(pos, normal, flangeMin, flangeMax));
    }

    private static float[] centred(float half) {
        return new float[] {0.5F - half, 0.5F - half, 0.5F - half};
    }

    /** Tube UVs: across the tube the same 4..12px band the pipe arms use, along it the depth run. */
    private static float[] tubeUv(float[] pos, float[] normal, int axis, int step) {
        int normalAxis = dominantAxis(normal);
        if (normalAxis == axis) {
            int uAxis = (axis + 1) % 3;
            int vAxis = (axis + 2) % 3;
            return new float[] {pos[uAxis], pos[vAxis]};
        }
        int acrossAxis = 3 - axis - normalAxis;
        float along = step > 0 ? 1.0F - pos[axis] : pos[axis];
        return new float[] {pos[acrossAxis], along};
    }

    /** Whole-texture UVs, stretched over each face (the flange plate design covers its full face). */
    private static float[] stretchedUv(float[] pos, float[] normal, float[] min, float[] max) {
        int normalAxis = dominantAxis(normal);
        int uAxis = (normalAxis + 1) % 3;
        int vAxis = (normalAxis + 2) % 3;
        return new float[] {
            (pos[uAxis] - min[uAxis]) / (max[uAxis] - min[uAxis]),
            (pos[vAxis] - min[vAxis]) / (max[vAxis] - min[vAxis]),
        };
    }

    private static void submitBox(PoseStack poseStack, SubmitNodeCollector collector, RenderType renderType,
            float[] min, float[] max, int light, UvMapper uvMapper) {
        float[][] corners = new float[8][3];
        for (int i = 0; i < 8; i++) {
            corners[i] = new float[] {
                (i & 1) != 0 ? max[0] : min[0],
                (i & 2) != 0 ? max[1] : min[1],
                (i & 4) != 0 ? max[2] : min[2],
            };
        }
        collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            for (int face = 0; face < FACES.length; face++) {
                float[] normal = NORMALS[face];
                int shade = shadeOf(normal);
                for (int cornerIndex : FACES[face]) {
                    float[] pos = corners[cornerIndex];
                    float[] uv = uvMapper.map(pos, normal);
                    consumer.addVertex(pose, pos[0], pos[1], pos[2])
                            .setColor(shade, shade, shade, 255)
                            .setUv(uv[0], uv[1])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(pose, normal[0], normal[1], normal[2]);
                }
            }
        });
    }

    /** Vanilla's per-face brightness, so the tube shades like the pipe stock around it. */
    private static int shadeOf(float[] normal) {
        if (normal[1] > 0.5F) {
            return 255;
        }
        if (normal[1] < -0.5F) {
            return 128;
        }
        if (normal[2] != 0.0F) {
            return 204;
        }
        return 153;
    }

    private static int axisIndex(Direction direction) {
        return switch (direction) {
            case EAST, WEST -> 0;
            case UP, DOWN -> 1;
            case NORTH, SOUTH -> 2;
        };
    }

    private static int stepOf(Direction direction) {
        return direction.getStepX() + direction.getStepY() + direction.getStepZ();
    }

    private static int dominantAxis(float[] normal) {
        if (normal[0] != 0.0F) {
            return 0;
        }
        return normal[1] != 0.0F ? 1 : 2;
    }
}
