package com.kuronami.molta.machine.client.render;

import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import com.kuronami.molta.logic.SteamDigesterLogic;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamDigesterBlock;
import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * Steam digester renderer: horizontal retort model with glow layer, live BAR
 * {@code gauge_needle} rotation, {@code hatch_door} lock pose while running,
 * pipe sockets, and loop sound.
 */
public class SteamDigesterRenderer extends AbstractMoltaBlockRenderer<SteamDigesterBlockEntity> {
    private static final float HATCH_OPEN_RAD = -0.35F;
    private static final float HATCH_LOCKED_RAD = 0.0F;

    public SteamDigesterRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "steam_digester", false, true, SteamDigesterBlock.FACING);
    }

    @Override
    protected void extractExtra(SteamDigesterBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        state.active = animatable.isActive();
        state.bellowsCount = animatable.getBellowsCount();
        state.customFloat = (float) SteamDigesterLogic.needleAngleRad(
                animatable.displayPressureBar(), SteamPressureLogic.MAX_BAR);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<MoltaBlockRenderState> renderPassInfo,
            BoneSnapshots snapshots) {
        MoltaBlockRenderState renderState = renderPassInfo.renderState();
        float needleRad = renderState.customFloat;
        float hatchRot = renderState.active ? HATCH_LOCKED_RAD : HATCH_OPEN_RAD;
        snapshots.ifPresent("gauge_needle", snapshot -> snapshot.setRotZ(needleRad));
        snapshots.ifPresent("hatch_door", snapshot -> snapshot.setRotY(hatchRot));
        super.adjustModelBonesForRender(renderPassInfo, snapshots);
    }

    @Override
    protected void updateLoopSound(SteamDigesterBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.16F), null);
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.level != null) {
            poseStack.pushPose();
            MachineSocketRenderer.submit(MachineClientSockets.socketStore(), DETECTOR, "steam_digester",
                    state.blockPos, state.facing, state.level, poseStack, collector);
            poseStack.popPose();
        }
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamDigesterBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamDigesterBlock.FOOTPRINT.worldOffsets(dir)) {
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
