package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Steam furnace renderer: GeckoLib model with glow layer, pipe sockets, and
 * the steam machine loop while active.
 */
public class SteamFurnaceRenderer extends AbstractMoltaBlockRenderer<SteamFurnaceBlockEntity> {

    public SteamFurnaceRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "steam_furnace", true, true, SteamFurnaceBlock.FACING);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level == null) {
            return;
        }
        MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "steam_furnace",
                state.blockPos, state.facing, state.level, poseStack, collector, state.lightCoords);
    }

    @Override
    protected void updateLoopSound(SteamFurnaceBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamFurnaceBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamFurnaceBlock.FOOTPRINT.worldOffsets(dir)) {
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
