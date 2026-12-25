package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * 2x1x2 steam crafter renderer: GeckoLib model shifted into its right-hand
 * footprint and the 3x3 ghost pattern drawn flat on the machine's deck.
 */
public class SteamCrafterRenderer extends AbstractMoltaBlockRenderer<SteamCrafterBlockEntity> {
    private static final float GHOST_DECK_Y = 11.2F / 16.0F;
    private static final float GHOST_SCALE = 0.34F;
    private static final float GHOST_SPACING = 9.0F / 16.0F;

    public SteamCrafterRenderer(BlockEntityRendererProvider.Context context) {
        super(context, "steam_crafter", false, true, SteamCrafterBlock.FACING);
    }

    static final class State extends MoltaBlockRenderState {
        final ItemStackRenderState[] ghostPattern = new ItemStackRenderState[SteamCrafterBlockEntity.GHOST_SLOTS];

        State() {
            for (int index = 0; index < ghostPattern.length; index++) {
                ghostPattern[index] = new ItemStackRenderState();
            }
        }
    }

    @Override
    public MoltaBlockRenderState createRenderState() {
        return new State();
    }

    @Override
    protected void extractExtra(SteamCrafterBlockEntity animatable, MoltaBlockRenderState state, float partialTick) {
        if (!(state instanceof State extra)) {
            return;
        }
        for (int index = 0; index < SteamCrafterBlockEntity.GHOST_SLOTS; index++) {
            extractWorkpiece(animatable.getDisplayPatternSlot(index), state.level, extra.ghostPattern[index]);
        }
    }

    @Override
    protected void submitExtra(MoltaBlockRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        if (!(state instanceof State extra)) {
            return;
        }
        for (int index = 0; index < SteamCrafterBlockEntity.GHOST_SLOTS; index++) {
            ItemStackRenderState itemState = extra.ghostPattern[index];
            if (itemState.isEmpty()) {
                continue;
            }
            int col = index % 3;
            int row = index / 3;
            // North-facing model frame: row 0 sits at the back (+Z), col 0 at the right (+X).
            float x = 1.0F + (1 - col) * GHOST_SPACING;
            float z = 1.0F + (1 - row) * GHOST_SPACING;
            MachineItemRenderer.submitFlatWorkpiece(poseStack, collector, itemState,
                    x, GHOST_DECK_Y, z, GHOST_SCALE, state.facing, state.lightCoords);
        }
    }

    @Override
    protected void updateLoopSound(SteamCrafterBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.18F), null);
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
