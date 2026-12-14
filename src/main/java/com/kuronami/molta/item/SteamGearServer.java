package com.kuronami.molta.item;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server-side tick logic for the steam gear set: goggles night vision,
 * greaves dash and boots lava protection. Costs are paid from the worn
 * backtank (creative play is free).
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SteamGearServer {

    private SteamGearServer() {
    }

    /** Flips the night-vision toggle on the worn goggles. */
    public static void toggleGoggles(ServerPlayer player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
        if (worn == null || !(worn.getItem() instanceof DwarvenGogglesItem)) {
            return;
        }
        DwarvenGogglesItem.setNightVision(worn, !DwarvenGogglesItem.isNightVisionOn(worn));
    }

    /** Horizontal steam dash while wearing the greaves: 150 mB, 60 tick cooldown. */
    public static void steamDash(ServerPlayer player) {
        ItemStack legs = player.getItemBySlot(EquipmentSlot.LEGS);
        if (legs == null || !(legs.getItem() instanceof DwarvenGreavesItem)) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(ModItems.DWARVEN_GREAVES.get())) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, SteamGearLogic.DASH_COST_MB)) {
            return;
        }
        player.getCooldowns().addCooldown(ModItems.DWARVEN_GREAVES.get(), SteamGearLogic.DASH_COOLDOWN_TICKS);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
        if (horizontal.lengthSqr() < 1.0E-6) {
            horizontal = Vec3.directionFromRotation(0.0F, player.getYRot());
            horizontal = new Vec3(horizontal.x, 0.0, horizontal.z);
        }
        horizontal = horizontal.normalize();
        // About 6 blocks of travel: a strong horizontal impulse with a slight lift.
        player.setDeltaMovement(horizontal.scale(1.2).add(0.0, 0.12, 0.0));
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, player.blockPosition(), ModSounds.STEAM_PUFF.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            Vec3 pos = player.position().add(0.0, 0.8, 0.0);
            serverLevel.sendParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 12, 0.3, 0.3, 0.3, 0.05);
        }
    }

    /** Modest landing damper: boots cut fall damage by 35% for 80 mB (never to zero). */
    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        if (event.getDistance() < 4.0F) {
            return;
        }
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (feet == null || !(feet.getItem() instanceof DwarvenBootsItem)) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, 80)) {
            return;
        }
        event.setDamageMultiplier(event.getDamageMultiplier() * 0.65F);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, player.blockPosition(), ModSounds.STEAM_PUFF.get(),
                    SoundSource.PLAYERS, 0.7F, 1.2F);
            Vec3 pos = player.position();
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4.0D;
                serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                        pos.x + Math.cos(angle) * 0.4D, pos.y + 0.1D, pos.z + Math.sin(angle) * 0.4D,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                    pos.x, pos.y + 0.1D, pos.z, 6, 0.3D, 0.05D, 0.3D, 0.02D);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player == null || player.level().isClientSide()) {
            return;
        }
        tickGoggles(player);
        tickBoots(player);
    }

    private static void tickGoggles(Player player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
        if (worn == null || !(worn.getItem() instanceof DwarvenGogglesItem)
                || !DwarvenGogglesItem.isNightVisionOn(worn)) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative) {
            long tick = player.level().getGameTime();
            if (tick % 20L == 0L) {
                if (!SteamBacktankItem.consumeFromPlayer(player, 1)) {
                    DwarvenGogglesItem.setNightVision(worn, false);
                    return;
                }
            }
            if (SteamBacktankItem.wornBacktank(player) == null
                    && SteamBacktankItem.wornSteam(player) <= 0) {
                // No backtank at all: the toggle stays but grants nothing.
                // (consume above already handles the empty-tank case per second.)
            }
        }
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 220, 0, true, false));
    }

    private static void tickBoots(Player player) {
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (feet == null || !(feet.getItem() instanceof DwarvenBootsItem)) {
            return;
        }
        boolean inDanger = player.isInLava() || player.getRemainingFireTicks() > 0 || player.isOnFire();
        if (!inDanger) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, SteamGearLogic.BOOTS_LAVA_COST_MB_PER_TICK)) {
            return;
        }
        player.clearFire();
        player.setRemainingFireTicks(0);
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false));
    }
}
