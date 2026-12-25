package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.logic.PipeFluidLevelLogic;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeVisual;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.client.MoltaFluidVisuals;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaTransfer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Fluid column inside a windowed straight pipe run. Only straight runs
 * ({@code STRAIGHT_X / Y / Z}) draw, inside the glass window bounds
 * (inner {@code 5.1..10.9} px across, {@code 2.5..13.5} px along the run).
 * Hot fluids (temperature at least 800, e.g. lava and molten metals) are
 * drawn full-bright so they glow through the window; cooler fluids use
 * the packed world light at the pipe.
 *
 * <p>Liquids rise and fall smoothly with the synced pool share, gas fills
 * the window, and a flowing pipe scrolls its fluid UVs toward the flow
 * direction. While the player wears dwarven goggles and aims at one pipe,
 * a small engraved brass chevron marks that block's flow direction.</p>
 */
public class FluidPipeRenderer<T extends FluidPipeBlockEntity>
        implements BlockEntityRenderer<T, FluidPipeRenderer.State> {
    private static final int FULL_BRIGHT = 15728880;
    private static final float INNER_MIN = 5.1F / 16.0F;
    private static final float INNER_MAX = 10.9F / 16.0F;
    private static final float RUN_MIN = 2.5F / 16.0F;
    private static final float RUN_MAX = 13.5F / 16.0F;
    private static final int SCROLL_SEGMENTS = 8;
    private static final float CHEVRON_CLEARANCE = 0.008F;
    private static final TagKey<Fluid> GASEOUS_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "gaseous"));

    private final Map<T, DisplayState> displayStates = new WeakHashMap<>();

    public static class State extends BlockEntityRenderState {
        boolean visible;
        float x0;
        float y0;
        float z0;
        float x1;
        float y1;
        float z1;
        Identifier fluidTexture;
        int red;
        int green;
        int blue;
        int alpha;
        int light;
        int flowDirOrdinal;
        float flowTime;
        boolean chevronVisible;
        PipeVisual chevronVisual;
        int chevronFlowOrdinal;
        int chevronBrassAlpha;
        int chevronCopperAlpha;
    }

    private static final class DisplayState {
        private float displayedFraction;
        private double lastRenderTime;
        private boolean initialized;
    }

    public FluidPipeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T be, State state, float partialTick, Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(be, state, breakProgress);
        state.visible = false;
        state.chevronVisible = false;
        double renderTime = (be.getLevel() != null ? be.getLevel().getGameTime() : 0L) + partialTick;
        extractGogglesChevron(be, state, renderTime);
        var blockState = be.getBlockState();
        if (!blockState.getValue(AbstractPipeBlock.WINDOWED)) {
            displayStates.remove(be);
            return;
        }
        MoltaFluidStack fluid = be.getRenderFluid();
        if (fluid == null || fluid.isEmpty() || fluid.getAmount() <= 0) {
            displayStates.remove(be);
            return;
        }
        PipeVisual visual = blockState.getValue(AbstractPipeBlock.SHAPE);
        float x0;
        float y0;
        float z0;
        float x1;
        float y1;
        float z1;
        switch (visual) {
            case STRAIGHT_X -> {
                x0 = RUN_MIN;
                x1 = RUN_MAX;
                y0 = INNER_MIN;
                y1 = INNER_MAX;
                z0 = INNER_MIN;
                z1 = INNER_MAX;
            }
            case STRAIGHT_Z -> {
                z0 = RUN_MIN;
                z1 = RUN_MAX;
                x0 = INNER_MIN;
                x1 = INNER_MAX;
                y0 = INNER_MIN;
                y1 = INNER_MAX;
            }
            case STRAIGHT_Y -> {
                y0 = RUN_MIN;
                y1 = RUN_MAX;
                x0 = INNER_MIN;
                x1 = INNER_MAX;
                z0 = INNER_MIN;
                z1 = INNER_MAX;
            }
            default -> {
                displayStates.remove(be);
                return;
            }
        }
        boolean gas = SteamSegment.isSteamFluid(fluid.getFluid()) || fluid.is(GASEOUS_TAG);
        int tankAmount = be.getTankAmountForRender();
        float targetFraction;
        if (gas) {
            targetFraction = PipeFluidLevelLogic.fillFraction(Math.max(1, tankAmount),
                    FluidPipeBlockEntity.CAPACITY_MB, true);
        } else if (tankAmount > 0) {
            targetFraction = PipeFluidLevelLogic.fillFraction(tankAmount,
                    FluidPipeBlockEntity.CAPACITY_MB, false);
        } else {
            // Only the transient flow streak remains: keep a subtle low surface.
            targetFraction = 0.15F;
        }
        DisplayState display = displayStates.computeIfAbsent(be, key -> new DisplayState());
        if (!display.initialized) {
            display.displayedFraction = targetFraction;
            display.initialized = true;
        } else {
            float dtTicks = (float) (renderTime - display.lastRenderTime);
            if (dtTicks < 0.0F) {
                dtTicks = 0.0F;
            } else if (dtTicks > 2.0F) {
                dtTicks = 2.0F;
            }
            display.displayedFraction = PipeFluidLevelLogic.smoothStep(
                    display.displayedFraction, targetFraction, dtTicks);
        }
        display.lastRenderTime = renderTime;
        y1 = PipeFluidLevelLogic.topY(y0, y1, display.displayedFraction);

        var fluidVisual = MoltaFluidVisuals.resolve(fluid);
        int tint = fluidVisual.argbTint();
        int alpha = (tint >>> 24) & 0xFF;
        if (alpha == 0) {
            alpha = 255;
        }
        boolean hot = MoltaTransfer.get().getFluidTemperature(fluid) >= 800;
        state.x0 = x0;
        state.y0 = y0;
        state.z0 = z0;
        state.x1 = x1;
        state.y1 = y1;
        state.z1 = z1;
        state.fluidTexture = fluidVisual.stillTexture();
        state.red = (tint >>> 16) & 0xFF;
        state.green = (tint >>> 8) & 0xFF;
        state.blue = tint & 0xFF;
        state.alpha = alpha;
        state.light = hot ? FULL_BRIGHT : state.lightCoords;
        state.flowDirOrdinal = be.getFlowDirOrdinal();
        state.flowTime = (float) (renderTime % 40.0D);
        state.visible = true;
    }

    /**
     * Marks a small antique-brass engraved chevron on the aimed pipe only,
     * shown while wearing dwarven goggles with fluid flowing through it.
     */
    private static <T extends FluidPipeBlockEntity> void extractGogglesChevron(T be, State state,
            double renderTime) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || be.getLevel() == null) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(be.getBlockPos())) {
            return;
        }
        ItemStack head = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
        if (head == null || !(head.getItem() instanceof DwarvenGogglesItem)) {
            return;
        }
        int flowOrdinal = be.getFlowDirOrdinal();
        if (flowOrdinal < 0 || flowOrdinal >= 6) {
            return;
        }
        PipeVisual visual = be.getBlockState().getValue(AbstractPipeBlock.SHAPE);
        if (visual == PipeVisual.JOINT) {
            return;
        }
        float fade = 0.88F + 0.12F * (float) Math.sin((renderTime % 50.0D) / 50.0D
                * Math.PI * 2.0D);
        state.chevronVisual = visual;
        state.chevronFlowOrdinal = flowOrdinal;
        state.chevronBrassAlpha = Math.max(0, Math.min(255, Math.round(210.0F * fade)));
        state.chevronCopperAlpha = Math.max(0, Math.min(255, Math.round(180.0F * fade)));
        state.chevronVisible = true;
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (state.visible) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                    .get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, state.fluidTexture));
            float x0 = state.x0;
            float y0 = state.y0;
            float z0 = state.z0;
            float x1 = state.x1;
            float y1 = state.y1;
            float z1 = state.z1;
            submitNodeCollector.submitCustomGeometry(poseStack,
                    RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (pose, consumer) -> {
                        int red = state.red;
                        int green = state.green;
                        int blue = state.blue;
                        int alpha = state.alpha;
                        int light = state.light;
                        int flowOrdinal = state.flowDirOrdinal;
                        Direction scrollDir = flowOrdinal >= 0 && flowOrdinal < 6
                                ? Direction.from3DDataValue(flowOrdinal) : null;
                        float time = state.flowTime;
                        float dx = x1 - x0;
                        float dy = y1 - y0;
                        float dz = z1 - z0;
                        // Six outward faces (same winding as the tank flange boxes).
                        drawFluidFace(pose, consumer, red, green, blue, alpha, light, sprite,
                                x0, y0, z0, dx, 0.0F, 0.0F, 0.0F, dy, 0.0F, 0.0F, 0.0F, -1.0F,
                                true, scrollDir, time);
                        drawFluidFace(pose, consumer, red, green, blue, alpha, light, sprite,
                                x0, y0, z1, dx, 0.0F, 0.0F, 0.0F, dy, 0.0F, 0.0F, 0.0F, 1.0F,
                                false, scrollDir, time);
                        drawFluidFace(pose, consumer, red, green, blue, alpha, light, sprite,
                                x0, y0, z0, 0.0F, 0.0F, dz, 0.0F, dy, 0.0F, -1.0F, 0.0F, 0.0F,
                                false, scrollDir, time);
                        drawFluidFace(pose, consumer, red, green, blue, alpha, light, sprite,
                                x1, y0, z1, 0.0F, 0.0F, -dz, 0.0F, dy, 0.0F, 1.0F, 0.0F, 0.0F,
                                false, scrollDir, time);
                        drawFluidFace(pose, consumer, red, green, blue, alpha, light, sprite,
                                x0, y1, z0, dx, 0.0F, 0.0F, 0.0F, 0.0F, dz, 0.0F, 1.0F, 0.0F,
                                false, scrollDir, time);
                        drawFluidFace(pose, consumer, red, green, blue, alpha, light, sprite,
                                x0, y0, z0, 0.0F, 0.0F, dz, dx, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F,
                                false, scrollDir, time);
                    });
        }
        if (state.chevronVisible) {
            PipeVisual visual = state.chevronVisual;
            int flowOrdinal = state.chevronFlowOrdinal;
            int brassAlpha = state.chevronBrassAlpha;
            int copperAlpha = state.chevronCopperAlpha;
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
                    (pose, consumer) -> {
                        Direction flow = Direction.from3DDataValue(flowOrdinal);
                        float fx = flow.getStepX();
                        float fy = flow.getStepY();
                        float fz = flow.getStepZ();
                        float high = 0.75F + CHEVRON_CLEARANCE;
                        float low = 0.25F - CHEVRON_CLEARANCE;
                        switch (visual) {
                            case STRAIGHT_X -> {
                                drawChevronFace(consumer, pose, 0.5F, high, 0.5F, 0.0F, 1.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, 0.5F, low, 0.5F, 0.0F, -1.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, 0.5F, 0.5F, low, 0.0F, 0.0F, -1.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, 0.5F, 0.5F, high, 0.0F, 0.0F, 1.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                            }
                            case STRAIGHT_Y -> {
                                drawChevronFace(consumer, pose, high, 0.5F, 0.5F, 1.0F, 0.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, low, 0.5F, 0.5F, -1.0F, 0.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, 0.5F, 0.5F, low, 0.0F, 0.0F, -1.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, 0.5F, 0.5F, high, 0.0F, 0.0F, 1.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                            }
                            case STRAIGHT_Z -> {
                                drawChevronFace(consumer, pose, 0.5F, high, 0.5F, 0.0F, 1.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, 0.5F, low, 0.5F, 0.0F, -1.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, high, 0.5F, 0.5F, 1.0F, 0.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                                drawChevronFace(consumer, pose, low, 0.5F, 0.5F, -1.0F, 0.0F, 0.0F,
                                        fx, fy, fz, brassAlpha, copperAlpha);
                            }
                            default -> {
                            }
                        }
                    });
        }
    }

    /**
     * One face of the fluid box, segmented along the flow axis while the
     * pipe is flowing so the texture scrolls inside the sprite bounds.
     */
    private static void drawFluidFace(PoseStack.Pose pose, VertexConsumer consumer,
            int red, int green, int blue, int alpha, int light, TextureAtlasSprite sprite,
            float p00x, float p00y, float p00z,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float nx, float ny, float nz,
            boolean flipOrder, Direction flowDir, float time) {
        float tu0 = sprite.getU0();
        float tu1 = sprite.getU1();
        float tv0 = sprite.getV0();
        float tv1 = sprite.getV1();
        boolean scrolling = flowDir != null;
        boolean alongU = true;
        float scroll = 0.0F;
        if (scrolling) {
            float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
            float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
            float du = (flowDir.getStepX() * ux + flowDir.getStepY() * uy + flowDir.getStepZ() * uz)
                    / Math.max(1.0E-5F, ul);
            float dv = (flowDir.getStepX() * vx + flowDir.getStepY() * vy + flowDir.getStepZ() * vz)
                    / Math.max(1.0E-5F, vl);
            float sign;
            if (Math.abs(du) > 0.01F && Math.abs(du) >= Math.abs(dv)) {
                alongU = true;
                sign = du > 0.0F ? 1.0F : -1.0F;
            } else if (Math.abs(dv) > 0.01F) {
                alongU = false;
                sign = dv > 0.0F ? 1.0F : -1.0F;
            } else {
                alongU = false;
                float dn = flowDir.getStepX() * nx + flowDir.getStepY() * ny + flowDir.getStepZ() * nz;
                sign = dn >= 0.0F ? -1.0F : 1.0F;
            }
            scroll = wrap(time * 0.025F) * sign;
        }
        int segments = scrolling ? SCROLL_SEGMENTS : 1;
        float step = 1.0F / segments;
        for (int i = 0; i < segments; i++) {
            float a0 = i * step;
            float a1 = (i + 1) * step;
            if (!scrolling || alongU) {
                float fu0 = scrolling ? wrap(a0 - scroll) : 0.0F;
                float fu1 = scrolling ? Math.min(1.0F, fu0 + step) : 1.0F;
                float uu0 = tu0 + fu0 * (tu1 - tu0);
                float uu1 = tu0 + fu1 * (tu1 - tu0);
                float c00x = p00x + ux * a0;
                float c00y = p00y + uy * a0;
                float c00z = p00z + uz * a0;
                float c10x = p00x + ux * a1;
                float c10y = p00y + uy * a1;
                float c10z = p00z + uz * a1;
                if (flipOrder) {
                    quad(pose, consumer, red, green, blue, alpha, light, nx, ny, nz,
                            c00x, c00y, c00z, uu0, tv0,
                            c00x + vx, c00y + vy, c00z + vz, uu0, tv1,
                            c10x + vx, c10y + vy, c10z + vz, uu1, tv1,
                            c10x, c10y, c10z, uu1, tv0);
                } else {
                    quad(pose, consumer, red, green, blue, alpha, light, nx, ny, nz,
                            c00x, c00y, c00z, uu0, tv0,
                            c10x, c10y, c10z, uu1, tv0,
                            c10x + vx, c10y + vy, c10z + vz, uu1, tv1,
                            c00x + vx, c00y + vy, c00z + vz, uu0, tv1);
                }
            } else {
                float fv0 = wrap(a0 - scroll);
                float fv1 = Math.min(1.0F, fv0 + step);
                float vv0 = tv0 + fv0 * (tv1 - tv0);
                float vv1 = tv0 + fv1 * (tv1 - tv0);
                float c00x = p00x + vx * a0;
                float c00y = p00y + vy * a0;
                float c00z = p00z + vz * a0;
                float c01x = p00x + vx * a1;
                float c01y = p00y + vy * a1;
                float c01z = p00z + vz * a1;
                if (flipOrder) {
                    quad(pose, consumer, red, green, blue, alpha, light, nx, ny, nz,
                            c00x, c00y, c00z, tu0, vv0,
                            c01x, c01y, c01z, tu0, vv1,
                            c01x + ux, c01y + uy, c01z + uz, tu1, vv1,
                            c00x + ux, c00y + uy, c00z + uz, tu1, vv0);
                } else {
                    quad(pose, consumer, red, green, blue, alpha, light, nx, ny, nz,
                            c00x, c00y, c00z, tu0, vv0,
                            c00x + ux, c00y + uy, c00z + uz, tu1, vv0,
                            c01x + ux, c01y + uy, c01z + uz, tu1, vv1,
                            c01x, c01y, c01z, tu0, vv1);
                }
            }
        }
    }

    private static void drawChevronFace(VertexConsumer consumer, PoseStack.Pose pose,
            float cx, float cy, float cz, float nx, float ny, float nz,
            float fx, float fy, float fz, int brassAlpha, int copperAlpha) {
        float dn = fx * nx + fy * ny + fz * nz;
        float sx = fx - nx * dn;
        float sy = fy - ny * dn;
        float sz = fz - nz * dn;
        float len = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (len < 1.0E-3F) {
            return;
        }
        sx /= len;
        sy /= len;
        sz /= len;
        float tx = ny * sz - nz * sy;
        float ty = nz * sx - nx * sz;
        float tz = nx * sy - ny * sx;
        // Dark copper edge, then crisp antique brass 45-deg chevron inlay slightly above it.
        chevronLayer(consumer, pose, cx, cy, cz, sx, sy, sz, tx, ty, tz,
                nx, ny, nz, 0.0F, 0.095F, 0.115F, 0.058F,
                52, 36, 20, copperAlpha);
        chevronLayer(consumer, pose, cx, cy, cz, sx, sy, sz, tx, ty, tz,
                nx, ny, nz, 0.0015F, 0.088F, 0.105F, 0.036F,
                226, 186, 108, brassAlpha);
    }

    private static void chevronLayer(VertexConsumer consumer, PoseStack.Pose pose,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            float tx, float ty, float tz,
            float nx, float ny, float nz, float normalOffset,
            float halfLength, float halfWidth, float thickness,
            int red, int green, int blue, int alpha) {
        float ox = cx + nx * normalOffset;
        float oy = cy + ny * normalOffset;
        float oz = cz + nz * normalOffset;
        for (int side = -1; side <= 1; side += 2) {
            float ax = halfLength;
            float ay = 0.0F;
            float ex = -halfLength;
            float ey = side * halfWidth;
            float dx = ex - ax;
            float dy = ey - ay;
            float dl = (float) Math.sqrt(dx * dx + dy * dy);
            if (dl < 1.0E-5F) {
                continue;
            }
            dx /= dl;
            dy /= dl;
            float px = -dy;
            float py = dx;
            float hx = px * thickness * 0.5F;
            float hy = py * thickness * 0.5F;
            flatVertex(consumer, pose, ox, oy, oz, sx, sy, sz, tx, ty, tz,
                    ax + hx, ay + hy, red, green, blue, alpha);
            flatVertex(consumer, pose, ox, oy, oz, sx, sy, sz, tx, ty, tz,
                    ax - hx, ay - hy, red, green, blue, alpha);
            flatVertex(consumer, pose, ox, oy, oz, sx, sy, sz, tx, ty, tz,
                    ex - hx, ey - hy, red, green, blue, alpha);
            flatVertex(consumer, pose, ox, oy, oz, sx, sy, sz, tx, ty, tz,
                    ex + hx, ey + hy, red, green, blue, alpha);
        }
    }

    private static void flatVertex(VertexConsumer consumer, PoseStack.Pose pose,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            float tx, float ty, float tz,
            float alongS, float alongT, int red, int green, int blue, int alpha) {
        float x = cx + sx * alongS + tx * alongT;
        float y = cy + sy * alongS + ty * alongT;
        float z = cz + sz * alongS + tz * alongT;
        consumer.addVertex(pose, x, y, z).setColor(red, green, blue, alpha);
    }

    private static float wrap(float value) {
        return value - (float) Math.floor(value);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer,
            int red, int green, int blue, int alpha, int light,
            float normalX, float normalY, float normalZ,
            float ax, float ay, float az, float au, float av,
            float bx, float by, float bz, float bu, float bv,
            float cx, float cy, float cz, float cu, float cv,
            float dx, float dy, float dz, float du, float dv) {
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, ax, ay, az, au, av);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, bx, by, bz, bu, bv);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, cx, cy, cz, cu, cv);
        vertex(pose, consumer, red, green, blue, alpha, light, normalX, normalY, normalZ, dx, dy, dz, du, dv);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer,
            int red, int green, int blue, int alpha, int light,
            float normalX, float normalY, float normalZ,
            float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setLight(light)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(pose, normalX, normalY, normalZ);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(T be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }
}
