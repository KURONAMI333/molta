package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.item.SteamGearServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Hooks {@link LivingEntity#causeFallDamage} so dwarven boots (35% fall
 * damping) and overpressure boots (0 fall damage + landing shockwave) behave
 * identically to NeoForge's {@code LivingFallEvent}.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFallMixin {

    @ModifyVariable(
            method = "causeFallDamage(DFLnet/minecraft/world/damagesource/DamageSource;)Z",
            at = @At("HEAD"),
            argsOnly = true)
    private float molta$applySteamBootsFallMultiplier(float multiplier, double fallDistance,
            float originalMultiplier, DamageSource source) {
        float mod = SteamGearServer.onLivingFall((LivingEntity) (Object) this, (float) fallDistance);
        return mod == 1.0F ? multiplier : multiplier * mod;
    }
}
