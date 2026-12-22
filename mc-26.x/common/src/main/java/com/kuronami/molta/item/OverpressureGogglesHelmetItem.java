package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/** Overpressure goggles helmet: dwarven goggles night vision plus the goggles HUD, in the endgame set. */
public class OverpressureGogglesHelmetItem extends DwarvenGogglesItem {

    public OverpressureGogglesHelmetItem(Properties properties) {
        super(ModArmorMaterials.OVERPRESSURE, ArmorType.HELMET, properties);
    }
}
