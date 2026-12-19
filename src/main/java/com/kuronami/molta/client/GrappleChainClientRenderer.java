package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Client-side renderer for active steam grapple shots: draws an alternating
 * brass and cast-iron 3D chain with decaying sag plus a golden anchor hook at
 * the target point.
 */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class GrappleChainClientRenderer {

    private static final int MAX_ACTIVE_LINES = 32;

    private record GrappleLine(
            int playerEntityId,
            Vec3 fallbackStart,
            Vec3 target,
            boolean highPressure,
            long startTick,
            int durationTicks) {
    }

    private static final Deque<GrappleLine> LINES = new ArrayDeque<>();
    private static WeakReference<ClientLevel> lastLevel;

    private GrappleChainClientRenderer() {
    }

    /** Queues one grapple chain for rendering (called on the client main thread). */
    public static void accept(int playerEntityId, double startX, double startY, double startZ,
            double targetX, double targetY, double targetZ, boolean highPressure, int durationTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        long now = minecraft.level.getGameTime();
        while (LINES.size() >= MAX_ACTIVE_LINES) {
            LINES.pollFirst();
        }
        LINES.addLast(new GrappleLine(
                playerEntityId,
                new Vec3(startX, startY, startZ),
                new Vec3(targetX, targetY, targetZ),
                highPressure,
                now,
                Math.max(1, durationTicks)));
    }

    /** Drops every tracked grapple line (logout / level change). */
    public static void clear() {
        LINES.clear();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        lastLevel = null;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            clear();
            lastLevel = null;
            return;
        }
        if (lastLevel == null || lastLevel.get() != level) {
            clear();
            lastLevel = new WeakReference<>(level);
        }
        if (LINES.isEmpty()) {
            return;
        }

        long nowTick = level.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cameraPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType lineType = RenderType.lines();
        VertexConsumer lines = buffers.getBuffer(lineType);
        PoseStack.Pose pose = poseStack.last();

        boolean drewAny = false;
        var iterator = LINES.iterator();
        while (iterator.hasNext()) {
            GrappleLine line = iterator.next();
            double elapsed = (nowTick - line.startTick()) + partialTick;
            if (elapsed >= line.durationTicks()) {
                iterator.remove();
                continue;
            }
            if (elapsed < 0.0D) {
                elapsed = 0.0D;
            }
            Vec3 start = resolveStartPos(minecraft, level, line, partialTick);
            double extend = Math.min(1.0D, elapsed / 1.6D);
            double ease = 1.0D - (1.0D - extend) * (1.0D - extend);
            Vec3 tip = start.lerp(line.target(), ease);
            float alpha = (float) Math.max(0.05D, Math.min(1.0D, (line.durationTicks() - elapsed) / 3.0D));
            if (drawChainAndHook(lines, pose, cameraPos, start, tip, elapsed, line.durationTicks(),
                    line.highPressure(), alpha)) {
                drewAny = true;
            }
        }
        if (drewAny) {
            buffers.endBatch(lineType);
        }
    }

    private static Vec3 resolveStartPos(Minecraft minecraft, ClientLevel level,
            GrappleLine line, float partialTick) {
        Entity entity = level.getEntity(line.playerEntityId());
        if (entity instanceof Player shooter && shooter.isAlive()) {
            double armSign = shooter.getMainArm() == HumanoidArm.RIGHT ? 1.0D : -1.0D;
            if (shooter == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
                Vec3 eye = shooter.getEyePosition(partialTick);
                Vec3 look = shooter.getViewVector(partialTick);
                Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
                if (right.lengthSqr() < 1.0E-6D) {
                    right = new Vec3(1.0D, 0.0D, 0.0D);
                } else {
                    right = right.normalize();
                }
                return eye.add(look.scale(0.32D))
                        .add(right.scale(armSign * 0.24D))
                        .add(0.0D, -0.20D, 0.0D);
            }
            float bodyYaw = Mth.lerp(partialTick, shooter.yBodyRotO, shooter.yBodyRot);
            double rad = Math.toRadians(bodyYaw);
            double rightX = -Math.cos(rad) * 0.34D * armSign;
            double rightZ = -Math.sin(rad) * 0.34D * armSign;
            return shooter.getPosition(partialTick)
                    .add(rightX, shooter.getBbHeight() * 0.58D, rightZ);
        }
        return line.fallbackStart();
    }

    private static boolean drawChainAndHook(VertexConsumer lines, PoseStack.Pose pose, Vec3 cameraPos,
            Vec3 start, Vec3 tip, double elapsed, int durationTicks, boolean highPressure, float alpha) {
        Vec3 span = tip.subtract(start);
        double dist = span.length();
        if (!(dist > 1.0E-4D) || !Double.isFinite(dist)) {
            return false;
        }
        Vec3 dir = span.scale(1.0D / dist);
        Vec3 refUp = Math.abs(dir.y) > 0.96D
                ? new Vec3(1.0D, 0.0D, 0.0D)
                : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 side = dir.cross(refUp).normalize();
        Vec3 up = side.cross(dir).normalize();

        double progress = Math.max(0.0D, Math.min(1.0D, elapsed / (double) durationTicks));
        double sagMax = Math.min(0.42D, dist * 0.038D) * Math.max(0.0D, 1.0D - progress * 1.35D);
        double snapVibration = Math.sin(elapsed * 2.1D) * Math.exp(-elapsed * 0.45D)
                * Math.min(0.07D, dist * 0.008D);

        int segments = Math.max(10, Math.min(48, (int) Math.ceil(dist * 2.4D)));
        double linkHalfWidth = highPressure ? 0.048D : 0.040D;

        Vec3 prevCenter = chainPoint(start, tip, dir, side, up, 0.0D, sagMax, snapVibration);
        for (int i = 0; i < segments; i++) {
            double t1 = (double) (i + 1) / (double) segments;
            Vec3 nextCenter = chainPoint(start, tip, dir, side, up, t1, sagMax, snapVibration);

            boolean isBrass = (i % 2) == 0;
            float r;
            float g;
            float b;
            if (isBrass) {
                r = highPressure ? 0.95F : 0.86F;
                g = highPressure ? 0.78F : 0.67F;
                b = highPressure ? 0.30F : 0.25F;
            } else {
                r = highPressure ? 0.32F : 0.23F;
                g = highPressure ? 0.35F : 0.25F;
                b = highPressure ? 0.40F : 0.29F;
            }

            // Alternate link orientation between horizontal and vertical planes for a 3D chain look.
            Vec3 axis = isBrass ? side.scale(linkHalfWidth) : up.scale(linkHalfWidth);
            Vec3 mid = prevCenter.lerp(nextCenter, 0.5D);
            Vec3 linkA1 = prevCenter.add(axis.scale(0.45D));
            Vec3 linkA2 = prevCenter.subtract(axis.scale(0.45D));
            Vec3 linkM1 = mid.add(axis);
            Vec3 linkM2 = mid.subtract(axis);
            Vec3 linkB1 = nextCenter.add(axis.scale(0.45D));
            Vec3 linkB2 = nextCenter.subtract(axis.scale(0.45D));

            // Twin link edges + taut central tension core.
            emitLine(lines, pose, cameraPos, linkA1, linkM1, r, g, b, alpha);
            emitLine(lines, pose, cameraPos, linkM1, linkB1, r, g, b, alpha);
            emitLine(lines, pose, cameraPos, linkA2, linkM2, r, g, b, alpha);
            emitLine(lines, pose, cameraPos, linkM2, linkB2, r, g, b, alpha);
            emitLine(lines, pose, cameraPos, prevCenter, nextCenter,
                    highPressure ? 0.92F : 0.78F,
                    highPressure ? 0.74F : 0.60F,
                    highPressure ? 0.34F : 0.24F,
                    alpha * 0.9F);

            prevCenter = nextCenter;
        }

        drawGoldenHook(lines, pose, cameraPos, tip, dir, side, up, highPressure, alpha);
        return true;
    }

    private static Vec3 chainPoint(Vec3 start, Vec3 tip, Vec3 dir, Vec3 side, Vec3 up,
            double t, double sagMax, double snapVibration) {
        Vec3 base = start.lerp(tip, t);
        double envelope = Math.sin(Math.PI * t);
        double sag = -sagMax * envelope;
        double wave = snapVibration * envelope;
        return base.add(0.0D, sag, 0.0D).add(up.scale(wave));
    }

    private static void drawGoldenHook(VertexConsumer lines, PoseStack.Pose pose, Vec3 cameraPos,
            Vec3 tip, Vec3 dir, Vec3 side, Vec3 up, boolean highPressure, float alpha) {
        float r = 1.0F;
        float g = highPressure ? 0.88F : 0.80F;
        float b = highPressure ? 0.34F : 0.22F;

        Vec3 headBase = tip.subtract(dir.scale(0.24D));
        Vec3 spikeTip = tip.add(dir.scale(0.08D));
        emitLine(lines, pose, cameraPos, headBase, spikeTip, r, g, b, alpha);

        double prongBack = 0.26D;
        double prongSpread = 0.20D;
        Vec3[] radialDirs = {
                side,
                side.scale(-1.0D),
                up,
                up.scale(-1.0D)
        };
        for (Vec3 radial : radialDirs) {
            Vec3 joint = tip.subtract(dir.scale(0.06D)).add(radial.scale(prongSpread * 0.65D));
            Vec3 barb = tip.subtract(dir.scale(prongBack)).add(radial.scale(prongSpread));
            emitLine(lines, pose, cameraPos, tip, joint, r, g, b, alpha);
            emitLine(lines, pose, cameraPos, joint, barb, r, g, b, alpha);
        }
    }

    private static void emitLine(VertexConsumer consumer, PoseStack.Pose pose, Vec3 cameraPos,
            Vec3 a, Vec3 b, float r, float g, float bl, float alpha) {
        double ax = a.x - cameraPos.x;
        double ay = a.y - cameraPos.y;
        double az = a.z - cameraPos.z;
        double bx = b.x - cameraPos.x;
        double by = b.y - cameraPos.y;
        double bz = b.z - cameraPos.z;
        float nx = (float) (bx - ax);
        float ny = (float) (by - ay);
        float nz = (float) (bz - az);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1.0E-6F) {
            nx /= len;
            ny /= len;
            nz /= len;
        } else {
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
        }
        consumer.addVertex(pose, (float) ax, (float) ay, (float) az)
                .setColor(r, g, bl, alpha)
                .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, (float) bx, (float) by, (float) bz)
                .setColor(r, g, bl, alpha)
                .setNormal(pose, nx, ny, nz);
    }
}
