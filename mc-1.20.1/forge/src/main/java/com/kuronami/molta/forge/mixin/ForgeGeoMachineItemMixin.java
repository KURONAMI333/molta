package com.kuronami.molta.forge.mixin;

import com.kuronami.molta.item.GeoMachineBlockItem;
import com.kuronami.molta.machine.client.render.GeoMachineItemRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Consumer;

/**
 * Wires Forge 1.20.1 {@link IClientItemExtensions#getCustomRenderer()} for
 * {@link GeoMachineBlockItem} so GeckoLib 4.8.6 renders 3D machine items.
 */
@Mixin(value = GeoMachineBlockItem.class, remap = false)
public abstract class ForgeGeoMachineItemMixin {

    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        GeoMachineBlockItem self = (GeoMachineBlockItem) (Object) this;
        consumer.accept(new IClientItemExtensions() {
            private GeoMachineItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new GeoMachineItemRenderer(self);
                }
                return renderer;
            }
        });
    }
}
