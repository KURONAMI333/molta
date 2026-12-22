package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;

/**
 * Dwarven boots. The base boots cut landing damage; the overpressure boots
 * ({@link OverpressureBootsItem}) extend them with lava/fire protection and
 * the landing shockwave handled in {@link SteamGearServer}.
 */
public class DwarvenBootsItem extends ArmorItem {

    public DwarvenBootsItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorItem.Type.BOOTS, properties);
    }

    protected DwarvenBootsItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Properties properties) {
        super(material, type, properties);
    }

    /** Builds the knockback-resistance modifiers for the item properties. */
    public static ItemAttributeModifiers modifiers() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        new AttributeModifier(
                                ResourceLocation.fromNamespaceAndPath("molta", "dwarven_boots_knockback_resistance"),
                                0.60, AttributeModifier.Operation.ADD_VALUE),
                        net.minecraft.world.entity.EquipmentSlotGroup.FEET)
                .build();
    }
}
