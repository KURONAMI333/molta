package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.item.GeoMachineBlockItem;
import com.kuronami.molta.machine.client.render.GeoMachineItemRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.RenderProvider;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Wires GeckoLib 4.8.6 Fabric {@link RenderProvider} for {@link GeoMachineBlockItem}.
 */
@Mixin(value = GeoMachineBlockItem.class, remap = false)
public abstract class FabricGeoMachineItemMixin implements GeoItem {

    @Unique
    private final Supplier<Object> molta$renderProvider = GeoItem.makeRenderer(this);

    @Inject(method = "createRenderer", at = @At("HEAD"), cancellable = true)
    private void molta$createMachineRenderer(Consumer<Object> consumer, CallbackInfo ci) {
        GeoMachineBlockItem self = (GeoMachineBlockItem) (Object) this;
        consumer.accept(new RenderProvider() {
            private GeoMachineItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new GeoMachineItemRenderer(self);
                }
                return renderer;
            }
        });
        ci.cancel();
    }

    @Inject(method = "getRenderProvider", at = @At("HEAD"), cancellable = true)
    private void molta$getMachineRenderProvider(CallbackInfoReturnable<Supplier<Object>> cir) {
        cir.setReturnValue(molta$renderProvider);
    }
}
