package com.kuronami.molta.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Block item for a GeckoLib-rendered machine. Assets come from
 * {@code geo/<id>.geo.json}, {@code textures/block/<id>.png} and
 * {@code animations/<id>.animation.json}. Client renderers are attached by the
 * loader modules on 1.20.1.
 */
public class GeoMachineBlockItem extends BlockItem implements GeoItem {

    private final String machineId;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public GeoMachineBlockItem(Block block, String machineId, Properties properties) {
        super(block, properties);
        this.machineId = machineId;
    }

    public String machineId() {
        return machineId;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String animation = "heavy_blast_door".equals(machineId)
                ? "animation.heavy_blast_door.closed"
                : "animation." + machineId + ".idle";
        controllers.add(new AnimationController<>(this, "controller", 0,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop(animation))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // Satisfies GeckoLib 4.8.6 Fabric's SingletonGeoAnimatable contract (overridden by Fabric mixin; unused on Forge).
    public void createRenderer(java.util.function.Consumer<Object> consumer) {
    }

    public java.util.function.Supplier<Object> getRenderProvider() {
        return () -> null;
    }
}
