package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * 2x1x2 steam crafter renderer: GeckoLib model shifted into its right-hand
 * footprint and the 3x3 ghost pattern drawn flat on the machine's deck.
 */
public class SteamCrafterRenderer extends GeoBlockRenderer<SteamCrafterBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(Molta.MODID, "geo/steam_crafter.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Molta.MODID, "textures/block/steam_crafter.png");
    private static final ResourceLocation ANIM =
            new ResourceLocation(Molta.MODID, "animations/steam_crafter.animation.json");
    private static final float GHOST_DECK_Y = 11.2F / 16.0F;
    private static final float GHOST_SCALE = 0.34F;
    private static final float GHOST_SPACING = 9.0F / 16.0F;

    private static final GeoModel<SteamCrafterBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamCrafterBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamCrafterBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamCrafterBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamCrafterRenderer(BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
    }

    @Override
    public void defaultRender(PoseStack poseStack, SteamCrafterBlockEntity animatable, MultiBufferSource bufferSource,
            RenderType renderType, VertexConsumer buffer, float yaw, float partialTick, int packedLight) {
        Direction facing = animatable.getBlockState().getValue(SteamCrafterBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.defaultRender(poseStack, animatable, bufferSource, renderType, buffer, yaw, partialTick, packedLight);
        poseStack.popPose();
        renderGhostPattern(animatable, facing, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        updateLoopSound(animatable);
        }


    private void updateLoopSound(SteamCrafterBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    private void renderGhostPattern(SteamCrafterBlockEntity animatable, Direction facing, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        for (int index = 0; index < SteamCrafterBlockEntity.GHOST_SLOTS; index++) {
            ItemStack stack = animatable.getDisplayPatternSlot(index);
            if (stack.isEmpty()) {
                continue;
            }
            int col = index % 3;
            int row = index / 3;
            // North-facing model frame: row 0 sits at the back (+Z), col 0 at the right (+X).
            float x = 1.0F + (1 - col) * GHOST_SPACING;
            float z = 1.0F + (1 - row) * GHOST_SPACING;
            MachineItemRenderer.renderFlatWorkpiece(poseStack, bufferSource, stack, animatable.getLevel(),
                    x, GHOST_DECK_Y, z, GHOST_SCALE, facing, packedLight, packedOverlay);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(SteamCrafterBlockEntity blockEntity) {
        return true;
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamCrafterBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamCrafterBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
        }
}
