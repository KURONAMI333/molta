package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.item.SteamGearServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Minimal Fabric mixin #1: hooks {@link LivingEntity#causeFallDamage} so
 * dwarven boots (35% fall damping) and overpressure boots (0 fall damage +
 * landing shockwave) behave identically to NeoForge's {@code LivingFallEvent}.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFallMixin {

    @ModifyVariable(
            method = "causeFallDamage(FFLnet/minecraft/world/damagesource/DamageSource;)Z",
            at = @At("HEAD"),
            ordinal = 1,
            argsOnly = true)
    private float molta$applySteamBootsFallMultiplier(float multiplier, float fallDistance,
            float originalMultiplier, DamageSource source) {
        float mod = SteamGearServer.onLivingFall((LivingEntity) (Object) this, fallDistance);
        return mod == 1.0F ? multiplier : multiplier * mod;
    }
}
