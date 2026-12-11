package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.ArmorItem;

/** Dwarven greaves (leggings, defense 5); steam dash is server-side in {@link SteamGearServer}. */
public class DwarvenGreavesItem extends ArmorItem {

    public DwarvenGreavesItem(Properties properties) {
        super(ModArmorMaterials.DWARVEN, ArmorItem.Type.LEGGINGS, properties);
    }
}
