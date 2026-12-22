package com.kuronami.molta.item;

import com.kuronami.molta.machine.client.render.GeoMachineItemRenderer;
import com.geckolib.renderer.GeoItemRenderer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * Block item for a GeckoLib-rendered machine. The renderer is created lazily
 * inside the {@link GeoRenderProvider} so a dedicated server never loads the
 * client renderer class. Assets come from {@code geo/<id>.geo.json},
 * {@code textures/block/<id>.png} and {@code animations/<id>.animation.json}.
 */
public class GeoMachineBlockItem extends BlockItem implements GeoItem {

    private final String machineId;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public GeoMachineBlockItem(Block block, String machineId, Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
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
        controllers.add(new AnimationController<GeoMachineBlockItem>("controller", 0,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop(animation))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private GeoMachineItemRenderer renderer;

            @Override
            public @Nullable GeoItemRenderer<?> getGeoItemRenderer() {
                if (renderer == null) {
                    renderer = new GeoMachineItemRenderer(GeoMachineBlockItem.this);
                }
                return renderer;
            }
        });
    }
}
