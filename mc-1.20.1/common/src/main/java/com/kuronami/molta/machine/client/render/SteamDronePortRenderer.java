package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * 2x1x2 steam drone port renderer: GeckoLib model shifted into its
 * right-hand footprint, emissive glow layer, and the deploy / idle /
 * idle_empty / takeoff / landing / short_flight clips driven by the block
 * entity's flight state machine. Long-range flights keep the OriTech-style
 * high-altitude clips. Short-range flights (&le; 36 blocks) are rendered by
 * translating the {@code drone_pivot} bone every frame from the continuous
 * game-time plus partial tick, so the drone lifts off, arcs low over the
 * ground, lands on the receiving pad, unloads, and returns at full frame rate.
 */
public class SteamDronePortRenderer extends GeoBlockRenderer<SteamDronePortBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_drone_port.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/steam_drone_port.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_drone_port.animation.json");

    /** Model-space pivot of {@code drone_pivot} (geo JSON [0, 11, 8] units, X mirrored by GeckoLib). */
    private static final double DRONE_PIVOT_X = 0.0;
    private static final double DRONE_PIVOT_Y = 11.0 / 16.0;
    private static final double DRONE_PIVOT_Z = 8.0 / 16.0;
    private static final double LIFT_BASE = 2.2;
    private static final double LIFT_EXTRA_MAX = 2.0;
    private static final double ARCH_DISTANCE_GAIN = 0.08;
    private static final double ARCH_BOOST_MAX = 2.2;
    private static final float MAX_PITCH_RAD = (float) Math.toRadians(12.0);

    private static final GeoModel<SteamDronePortBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamDronePortBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamDronePortBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamDronePortBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamDronePortRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void defaultRender(PoseStack poseStack, SteamDronePortBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        Direction facing = animatable.getBlockState().getValue(SteamDronePortBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        poseStack.popPose();
        }


    @Override
    public void renderRecursively(PoseStack poseStack, SteamDronePortBlockEntity animatable, GeoBone bone,
            RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
            float partialTick, int packedLight, int packedOverlay,
            float red, float green, float blue, float alpha) {
        if ("drone_pivot".equals(bone.getName()) && animatable.isShortRangeFlightActive()) {
            FlightPose pose = computeShortFlightPose(animatable, partialTick);
            if (pose != null) {
                poseStack.pushPose();
                // The pose stack here is the port's model space (after GeoBlockRenderer's
                // facing rotation), so the world-space port-to-port delta is converted into
                // local model coordinates before translating the drone pivot.
                poseStack.translate(pose.x(), pose.y(), pose.z());
                poseStack.translate(DRONE_PIVOT_X, DRONE_PIVOT_Y, DRONE_PIVOT_Z);
                poseStack.mulPose(Axis.YP.rotation(pose.yawRad()));
                poseStack.mulPose(Axis.XP.rotation(-pose.pitchRad()));
                poseStack.translate(-DRONE_PIVOT_X, -DRONE_PIVOT_Y, -DRONE_PIVOT_Z);
                super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                        isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
                poseStack.popPose();
                return;
            }
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /** Model-space displacement and orientation of the drone at one render frame. */
    private record FlightPose(double x, double y, double z, float yawRad, float pitchRad) {
    }

    private static FlightPose computeShortFlightPose(SteamDronePortBlockEntity port, float partialTick) {
        Level level = port.getLevel();
        if (level == null) {
            return null;
        }
        int legTicks = port.getShortRangeLegTicks();
        if (legTicks <= 0) {
            return null;
        }
        double leg = legTicks;
        double dwell = SteamDronePortBlockEntity.SHORT_DWELL_TICKS;
        double total = leg * 2.0 + dwell;
        double elapsed = (level.getGameTime() - port.getFlightStartGameTime()) + partialTick;
        if (elapsed < 0.0) {
            elapsed = 0.0;
        } else if (elapsed > total) {
            elapsed = total;
        }

        Vec3 sourcePad = port.getPadWorldCenter();
        double worldDx = port.getTargetPadX() - sourcePad.x;
        double worldDy = port.getTargetPadY() - sourcePad.y;
        double worldDz = port.getTargetPadZ() - sourcePad.z;
        Direction facing = port.getBlockState().getValue(SteamDronePortBlock.FACING);
        double[] local = worldDeltaToModel(facing, worldDx, worldDz);
        double targetX = local[0];
        double targetZ = local[1];
        double targetY = worldDy;

        double horizDist = Math.sqrt(worldDx * worldDx + worldDz * worldDz);
        double liftHeight = LIFT_BASE + Math.min(LIFT_EXTRA_MAX, horizDist * ARCH_DISTANCE_GAIN);
        double archBoost = Math.min(ARCH_BOOST_MAX, horizDist * ARCH_DISTANCE_GAIN);

        double[] out = new double[3];
        double yaw;
        double pitch;
        if (elapsed <= leg) {
            double u = elapsed / leg;
            yaw = evaluateLeg(u, 0.0, 0.0, 0.0, targetX, targetY, targetZ,
                    liftHeight, archBoost, out);
            pitch = currentPitch(u);
        } else if (elapsed <= leg + dwell) {
            // Unloading on the receiver pad: sit still on the pad centre.
            out[0] = targetX;
            out[1] = targetY;
            out[2] = targetZ;
            yaw = 0.0;
            pitch = 0.0;
        } else {
            double u = (elapsed - leg - dwell) / leg;
            yaw = evaluateLeg(u, targetX, targetY, targetZ, 0.0, 0.0, 0.0,
                    liftHeight, archBoost, out);
            pitch = currentPitch(u);
        }
        return new FlightPose(out[0], out[1], out[2], (float) yaw, (float) pitch);
    }

    /**
     * Converts a world-space horizontal displacement into the port model's local
     * X/Z, inverting GeckoLib's {@code rotateBlock} for the controller facing
     * (NORTH 0, WEST 90, SOUTH 180, EAST 270 degrees around Y).
     */
    public static double[] worldDeltaToModel(Direction facing, double worldDx, double worldDz) {
        return SteamDronePortBlockEntity.worldDeltaToModel(facing, worldDx, worldDz);
    }

    /**
     * Evaluates one leg from {@code from} to {@code to} at normalized progress
     * {@code u}: vertical lift-off, low parabolic cruise, then vertical landing.
     * Writes the local offset into {@code out} and returns the yaw (radians)
     * facing along the travel direction, blended to zero at both pads.
     */
    private static double evaluateLeg(double u, double fromX, double fromY, double fromZ,
            double toX, double toY, double toZ, double liftHeight, double archBoost, double[] out) {
        double p = Math.max(0.0, Math.min(1.0, u));
        double x;
        double y;
        double z;
        double yawWeight;
        if (p <= 0.22) {
            double t = smoothstep(p / 0.22);
            x = fromX;
            z = fromZ;
            y = fromY + liftHeight * t;
            yawWeight = t;
        } else if (p <= 0.78) {
            double t = easeInOutCubic((p - 0.22) / 0.56);
            x = fromX + (toX - fromX) * t;
            z = fromZ + (toZ - fromZ) * t;
            y = fromY + (toY - fromY) * t + liftHeight + archBoost * Math.sin(Math.PI * t);
            yawWeight = 1.0;
        } else {
            double t = easeOutCubic((p - 0.78) / 0.22);
            x = toX;
            z = toZ;
            y = toY + liftHeight * (1.0 - t);
            yawWeight = 1.0 - t;
        }
        out[0] = x;
        out[1] = y;
        out[2] = z;
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0e-6) {
            return 0.0;
        }
        // The drone's nose points along model -Z at rest; yaw so -Z aligns with travel.
        double yaw = Math.atan2(-dx, -dz);
        return yaw * yawWeight;
    }

    private static double currentPitch(double u) {
        double p = Math.max(0.0, Math.min(1.0, u));
        if (p <= 0.22 || p >= 0.78) {
            return 0.0;
        }
        double t = easeInOutCubic((p - 0.22) / 0.56);
        return MAX_PITCH_RAD * Math.sin(Math.PI * t);
    }

    private static double smoothstep(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    private static double easeInOutCubic(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c < 0.5 ? 4.0 * c * c * c : 1.0 - Math.pow(-2.0 * c + 2.0, 3.0) / 2.0;
    }

    private static double easeOutCubic(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        double inv = 1.0 - c;
        return 1.0 - inv * inv * inv;
    }

    @Override
    public boolean shouldRenderOffScreen(SteamDronePortBlockEntity blockEntity) {
        // A short-range drone is rendered by the sender while it lands on and unloads at the
        // receiver. With only frustum culling the sender drops out of visibleSections when it is
        // behind or far from the camera, hiding the drone on the receiving pad. Always render
        // off-screen like the other large machines; the inflated render box still culls by frustum.
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamDronePortBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamDronePortBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        BlockPos target = be.getTargetPos();
        if (target != null && pos.distSqr(target) <= SteamDronePortBlockEntity.SHORT_RANGE_MAX_DISTANCE
                * SteamDronePortBlockEntity.SHORT_RANGE_MAX_DISTANCE) {
            // Cover the whole short-range route so neither port's frame culls the drone in flight.
            double routeMinX = Math.min(minX, target.getX() - 1.0);
            double routeMinY = Math.min(minY, target.getY());
            double routeMinZ = Math.min(minZ, target.getZ() - 1.0);
            double routeMaxX = Math.max(maxX + 1.0, target.getX() + 2.0);
            double routeMaxY = Math.max(maxY + 1.0, target.getY() + 1.0);
            double routeMaxZ = Math.max(maxZ + 1.0, target.getZ() + 2.0);
            // Low cruise alone peaks 6.4 blocks up (lift + arch), so inflate past that.
            return new AABB(routeMinX, routeMinY, routeMinZ, routeMaxX, routeMaxY, routeMaxZ).inflate(8.0);
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(32.0);
        }
}
