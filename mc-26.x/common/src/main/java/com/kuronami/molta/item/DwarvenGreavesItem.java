package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

/** Dwarven greaves (leggings); steam dash is server-side in {@link SteamGearServer}. */
public class DwarvenGreavesItem extends Item {

    protected final ArmorMaterial material;
    protected final ArmorType type;

    public DwarvenGreavesItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorType.LEGGINGS, properties);
    }

    protected DwarvenGreavesItem(ArmorMaterial material, ArmorType type, Properties properties) {
        super(properties.humanoidArmor(material, type));
        this.material = material;
        this.type = type;
    }
}
