package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.resources.ResourceLocation;

/**
 * Dwarven boots (boots, defense 2): +0.60 knockback resistance via a
 * feet-slot attribute modifier, plus lava/fire protection while the worn
 * backtank has steam (handled server-side in {@link SteamGearServer}).
 */
public class DwarvenBootsItem extends ArmorItem {

    public DwarvenBootsItem(Properties properties) {
        super(ModArmorMaterials.DWARVEN, ArmorItem.Type.BOOTS, properties);
    }

    /** Builds the knockback-resistance modifiers for the item properties. */
    public static net.minecraft.world.item.component.ItemAttributeModifiers modifiers() {
        return net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        new AttributeModifier(
                                ResourceLocation.fromNamespaceAndPath("molta", "dwarven_boots_knockback_resistance"),
                                0.60, AttributeModifier.Operation.ADD_VALUE),
                        net.minecraft.world.entity.EquipmentSlotGroup.FEET)
                .build();
    }
}
