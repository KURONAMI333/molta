package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.network.CameraShakeServer;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Steam pile hammer: an unbreakable combat wrench. It inherits the smithing
 * hammer's wrench and automaton interactions, mines single blocks at
 * netherite-like speed (no area mining), and fires a charged forward steam
 * shockwave (right-click hold, 300 mB) that only hurts {@link Enemy} mobs.
 */
public class SteamPileHammerItem extends SmithingHammerItem {

    /** Blocks this hammer mines at full speed. */
    public static final float MINING_SPEED = 9.0F;

    private static final UUID DAMAGE_MODIFIER_UUID =
            UUID.nameUUIDFromBytes("molta:steam_pile_hammer_damage".getBytes(StandardCharsets.UTF_8));
    private static final UUID SPEED_MODIFIER_UUID =
            UUID.nameUUIDFromBytes("molta:steam_pile_hammer_speed".getBytes(StandardCharsets.UTF_8));

    public SteamPileHammerItem(Properties properties) {
        super(properties);
    }

    /** Main-hand damage 11 and a heavy two-handed swing speed. */
    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> attributes =
                ArrayListMultimap.create(super.getDefaultAttributeModifiers(slot));
        if (slot == EquipmentSlot.MAINHAND) {
            attributes.put(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(DAMAGE_MODIFIER_UUID, "molta.steam_pile_hammer.damage",
                            EndgameGearLogic.PILE_HAMMER_ATTACK_DAMAGE,
                            AttributeModifier.Operation.ADDITION));
            attributes.put(Attributes.ATTACK_SPEED,
                    new AttributeModifier(SPEED_MODIFIER_UUID, "molta.steam_pile_hammer.speed",
                            -3.2D, AttributeModifier.Operation.ADDITION));
        }
        return attributes;
    }

    private static boolean isHeavyMaterial(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                || state.is(BlockTags.MINEABLE_WITH_AXE);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return isHeavyMaterial(state) ? MINING_SPEED : 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(BlockState state) {
        return isHeavyMaterial(state) || super.isCorrectToolForDrops(state);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72_000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player) || level.isClientSide()) {
            return;
        }
        int chargeTicks = getUseDuration(stack) - timeLeft;
        if (chargeTicks < EndgameGearLogic.PILE_HAMMER_MIN_CHARGE_TICKS) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(
                player, EndgameGearLogic.PILE_HAMMER_WAVE_STEAM_COST_MB)) {
            // No steam: a short low hiss plus a hint instead of a silent miss.
            MoltaSoundCues.playSteamPuff(level, player.blockPosition(), SoundSource.PLAYERS, 0.35F, 0.6F);
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(ModParticles.STEAM_JET.get(),
                        player.getX(), player.getY() + 1.0D, player.getZ(),
                        4, 0.2D, 0.2D, 0.2D, 0.02D);
            }
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("tooltip.molta.not_enough_steam"), true);
            return;
        }
        player.getCooldowns().addCooldown(this, EndgameGearLogic.PILE_HAMMER_WAVE_COOLDOWN_TICKS);

        Vec3 look = player.getViewVector(1.0F).normalize();
        AABB area = player.getBoundingBox().inflate(EndgameGearLogic.PILE_HAMMER_WAVE_RANGE);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                candidate -> candidate instanceof Enemy && candidate.isAlive() && candidate != player)) {
            Vec3 to = target.position().subtract(player.position());
            if (to.lengthSqr() < 1.0E-6D || to.normalize().dot(look) < 0.35D) {
                continue;
            }
            target.hurt(level.damageSources().playerAttack(player),
                    EndgameGearLogic.PILE_HAMMER_WAVE_DAMAGE);
            Vec3 push = new Vec3(to.x, 0.0D, to.z).normalize().scale(1.1D);
            target.push(push.x, 0.55D, push.z);
        }

        MoltaSoundCues.playHammerStrike(level, player.blockPosition(), SoundSource.PLAYERS, 0.6F, 0.8F);
        MoltaSoundCues.playShockwaveBlast(level, player.blockPosition(), SoundSource.PLAYERS, 0.6F, 1.2F);
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            Vec3 front = player.position().add(look.scale(2.0D)).add(0.0D, 1.0D, 0.0D);
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), front.x, front.y, front.z,
                    8, 0.6D, 0.3D, 0.6D, 0.06D);
            serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), front.x, front.y, front.z,
                    12, 0.8D, 0.4D, 0.8D, 0.08D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), front.x, front.y, front.z,
                    10, 0.5D, 0.3D, 0.5D, 0.08D);
            CameraShakeServer.pulse(serverLevel, player.position(), 12.0D, 0.45F, 8);
        }
        player.swing(InteractionHand.MAIN_HAND);
    }
}
