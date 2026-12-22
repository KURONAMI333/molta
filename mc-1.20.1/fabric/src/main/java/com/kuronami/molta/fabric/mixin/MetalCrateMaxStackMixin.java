package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.item.MetalCrateBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents non-empty metal crates from stacking on 1.20.1 Fabric (replaces
 * 1.21.1's {@code DataComponents.MAX_STACK_SIZE = 1}).
 */
@Mixin(ItemStack.class)
public abstract class MetalCrateMaxStackMixin {

    @Shadow
    public abstract Item getItem();

    @Inject(method = "getMaxStackSize", at = @At("RETURN"), cancellable = true)
    private void molta$capFilledCrateStackSize(CallbackInfoReturnable<Integer> cir) {
        if (getItem() instanceof MetalCrateBlockItem
                && MoltaItemData.getBlockEntityData((ItemStack) (Object) this) != null) {
            cir.setReturnValue(1);
        }
    }
}
