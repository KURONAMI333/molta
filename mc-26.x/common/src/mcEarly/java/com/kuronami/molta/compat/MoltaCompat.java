package com.kuronami.molta.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/**
 * 26.1.2/26.2 bridge for vanilla APIs that 26.3 renamed or reshaped. The
 * 26.3+ counterpart lives in {@code src/mc263Plus/java} with the same API, so
 * shared code only ever calls these helpers.
 */
public final class MoltaCompat {

    /** 26.3 renamed {@code PushReaction.BLOCK} to {@code IMMOVEABLE}. */
    public static final PushReaction PUSH_IMMOVEABLE = PushReaction.BLOCK;

    /** 26.3 moved sound events behind holders. */
    public static final SoundEvent AXE_STRIP = SoundEvents.AXE_STRIP;

    private MoltaCompat() {
    }

    /** 26.3 renamed the {@code hurtMarked} velocity-sync flag. */
    public static void syncVelocity(Entity entity) {
        entity.hurtMarked = true;
    }

    /** 26.3 made {@code invulnerableTime} private behind accessors. */
    public static int invulnerableTime(Entity entity) {
        return entity.invulnerableTime;
    }

    /** 26.3 added a position predicate to {@link LivingEntity#randomTeleport}. */
    public static boolean randomTeleport(
            LivingEntity entity, double x, double y, double z, boolean showParticles) {
        return entity.randomTeleport(x, y, z, showParticles);
    }

    /** 26.3 added an animation argument to {@link LivingEntity#swing}. */
    public static void swing(
            LivingEntity entity,
            InteractionHand hand,
            SwingAnimation animation,
            boolean sendToSwingingEntity) {
        entity.swing(hand, sendToSwingingEntity);
    }

    /** 26.3 replaced the drop flags with a {@code Prediction}. */
    public static void dropItem(Player player, ItemStack stack) {
        player.drop(stack, false, false);
    }

    /** 26.3 replaced the packet flag with a {@code Prediction}. */
    public static void placeItemBackInInventory(Player player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, true);
    }

    /** 26.3 added the {@code BonemealSource} argument. */
    public static boolean isValidBonemealTarget(
            ServerLevel level, BlockPos pos, BlockState state, BonemealableBlock block) {
        return block.isValidBonemealTarget(level, pos, state);
    }

    /** 26.3 added the {@code BonemealSource} argument. */
    public static void performBonemeal(
            ServerLevel level,
            RandomSource random,
            BlockPos pos,
            BlockState state,
            BonemealableBlock block) {
        block.performBonemeal(level, random, pos, state);
    }
}
