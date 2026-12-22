package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;

/** Dwarven greaves (leggings); steam dash is server-side in {@link SteamGearServer}. */
public class DwarvenGreavesItem extends ArmorItem {

    public DwarvenGreavesItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorItem.Type.LEGGINGS, properties);
    }

    protected DwarvenGreavesItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Properties properties) {
        super(material, type, properties);
    }
}
