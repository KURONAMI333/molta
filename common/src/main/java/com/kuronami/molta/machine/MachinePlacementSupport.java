package com.kuronami.molta.machine;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Shared placement arithmetic for multi-cell machines: the cells a machine will occupy, the
 * ones that block it, and the action-bar message for a refused placement. The clicked cell is
 * always the controller.
 *
 * <p>Add the translation {@code message.molta.machine_placement_blocked} to your lang files
 * (see {@code assets/molta/lang/} in this template) so {@link #blockedMessage()} resolves.
 */
public final class MachinePlacementSupport {

    /** Action-bar text shown on the server when a multi-block machine cannot be placed. */
    public static final String BLOCKED_MESSAGE_KEY = "message.molta.machine_placement_blocked";

    private MachinePlacementSupport() {
    }

    /** Every cell occupied by a machine: the controller first, then each proxy part. */
    public static List<BlockPos> occupiedPositions(BlockPos master, Direction facing,
            MachineFootprint footprint) {
        List<BlockPos> result = new ArrayList<>(footprint.localParts().size() + 1);
        result.add(master);
        for (Vec3i offset : footprint.worldOffsets(facing)) {
            result.add(master.offset(offset));
        }
        return result;
    }

    /**
     * Occupied cells that currently refuse placement: out of world bounds, not replaceable, or
     * (for proxy parts, matching {@link MachineFootprint#canPlace}) intersected by a living
     * entity. The controller cell itself only fails on bounds/replaceability, mirroring the
     * vanilla placement check for the clicked cell.
     */
    public static List<BlockPos> blockedPositions(Level level, BlockPos master, Direction facing,
            MachineFootprint footprint, @Nullable BlockPlaceContext context) {
        List<BlockPos> blocked = new ArrayList<>();
        for (BlockPos pos : occupiedPositions(master, facing, footprint)) {
            if (!level.isInWorldBounds(pos)) {
                blocked.add(pos);
                continue;
            }
            var state = level.getBlockState(pos);
            boolean replaceable = context != null ? state.canBeReplaced(context) : state.canBeReplaced();
            if (!replaceable) {
                blocked.add(pos);
                continue;
            }
            if (!pos.equals(master)
                    && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos),
                            entity -> !entity.isSpectator()).isEmpty()) {
                blocked.add(pos);
            }
        }
        return blocked;
    }

    /** The one-line action-bar message for a refused placement. */
    public static Component blockedMessage() {
        return Component.translatable(BLOCKED_MESSAGE_KEY);
    }

    /** Sends {@link #blockedMessage()} to a server-side player; a no-op everywhere else. */
    public static void notifyBlocked(Level level, @Nullable Player player) {
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        serverPlayer.displayClientMessage(blockedMessage(), true);
    }
}
