package com.kuronami.molta.client;

import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Renders the crate's most abundant stored item flush inside the front display
 * bay on whichever of the six faces {@link MetalCrateBlock#FACING} points to.
 */
public class MetalCrateRenderer implements BlockEntityRenderer<MetalCrateBlockEntity, MetalCrateRenderer.State> {
    private static final float ITEM_FLAT_OFFSET = 0.514F;
    private static final float BLOCK_RELIEF_OFFSET = 0.522F;
    private static final float FLAT_ITEM_SCALE = 0.50F;
    private static final float BLOCK_XY_SCALE = 0.90F;
    private static final float BLOCK_Z_SCALE = 0.08F;

    private final ItemModelResolver itemModelResolver;

    public MetalCrateRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        boolean hasItem;
        boolean is3dBlock;
        Direction facing = Direction.NORTH;
        int frontLight;
        final ItemStackRenderState itemState = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MetalCrateBlockEntity crate, State state, float partialTick, Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(crate, state, breakProgress);
        state.hasItem = false;
        state.itemState.clear();
        ItemStack stack = crate.getDisplayItem();
        if (stack.isEmpty()) {
            return;
        }
        Level level = crate.getLevel();
        if (level == null) {
            return;
        }
        BlockState blockState = crate.getBlockState();
        if (!(blockState.getBlock() instanceof MetalCrateBlock)) {
            return;
        }
        Direction facing = blockState.getValue(MetalCrateBlock.FACING);
        state.facing = facing;
        state.frontLight = MoltaLighting.lightCoords(level, crate.getBlockPos().relative(facing));
        this.itemModelResolver.updateForTopItem(state.itemState, stack, ItemDisplayContext.FIXED,
                level, null, 0);
        state.is3dBlock = state.itemState.usesBlockLight();
        state.hasItem = !state.itemState.isEmpty();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (!state.hasItem) {
            return;
        }
        Direction facing = state.facing;
        float offset = state.is3dBlock ? BLOCK_RELIEF_OFFSET : ITEM_FLAT_OFFSET;
        poseStack.pushPose();
        poseStack.translate(
                0.5D + facing.getStepX() * offset,
                0.5D + facing.getStepY() * offset,
                0.5D + facing.getStepZ() * offset);
        orientOutward(poseStack, facing);
        if (state.is3dBlock) {
            poseStack.scale(BLOCK_XY_SCALE, BLOCK_XY_SCALE, BLOCK_Z_SCALE);
        } else {
            poseStack.scale(FLAT_ITEM_SCALE, FLAT_ITEM_SCALE, FLAT_ITEM_SCALE);
        }
        state.itemState.submit(poseStack, submitNodeCollector, state.frontLight,
                OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    /** Rotates local -Z (ItemDisplayContext.FIXED front) to face outward along {@code facing}. */
    private static void orientOutward(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case NORTH -> {
                // Local -Z already points north.
            }
            case SOUTH -> MoltaPose.rotate(poseStack, Axis.YP, 180.0F);
            case WEST -> MoltaPose.rotate(poseStack, Axis.YP, 90.0F);
            case EAST -> MoltaPose.rotate(poseStack, Axis.YP, -90.0F);
            case UP -> MoltaPose.rotate(poseStack, Axis.XP, 90.0F);
            case DOWN -> MoltaPose.rotate(poseStack, Axis.XP, -90.0F);
        }
    }
}
