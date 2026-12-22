package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.ArmorItem;

/** Overpressure impact boots: full fall-damage immunity, landing shockwave and fire protection. */
public class OverpressureBootsItem extends DwarvenBootsItem {

    public OverpressureBootsItem(Properties properties) {
        super(ModArmorMaterials.OVERPRESSURE, ArmorItem.Type.BOOTS, properties);
    }
}
