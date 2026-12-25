package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.GreatForgePressBlock;
import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Great forge press renderer: GeckoLib model, workpiece item, pipe sockets,
 * and the steam machine loop while pressing.
 */
public class GreatForgePressRenderer extends AbstractMoltaBlockRenderer<GreatForgePressBlockEntity> {

    public GreatForgePressRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "great_forge_press", true, false, GreatForgePressBlock.FACING);
    }

    @Override
    protected void extractExtra(GreatForgePressBlockEntity animatable, MoltaBlockRenderState state,
            float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        ItemStack workpiece = ItemStack.EMPTY;
        for (int slot = 0; slot < GreatForgePressBlockEntity.INPUT_SLOTS; slot++) {
            ItemStack candidate = animatable.getInventory().getStackInSlot(slot);
            if (!candidate.isEmpty()) {
                workpiece = candidate;
                break;
            }
        }
        if (workpiece.isEmpty()) {
            workpiece = animatable.getInventory().getStackInSlot(GreatForgePressBlockEntity.OUTPUT_SLOT);
        }
        state.hasWorkpiece = !workpiece.isEmpty();
        extractWorkpiece(workpiece, state.level, state.workpiece);
    }

    @Override
    protected void updateLoopSound(GreatForgePressBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        MachineItemRenderer.submitFlatWorkpiece(poseStack, collector, state.workpiece,
                8.0F / 16.0F, 9.35F / 16.0F, 8.0F / 16.0F, 0.80F, state.facing, state.lightCoords);
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "great_forge_press",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(GreatForgePressBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : GreatForgePressBlock.FOOTPRINT.worldOffsets(dir)) {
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
