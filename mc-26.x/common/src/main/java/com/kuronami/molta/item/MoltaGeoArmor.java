package com.kuronami.molta.item;

import com.geckolib.animation.RawAnimation;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.renderer.GeoArmorRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/**
 * Shared GeckoLib plumbing for Molta's 3D armor items: one looping idle
 * controller and a lazily built armor renderer, so a dedicated server never
 * loads the client renderer class.
 */
final class MoltaGeoArmor {

    private MoltaGeoArmor() {
    }

    static void registerIdleController(com.geckolib.animatable.GeoItem item, AnimatableManager.ControllerRegistrar controllers,
            String armorId) {
        controllers.add(new com.geckolib.animation.AnimationController<com.geckolib.animatable.GeoItem>("armor", 0,
                state -> state.setAndContinue(RawAnimation.begin()
                        .thenLoop("animation." + armorId + ".idle"))));
    }

    static void createRenderer(Consumer<GeoRenderProvider> consumer, String armorId, boolean glowing) {
        consumer.accept(new GeoRenderProvider() {
            private GeoArmorRenderer<?, ?> renderer;

            @Override
            public GeoArmorRenderer<?, ?> getGeoArmorRenderer(ItemStack stack, EquipmentSlot equipmentSlot) {
                if (renderer == null) {
                    renderer = new com.kuronami.molta.machine.client.render.MoltaGeoArmorRenderer<>(
                            armorId, glowing);
                }
                return renderer;
            }
        });
    }
}
