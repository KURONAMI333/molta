package com.kuronami.molta.client;

import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders the crate's most abundant stored item flush inside the front display
 * bay on whichever of the six faces {@link MetalCrateBlock#FACING} points to.
 */
public class MetalCrateRenderer implements BlockEntityRenderer<MetalCrateBlockEntity> {
    private static final float ITEM_FLAT_OFFSET = 0.514F;
    private static final float BLOCK_RELIEF_OFFSET = 0.522F;
    private static final float FLAT_ITEM_SCALE = 0.50F;
    private static final float BLOCK_XY_SCALE = 0.90F;
    private static final float BLOCK_Z_SCALE = 0.08F;

    public MetalCrateRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MetalCrateBlockEntity crate, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack stack = crate.getDisplayItem();
        if (stack.isEmpty()) {
            return;
        }
        Level level = crate.getLevel();
        if (level == null) {
            return;
        }
        BlockState state = crate.getBlockState();
        if (!(state.getBlock() instanceof MetalCrateBlock)) {
            return;
        }
        Direction facing = state.getValue(MetalCrateBlock.FACING);
        int frontLight = LevelRenderer.getLightColor(level, crate.getBlockPos().relative(facing));

        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        BakedModel model = itemRenderer.getModel(stack, level, null, 0);
        boolean is3dBlock = model.isGui3d();
        float offset = is3dBlock ? BLOCK_RELIEF_OFFSET : ITEM_FLAT_OFFSET;

        poseStack.pushPose();
        poseStack.translate(
                0.5D + facing.getStepX() * offset,
                0.5D + facing.getStepY() * offset,
                0.5D + facing.getStepZ() * offset);
        orientOutward(poseStack, facing);
        if (is3dBlock) {
            poseStack.scale(BLOCK_XY_SCALE, BLOCK_XY_SCALE, BLOCK_Z_SCALE);
        } else {
            poseStack.scale(FLAT_ITEM_SCALE, FLAT_ITEM_SCALE, FLAT_ITEM_SCALE);
        }
        itemRenderer.render(stack, ItemDisplayContext.FIXED, false, poseStack, bufferSource,
                frontLight, OverlayTexture.NO_OVERLAY, model);
        poseStack.popPose();
    }

    /** Rotates local -Z (ItemDisplayContext.FIXED front) to face outward along {@code facing}. */
    private static void orientOutward(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case NORTH -> {
                // Local -Z already points north.
            }
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
            case UP -> poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            case DOWN -> poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        }
    }
}
