package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModParticles;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Steam grapple: fires a line up to {@link SteamGearLogic#GRAPPLE_RANGE}
 * blocks; on a block hit it pulls the player toward the anchor point.
 * Costs {@link SteamGearLogic#GRAPPLE_COST_MB} mB from the worn backtank
 * (free in creative) with a {@link SteamGearLogic#GRAPPLE_COOLDOWN_TICKS}
 * cooldown.
 */
public class SteamGrappleItem extends Item {

    /** Pull speed cap, blocks per tick. */
    public static final double MAX_PULL_SPEED = 1.75;

    public SteamGrappleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResultHolder.fail(stack);
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(SteamGearLogic.GRAPPLE_RANGE));
        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.fail(stack);
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, SteamGearLogic.GRAPPLE_COST_MB)) {
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(stack.getItem(), SteamGearLogic.GRAPPLE_COOLDOWN_TICKS);
        MoltaSoundCues.playGrappleLaunch(level, player.blockPosition(), SoundSource.PLAYERS, 0.6F, 1.0F);
        Vec3 target = hit.getLocation();
        Vec3 toTarget = target.subtract(player.position()).normalize();
        Vec3 velocity = toTarget.scale(1.5).add(0.0, 0.35, 0.0);
        if (velocity.length() > MAX_PULL_SPEED) {
            velocity = velocity.normalize().scale(MAX_PULL_SPEED);
        }
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        if (level instanceof ServerLevel serverLevel) {
            ModNetworking.sendGrappleLine(serverLevel, player, eye, target, false, 14);
            serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), target.x, target.y, target.z,
                    10, 0.18D, 0.18D, 0.18D, 0.08D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), target.x, target.y, target.z,
                    7, 0.16D, 0.16D, 0.16D, 0.05D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), eye.x, eye.y - 0.15D, eye.z,
                    4, 0.10D, 0.10D, 0.10D, 0.03D);
        }
        player.swing(hand);
        return InteractionResultHolder.success(stack);
    }
}
