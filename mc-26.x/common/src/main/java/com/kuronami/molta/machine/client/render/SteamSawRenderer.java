package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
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
 * Steam saw renderer: GeckoLib model, pipe sockets, and the saw spin loop
 * while active.
 */
public class SteamSawRenderer extends AbstractMoltaBlockRenderer<SteamSawBlockEntity> {

    public SteamSawRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "steam_saw", false, true, SteamSawBlock.FACING);
    }

    @Override
    protected void extractExtra(SteamSawBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        ItemStack workpiece = animatable.getInventory().getStackInSlot(0);
        if (workpiece.isEmpty()) {
            workpiece = animatable.getInventory().getStackInSlot(1);
        }
        extractWorkpiece(workpiece, state.level, state.workpiece);
        state.hasWorkpiece = workpiece != null && !workpiece.isEmpty();
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hasWorkpiece) {
            MachineItemRenderer.submitFlatWorkpiece(poseStack, collector, state.workpiece,
                    11.0F / 16.0F, 11.3F / 16.0F, 8.0F / 16.0F, 0.46F, state.facing, state.lightCoords);
        }
        if (state.level == null) {
            return;
        }
        MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "steam_saw",
                state.blockPos, state.facing, state.level, poseStack, collector, state.lightCoords);
    }

    @Override
    protected void updateLoopSound(SteamSawBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.SAW_SPIN_LOOP.get(), 0.15F), null);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamSawBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamSawBlock.FOOTPRINT.worldOffsets(dir)) {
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
