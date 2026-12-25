package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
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
 * Crucible melter renderer: GeckoLib model, pipe sockets, output tank fluid
 * box, floating workpiece item, and the alloy churn loop while active.
 */
public class CrucibleMelterRenderer extends AbstractMoltaBlockRenderer<CrucibleMelterBlockEntity> {

    public CrucibleMelterRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "crucible_melter", true, false, CrucibleMelterBlock.FACING);
    }

    @Override
    protected void extractExtra(CrucibleMelterBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        state.displayFluid = animatable.getOutputTank().getFluidInTank(0);
        state.fluidCapacityMb = CrucibleMelterBlockEntity.TANK_CAPACITY_MB;
        ItemStack workpiece = animatable.getInventory().getStackInSlot(0);
        state.hasWorkpiece = !workpiece.isEmpty();
        extractWorkpiece(workpiece, state.level, state.workpiece);
        state.customFloat = state.level != null
                ? state.level.getGameTime() + partialTick : partialTick;
    }

    @Override
    protected void updateLoopSound(CrucibleMelterBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.ALLOY_CHURN_LOOP.get(), 0.17F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "crucible_melter",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
        MachineFluidRenderer.submitFluidBox(poseStack, collector,
                state.displayFluid, state.fluidCapacityMb,
                4.2F / 16.0F, 28.5F / 16.0F, 30.2F / 16.0F, 4.2F / 16.0F, 11.8F / 16.0F, 11.8F / 16.0F,
                state.lightCoords);
        MachineItemRenderer.submitUprightWorkpiece(poseStack, collector, state.workpiece,
                8.0F / 16.0F, 30.0F / 16.0F, 8.0F / 16.0F, 0.40F, state.customFloat,
                state.facing, state.lightCoords);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CrucibleMelterBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : CrucibleMelterBlock.FOOTPRINT.worldOffsets(dir)) {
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
