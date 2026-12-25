package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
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
 * Casting stamper renderer: GeckoLib model, pipe sockets, molten tank fluid
 * box, workpiece item, and the steam machine loop while active.
 */
public class CastingStamperRenderer extends AbstractMoltaBlockRenderer<CastingStamperBlockEntity> {

    public CastingStamperRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "casting_stamper", false, false, CastingStamperBlock.FACING);
    }

    @Override
    protected void extractExtra(CastingStamperBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        state.displayFluid = animatable.getMoltenTank().getFluidInTank(0);
        state.fluidCapacityMb = CastingStamperBlockEntity.TANK_CAPACITY_MB;
        ItemStack workpiece = animatable.getInventory().getStackInSlot(1);
        if (workpiece.isEmpty()) {
            workpiece = animatable.getInventory().getStackInSlot(0);
        }
        state.hasWorkpiece = !workpiece.isEmpty();
        extractWorkpiece(workpiece, state.level, state.workpiece);
    }

    @Override
    protected void updateLoopSound(CastingStamperBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "casting_stamper",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
        MachineFluidRenderer.submitFluidBoxRotated(poseStack, collector,
                state.displayFluid, state.fluidCapacityMb,
                4.5F / 16.0F, 10.0F / 16.0F, 11.5F / 16.0F, 4.5F / 16.0F, 11.5F / 16.0F, 11.0F / 16.0F,
                state.lightCoords, state.facing);
        MachineItemRenderer.submitFlatWorkpiece(poseStack, collector, state.workpiece,
                8.0F / 16.0F, 10.25F / 16.0F, 7.8F / 16.0F, 0.50F, state.facing, state.lightCoords);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(CastingStamperBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : CastingStamperBlock.FOOTPRINT.worldOffsets(dir)) {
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
