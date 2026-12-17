package com.kuronami.molta.item;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.function.Consumer;

/**
 * Shared GeckoLib plumbing for Molta's 3D armor items: one looping idle
 * controller and a lazily built armor renderer, so a dedicated server never
 * loads the client renderer class.
 */
final class MoltaGeoArmor {

    private MoltaGeoArmor() {
    }

    static void registerIdleController(GeoItem item, AnimatableManager.ControllerRegistrar controllers,
            String armorId) {
        controllers.add(new AnimationController<>(item, "armor", 0,
                state -> state.setAndContinue(RawAnimation.begin()
                        .thenLoop("animation." + armorId + ".idle"))));
    }

    static void createRenderer(Consumer<GeoRenderProvider> consumer, String armorId, boolean glowing) {
        consumer.accept(new GeoRenderProvider() {
            private HumanoidModel<?> renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(T entity, ItemStack stack,
                    EquipmentSlot equipmentSlot, HumanoidModel<T> original) {
                if (renderer == null) {
                    renderer = new com.kuronami.molta.machine.client.render.MoltaGeoArmorRenderer<>(
                            armorId, glowing);
                }
                return renderer;
            }
        });
    }
}
