package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

/**
 * Armor materials: {@code dwarven} (helmet 2, chestplate 6, leggings 5,
 * boots 2, toughness 1.0, knocked-back resistance 0.15, repaired with bronze)
 * and the endgame {@code overpressure} set (helmet 3, chestplate 8, leggings
 * 6, boots 3, toughness 3.0, knocked-back resistance 0.1, repaired with core
 * alloy).
 *
 * <p>MC 26.3 models armor materials as the {@link ArmorMaterial} record with a
 * repair {@link TagKey} and an {@link EquipmentAssets} asset id; the two
 * constants below are plain static values consumed directly by the armor items.</p>
 */
public final class ModArmorMaterials {

    private static final Map<ArmorType, Integer> DWARVEN_DEFENSE = Map.of(
            ArmorType.BOOTS, 2,
            ArmorType.LEGGINGS, 5,
            ArmorType.CHESTPLATE, 6,
            ArmorType.HELMET, 2,
            ArmorType.BODY, 6);

    private static final Map<ArmorType, Integer> OVERPRESSURE_DEFENSE = Map.of(
            ArmorType.BOOTS, 3,
            ArmorType.LEGGINGS, 6,
            ArmorType.CHESTPLATE, 8,
            ArmorType.HELMET, 3,
            ArmorType.BODY, 8);

    private static final TagKey<Item> BRONZE_REPAIR_TAG = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/bronze"));

    private static final TagKey<Item> MOLTANIUM_REPAIR_TAG = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/moltanium"));

    public static final ArmorMaterial DWARVEN = new ArmorMaterial(
            12,
            DWARVEN_DEFENSE,
            12,
            SoundEvents.ARMOR_EQUIP_IRON,
            1.0F,
            0.15F,
            BRONZE_REPAIR_TAG,
            EquipmentAssets.IRON);

    public static final ArmorMaterial OVERPRESSURE = new ArmorMaterial(
            15,
            OVERPRESSURE_DEFENSE,
            15,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            3.0F,
            0.1F,
            MOLTANIUM_REPAIR_TAG,
            EquipmentAssets.NETHERITE);

    private ModArmorMaterials() {
    }
}
