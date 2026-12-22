package com.kuronami.molta.forge.mixin;

import com.kuronami.molta.item.DwarvenGogglesItem;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.machine.client.render.MoltaGeoArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Consumer;

/**
 * Wires Forge 1.20.1 {@link IClientItemExtensions#getHumanoidArmorModel} for
 * Molta's 3D GeckoLib 4.8.6 armor items ({@link DwarvenGogglesItem},
 * {@link SteamBacktankItem} and their Overpressure subclasses).
 */
@Mixin(value = {DwarvenGogglesItem.class, SteamBacktankItem.class}, remap = false)
public abstract class ForgeGeoArmorMixin {

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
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
        consumer.accept(new IClientItemExtensions() {
            private MoltaGeoArmorRenderer renderer;

            @Override
            public @NotNull HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity livingEntity, ItemStack itemStack, EquipmentSlot equipmentSlot,
                    HumanoidModel<?> original) {
                if (renderer == null) {
                    renderer = new MoltaGeoArmorRenderer<>(geoId, glows);
                }
                renderer.prepForRender(livingEntity, itemStack, equipmentSlot, original);
                return renderer;
            }
        });
    }
}
