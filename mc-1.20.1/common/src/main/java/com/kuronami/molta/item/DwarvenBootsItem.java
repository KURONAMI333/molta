package com.kuronami.molta.item;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Dwarven boots. The base boots cut landing damage; the overpressure boots
 * ({@link OverpressureBootsItem}) extend them with lava/fire protection and
 * the landing shockwave handled in {@link SteamGearServer}.
 */
public class DwarvenBootsItem extends ArmorItem {

    private static final UUID BOOTS_KNOCKBACK_RESISTANCE_UUID =
            UUID.nameUUIDFromBytes("molta:dwarven_boots_knockback_resistance".getBytes(StandardCharsets.UTF_8));

    public DwarvenBootsItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorItem.Type.BOOTS, properties);
    }

    protected DwarvenBootsItem(ArmorMaterial material, ArmorItem.Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> attributes = ArrayListMultimap.create(super.getDefaultAttributeModifiers(slot));
        if (slot == EquipmentSlot.FEET) {
            attributes.put(Attributes.KNOCKBACK_RESISTANCE,
                    new AttributeModifier(BOOTS_KNOCKBACK_RESISTANCE_UUID,
                            "molta.dwarven_boots.knockback_resistance",
                            0.60D, AttributeModifier.Operation.ADDITION));
        }
        return attributes;
    }
}
