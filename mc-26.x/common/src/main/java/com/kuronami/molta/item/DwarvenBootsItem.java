package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Dwarven boots. The base boots cut landing damage; the overpressure boots
 * ({@link OverpressureBootsItem}) extend them with lava/fire protection and
 * the landing shockwave handled in {@link SteamGearServer}.
 */
public class DwarvenBootsItem extends Item {

    protected final ArmorMaterial material;
    protected final ArmorType type;

    public DwarvenBootsItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorType.BOOTS, properties, true);
    }

    protected DwarvenBootsItem(ArmorMaterial material, ArmorType type, Properties properties) {
        this(material, type, properties, false);
    }

    private DwarvenBootsItem(ArmorMaterial material, ArmorType type, Properties properties, boolean dwarvenModifiers) {
        super(prepare(properties, material, type, dwarvenModifiers));
        this.material = material;
        this.type = type;
    }

    private static Properties prepare(Properties properties, ArmorMaterial material, ArmorType type,
            boolean dwarvenModifiers) {
        properties.humanoidArmor(material, type);
        if (dwarvenModifiers) {
            properties.attributes(merge(material.createAttributes(type), modifiers()));
        }
        return properties;
    }

    private static ItemAttributeModifiers merge(ItemAttributeModifiers base, ItemAttributeModifiers extra) {
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        for (ItemAttributeModifiers.Entry entry : base.modifiers()) {
            builder.add(entry.attribute(), entry.modifier(), entry.slot());
        }
        for (ItemAttributeModifiers.Entry entry : extra.modifiers()) {
            builder.add(entry.attribute(), entry.modifier(), entry.slot());
        }
        return builder.build();
    }

    /** Builds the knockback-resistance modifiers for the item properties. */
    public static ItemAttributeModifiers modifiers() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath("molta", "dwarven_boots_knockback_resistance"),
                                0.60, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.FEET)
                .build();
    }
}
