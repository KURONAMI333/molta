package com.kuronami.molta.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/**
 * 26.3+ bridge for the vanilla API shapes shared by 26.3 and 26.4. The
 * 26.1.2/26.2 counterpart lives in {@code src/mcEarly/java} with the same API.
 */
public final class MoltaCompat {

    public static final PushReaction PUSH_IMMOVEABLE = PushReaction.IMMOVEABLE;

    public static final SoundEvent AXE_STRIP = SoundEvents.AXE_STRIP.value();

    private MoltaCompat() {
    }

    public static void syncVelocity(Entity entity) {
        entity.syncVelocity = true;
    }

    public static int invulnerableTime(Entity entity) {
        return entity.getInvulnerableTime();
    }

    public static boolean randomTeleport(
            LivingEntity entity, double x, double y, double z, boolean showParticles) {
        return entity.randomTeleport(x, y, z, showParticles, state -> false);
    }

    public static void swing(
            LivingEntity entity,
            InteractionHand hand,
            SwingAnimation animation,
            boolean sendToSwingingEntity) {
        entity.swing(hand, animation, sendToSwingingEntity);
    }

    public static void dropItem(Player player, ItemStack stack) {
        player.drop(stack, false, Prediction.PREDICTED);
    }

    public static void placeItemBackInInventory(Player player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, Prediction.PREDICTED);
    }

    public static boolean isValidBonemealTarget(
            ServerLevel level, BlockPos pos, BlockState state, BonemealableBlock block) {
        return block.isValidBonemealTarget(level, pos, state, BonemealSource.MOB);
    }

    public static void performBonemeal(
            ServerLevel level,
            RandomSource random,
            BlockPos pos,
            BlockState state,
            BonemealableBlock block) {
        block.performBonemeal(level, random, pos, state, BonemealSource.MOB);
    }
}
