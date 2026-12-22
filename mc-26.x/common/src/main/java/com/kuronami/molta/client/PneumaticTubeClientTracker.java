package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.TubePathLogic;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.lang.ref.WeakReference;

/**
 * Client-side pneumatic tube capsules: each accepted transit is drawn as
 * the travelling {@link ItemStack} interpolated along its pipe route in a
 * normalized window of at most {@link TubePathLogic#MAX_DURATION_TICKS}
 * ticks. At most {@link TubePathLogic#MAX_CAPSULES} capsules are kept;
 * arrival pops a small steam jet and a cooldown-guarded whoosh.
 */
public final class PneumaticTubeClientTracker {

    private static final float ITEM_SCALE = 0.34F;
    private static final long WHOOSH_COOLDOWN_TICKS = 4L;

    private record Capsule(TubePathLogic.P start, byte[] dirSteps, ItemStack stack,
            long startTick, int durationTicks) {
    }

    private static final Deque<Capsule> CAPSULES = new ArrayDeque<>();
    private static long lastWhooshTick = Long.MIN_VALUE / 2L;
    private static WeakReference<ClientLevel> lastLevel;

    private PneumaticTubeClientTracker() {
    }

    /** Queues one transit for drawing (called from the network handler, main thread). */
    public static void accept(BlockPos startPos, byte[] dirSteps, Identifier itemId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.level == null || startPos == null || itemId == null) {
            return;
        }
        var holder = BuiltInRegistries.ITEM.get(itemId).orElse(null);
        if (holder == null) {
            return;
        }
        Item item = holder.value();
        ItemStack stack = new ItemStack(item);
        if (stack.isEmpty()) {
            return;
        }
        byte[] steps = TubePathLogic.clamp(dirSteps);
        long now = minecraft.level.getGameTime();
        while (CAPSULES.size() >= TubePathLogic.MAX_CAPSULES) {
            CAPSULES.pollFirst();
        }
        CAPSULES.addLast(new Capsule(
                new TubePathLogic.P(startPos.getX(), startPos.getY(), startPos.getZ()),
                steps, stack, now, TubePathLogic.normalizedDurationTicks(steps.length)));
    }

    /** Drops every queued capsule (world exit / dimension change). */
    public static void clear() {
        CAPSULES.clear();
    }

    public static void onLoggingOut() {
        clear();
    }

    public static void onDimensionChanged() {
        clear();
    }

    public static void onRenderAfterEntities(PoseStack poseStack, SubmitNodeCollector collector,
            Vec3 cameraPos, float tickProgress) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            clear();
            lastLevel = null;
            return;
        }
        // Dimension change (also in multiplayer): drop capsules queued for
        // the previous level instance instead of drawing them here.
        if (lastLevel == null || lastLevel.get() != level) {
            clear();
            lastLevel = new WeakReference<>(level);
        }
        if (CAPSULES.isEmpty()) {
            return;
        }
        long nowTick = level.getGameTime();

        var iterator = CAPSULES.iterator();
        while (iterator.hasNext()) {
            Capsule capsule = iterator.next();
            double elapsed = (nowTick - capsule.startTick()) + tickProgress;
            double progress = capsule.durationTicks() <= 0 ? 1.0D
                    : elapsed / (double) capsule.durationTicks();
            boolean arrived = progress >= 1.0D;
            double[] at = TubePathLogic.interpolate(capsule.start(), capsule.dirSteps(),
                    Math.max(0.0D, Math.min(1.0D, progress)));
            double worldX = at[0] + 0.5D;
            double worldY = at[1] + 0.5D;
            double worldZ = at[2] + 0.5D;
            if (arrived) {
                iterator.remove();
                spawnArrival(level, worldX, worldY, worldZ, nowTick);
                continue;
            }
            drawCapsule(minecraft, level, collector, poseStack, capsule, worldX, worldY, worldZ,
                    cameraPos, elapsed);
        }
    }

    private static void drawCapsule(Minecraft minecraft, ClientLevel level, SubmitNodeCollector collector,
            PoseStack poseStack, Capsule capsule, double worldX, double worldY, double worldZ,
            Vec3 cameraPos, double elapsedTicks) {
        BlockPos lightPos = BlockPos.containing(worldX, worldY, worldZ);
        int light = MoltaLighting.lightCoords(level, lightPos);
        ItemModelResolver resolver = minecraft.getItemModelResolver();
        ItemStackRenderState itemState = new ItemStackRenderState();
        resolver.updateForTopItem(itemState, capsule.stack(), ItemDisplayContext.FIXED, level, null, 0);
        if (itemState.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(worldX - cameraPos.x, worldY - cameraPos.y, worldZ - cameraPos.z);
        MoltaPose.rotate(poseStack, Axis.YP, (float) (elapsedTicks * 18.0D % 360.0D));
        MoltaPose.rotate(poseStack, Axis.XP, 35.0F);
        poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
        itemState.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    private static void spawnArrival(ClientLevel level, double x, double y, double z, long nowTick) {
        level.addParticle(ModParticles.STEAM_JET.get(), x, y, z, 0.0D, 0.04D, 0.0D);
        level.addParticle(ModParticles.STEAM_JET.get(), x + 0.08D, y, z, 0.03D, 0.03D, 0.0D);
        level.addParticle(ModParticles.STEAM_JET.get(), x - 0.08D, y, z, -0.03D, 0.03D, 0.0D);
        if (nowTick - lastWhooshTick >= WHOOSH_COOLDOWN_TICKS) {
            lastWhooshTick = nowTick;
            MoltaSoundCues.playTubeWhooshLocal(level, BlockPos.containing(x, y, z), 0.45F);
        }
    }
}
