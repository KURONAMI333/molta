package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.machine.client.render.MoltaGeoArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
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
 * Wires GeckoLib 4.8.6 Fabric {@link RenderProvider} for Molta's 3D armor items
 * ({@link DwarvenGogglesItem}, {@link SteamBacktankItem} and their Overpressure
 * subclasses).
 */
@Mixin(value = {DwarvenGogglesItem.class, SteamBacktankItem.class}, remap = false)
public abstract class FabricGeoArmorMixin implements GeoItem {

    @Unique
    private final Supplier<Object> molta$renderProvider = GeoItem.makeRenderer(this);

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "createRenderer", at = @At("HEAD"), cancellable = true)
    private void molta$createArmorRenderer(Consumer<Object> consumer, CallbackInfo ci) {
        final String geoId;
        final boolean glows;
        if ((Object) this instanceof DwarvenGogglesItem g) {
            geoId = g.armorGeoId();
            glows = g.armorGlows();
        } else if ((Object) this instanceof SteamBacktankItem b) {
            geoId = b.armorGeoId();
            glows = b.armorGlows();
        } else {
            geoId = "dwarven_goggles_armor";
            glows = false;
        }
        consumer.accept(new RenderProvider() {
            private MoltaGeoArmorRenderer renderer;

            @Override
            public @NotNull HumanoidModel<LivingEntity> getHumanoidArmorModel(
                    LivingEntity livingEntity, ItemStack itemStack, EquipmentSlot equipmentSlot,
                    HumanoidModel<LivingEntity> original) {
                if (renderer == null) {
                    renderer = new MoltaGeoArmorRenderer<>(geoId, glows);
                }
                renderer.prepForRender(livingEntity, itemStack, equipmentSlot, original);
                return renderer;
            }
        });
        ci.cancel();
    }

    @Inject(method = "getRenderProvider", at = @At("HEAD"), cancellable = true)
    private void molta$getArmorRenderProvider(CallbackInfoReturnable<Supplier<Object>> cir) {
        cir.setReturnValue(molta$renderProvider);
    }
}
