package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/** Overpressure impact boots: full fall-damage immunity, landing shockwave and fire protection. */
public class OverpressureBootsItem extends DwarvenBootsItem {

    public OverpressureBootsItem(Properties properties) {
        super(ModArmorMaterials.OVERPRESSURE, ArmorType.BOOTS, properties);
    }
}
