package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.event.ForgeTemperEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies Forge-Tempered mining speed bonus on 1.20.1 Fabric (mirrors Forge's
 * {@code PlayerEvent.BreakSpeed} hook).
 */
@Mixin(Player.class)
public abstract class ForgeTemperBreakSpeedMixin {

    @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
    private void molta$applyForgeTemperBreakSpeed(BlockState state, CallbackInfoReturnable<Float> cir) {
        Player self = (Player) (Object) this;
        float mult = ForgeTemperEvents.breakSpeedMultiplier(self.getMainHandItem());
        if (mult != 1.0F) {
            cir.setReturnValue(cir.getReturnValue() * mult);
        }
    }
}
