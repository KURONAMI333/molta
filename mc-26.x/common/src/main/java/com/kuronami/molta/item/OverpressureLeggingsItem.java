package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/** Overpressure steam leggings: a 10 m high-pressure steam dash on the R key. */
public class OverpressureLeggingsItem extends DwarvenGreavesItem {

    public OverpressureLeggingsItem(Properties properties) {
        super(ModArmorMaterials.OVERPRESSURE, ArmorType.LEGGINGS, properties);
    }
}
