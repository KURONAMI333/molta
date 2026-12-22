package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import java.util.HashMap;
import java.util.Map;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Draws the cells a large multi-block machine will occupy while the player aims at a block with
 * its item in hand: a white frame when the machine can be placed there, a red frame when it
 * cannot, plus a red frame around each obstructed cell.
 *
 * <p>Client-only: the draw call is wired up by the loader registration files in this template
 * (NeoForge {@code SubmitCustomGeometryEvent}, Fabric {@code WorldRenderEvents}), never touched on a
 * dedicated server. Machines are opted in with {@link #register}.
 */
public final class MachinePlacementPreviewRenderer {

    private static final int BLOCKED_OUTLINE_COLOR = ARGB.colorFromFloat(0.9F, 1.0F, 0.33F, 0.33F);
    private static final float BLOCKED_OUTLINE_WIDTH = 2.0F;

    private MachinePlacementPreviewRenderer() {
    }

    private record Target(Block block, MachineFootprint footprint) {
    }

    private static final Map<net.minecraft.world.item.Item, Target> TARGETS = new HashMap<>();

    /**
     * Registers one machine item for the preview. Call once per machine from client or mod
     * initialization (for example alongside the block registration):
     * <pre>{@code
     * MachinePlacementPreviewRenderer.register(MyContent.MACHINE_ITEM.get(), MyContent.MACHINE.get(), MyMachine.FOOTPRINT);
     * }</pre>
     *
     * @param item      the item players hold (usually the machine's {@code BlockItem})
     * @param block     the controller block, checked with {@code getStateForPlacement}
     * @param footprint the cells the machine will occupy
     */
    public static void register(net.minecraft.world.item.Item item, Block block,
            MachineFootprint footprint) {
        TARGETS.put(item, new Target(block, footprint));
    }

    /**
     * Draw-phase entry point for both loaders. The pose stack is already moved by the camera
     * translation, so block coordinates go in relative to {@code cameraPosition}.
     */
    public static void render(PoseStack poseStack, SubmitNodeCollector collector, Vec3 cameraPosition) {
        if (poseStack == null || collector == null || cameraPosition == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || com.kuronami.molta.client.MoltaClientCompat.currentScreen() != null
                || minecraft.player.isSpectator()) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult blockHit)
                || blockHit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        InteractionHand hand = null;
        ItemStack stack = null;
        Target target = null;
        for (InteractionHand candidate : new InteractionHand[] {InteractionHand.MAIN_HAND,
                InteractionHand.OFF_HAND}) {
            ItemStack held = minecraft.player.getItemInHand(candidate);
            Target candidateTarget = targetOf(held);
            if (candidateTarget != null) {
                hand = candidate;
                stack = held;
                target = candidateTarget;
                break;
            }
        }
        if (target == null || !(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }

        BlockPlaceContext context = new BlockPlaceContext(minecraft.player, hand, stack, blockHit);
        BlockPlaceContext updated = blockItem.updatePlacementContext(context);
        if (updated == null) {
            return;
        }
        BlockPos master = updated.getClickedPos();
        Direction facing = updated.getHorizontalDirection().getOpposite();
        List<BlockPos> occupied = MachinePlacementSupport.occupiedPositions(master, facing,
                target.footprint());
        List<BlockPos> blocked = MachinePlacementSupport.blockedPositions(level, master, facing,
                target.footprint(), updated);
        boolean canPlace = updated.canPlace() && target.block().getStateForPlacement(updated) != null
                && blocked.isEmpty();

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : occupied) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        // A light-blue outline of the footprint on the ground with a faint glow rising from its
        // edges; red when the machine cannot be placed.
        float red = canPlace ? 0.47F : 1.0F;
        float green = canPlace ? 0.85F : 0.33F;
        float blue = canPlace ? 1.0F : 0.33F;
        double camX = cameraPosition.x;
        double camY = cameraPosition.y;
        double camZ = cameraPosition.z;
        double x0 = minX - camX;
        double z0 = minZ - camZ;
        double x1 = maxX + 1.0D - camX;
        double z1 = maxZ + 1.0D - camZ;
        double y0 = minY + 0.02D - camY;
        double height = Math.min(1.0D, maxY + 1.0D - minY) * 0.85D;

        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, glow) -> {
            glowWall(glow, pose, x0, z0, x1, z0, y0, height, red, green, blue);
            glowWall(glow, pose, x1, z0, x1, z1, y0, height, red, green, blue);
            glowWall(glow, pose, x1, z1, x0, z1, y0, height, red, green, blue);
            glowWall(glow, pose, x0, z1, x0, z0, y0, height, red, green, blue);
        });

        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, lines) -> {
            line(lines, pose, x0, y0, z0, x1, y0, z0, red, green, blue);
            line(lines, pose, x1, y0, z0, x1, y0, z1, red, green, blue);
            line(lines, pose, x1, y0, z1, x0, y0, z1, red, green, blue);
            line(lines, pose, x0, y0, z1, x0, y0, z0, red, green, blue);
        });
        if (!canPlace) {
            for (BlockPos pos : blocked) {
                double bx = pos.getX() - camX;
                double by = pos.getY() - camY;
                double bz = pos.getZ() - camZ;
                poseStack.pushPose();
                poseStack.translate(bx, by, bz);
                com.kuronami.molta.client.MoltaClientCompat.submitShapeOutline(collector, poseStack, Shapes.block(), RenderTypes.lines(),
                        BLOCKED_OUTLINE_COLOR, BLOCKED_OUTLINE_WIDTH, true);
                poseStack.popPose();
            }
        }
    }

    /** One vertical glow quad from the ground edge up, fading to nothing; drawn from both sides. */
    private static void glowWall(VertexConsumer consumer, PoseStack.Pose pose,
            double ax, double az, double bx, double bz, double y0, double height,
            float r, float g, float b) {
        float bottomAlpha = 0.24F;
        float x0 = (float) ax;
        float z0 = (float) az;
        float x1 = (float) bx;
        float z1 = (float) bz;
        float yb = (float) y0;
        float yt = (float) (y0 + height);
        consumer.addVertex(pose, x0, yb, z0).setColor(r, g, b, bottomAlpha);
        consumer.addVertex(pose, x1, yb, z1).setColor(r, g, b, bottomAlpha);
        consumer.addVertex(pose, x1, yt, z1).setColor(r, g, b, 0.0F);
        consumer.addVertex(pose, x0, yt, z0).setColor(r, g, b, 0.0F);
        consumer.addVertex(pose, x0, yt, z0).setColor(r, g, b, 0.0F);
        consumer.addVertex(pose, x1, yt, z1).setColor(r, g, b, 0.0F);
        consumer.addVertex(pose, x1, yb, z1).setColor(r, g, b, bottomAlpha);
        consumer.addVertex(pose, x0, yb, z0).setColor(r, g, b, bottomAlpha);
    }

    private static void line(VertexConsumer consumer, PoseStack.Pose pose, double ax, double ay,
            double az, double bx, double by, double bz, float r, float g, float b) {
        float nx = (float) (bx - ax);
        float ny = (float) (by - ay);
        float nz = (float) (bz - az);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 0) {
            nx /= len;
            ny /= len;
            nz /= len;
        }
        consumer.addVertex(pose, (float) ax, (float) ay, (float) az).setColor(r, g, b, 1.0F)
                .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, (float) bx, (float) by, (float) bz).setColor(r, g, b, 1.0F)
                .setNormal(pose, nx, ny, nz);
    }

    private static Target targetOf(ItemStack stack) {
        return TARGETS.get(stack.getItem());
    }
}
