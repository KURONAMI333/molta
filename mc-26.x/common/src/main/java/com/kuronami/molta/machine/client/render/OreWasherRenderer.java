package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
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
 * Ore washer renderer: GeckoLib model, water tank fluid box, workpiece item,
 * pipe sockets, and the washer slosh loop while active.
 */
public class OreWasherRenderer extends AbstractMoltaBlockRenderer<OreWasherBlockEntity> {

    public OreWasherRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "ore_washer", false, true, OreWasherBlock.FACING);
    }

    @Override
    protected void extractExtra(OreWasherBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        state.displayFluid = animatable.getWaterTank().getFluidInTank(0);
        state.fluidCapacityMb = OreWasherBlockEntity.WATER_CAPACITY_MB;
        ItemStack workpiece = animatable.getInventory().getStackInSlot(0);
        if (workpiece.isEmpty()) {
            workpiece = animatable.getInventory().getStackInSlot(1);
        }
        state.hasWorkpiece = !workpiece.isEmpty();
        extractWorkpiece(workpiece, state.level, state.workpiece);
    }

    @Override
    protected void updateLoopSound(OreWasherBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.WASHER_SLOSH_LOOP.get(), 0.17F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        MachineFluidRenderer.submitFluidBoxRotated(poseStack, collector,
                state.displayFluid, state.fluidCapacityMb,
                4.2F / 16.0F, 7.1F / 16.0F, 10.5F / 16.0F, 4.2F / 16.0F, 27.8F / 16.0F, 11.8F / 16.0F,
                state.lightCoords, state.facing);
        MachineItemRenderer.submitFlatWorkpiece(poseStack, collector, state.workpiece,
                16.0F / 16.0F, 11.1F / 16.0F, 6.5F / 16.0F, 0.42F, state.facing, state.lightCoords);
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "ore_washer",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(OreWasherBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : OreWasherBlock.FOOTPRINT.worldOffsets(dir)) {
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
