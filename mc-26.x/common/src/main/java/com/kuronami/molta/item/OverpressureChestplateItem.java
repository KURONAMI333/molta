package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * Overpressure steam chestplate: a worn 64,000 mB steam reservoir. It is a
 * {@link SteamBacktankItem}, so the charging stand, the steam bar and every
 * steam-consuming gear item use it through the same helpers; the worn-tank
 * lookup prefers it over a Curios backtank and a plain chest backtank.
 */
public class OverpressureChestplateItem extends SteamBacktankItem {

    public OverpressureChestplateItem(Properties properties) {
        super(ModArmorMaterials.OVERPRESSURE, ArmorType.CHESTPLATE, properties);
    }

    @Override
    protected String armorGeoId() {
        return "overpressure_chestplate_armor";
    }

    @Override
    protected boolean armorGlows() {
        return true;
    }

    @Override
    public int getBarColor(net.minecraft.world.item.ItemStack stack) {
        return 0xE8B84A;
    }
}
