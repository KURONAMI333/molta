package com.kuronami.molta.item;

import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;

/**
 * Shared GeckoLib plumbing for Molta's 3D armor items: one looping idle
 * controller. Client renderers are attached by the loader modules on 1.20.1
 * (Forge {@code initializeClient} / Fabric {@code GeoItem#createRenderer}).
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
}
