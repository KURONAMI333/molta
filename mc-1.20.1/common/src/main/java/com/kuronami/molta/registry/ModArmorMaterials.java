package com.kuronami.molta.registry;

import com.google.common.base.Suppliers;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 1.20.1 armor materials: {@code dwarven} (helmet 2, chestplate 6, leggings 5,
 * boots 2, toughness 1.0, knockback resistance 0.15, repaired with bronze)
 * and the endgame {@code overpressure} set (helmet 3, chestplate 8, leggings
 * 6, boots 3, toughness 3.0, knockback resistance 0.1, repaired with core
 * alloy). Durability factors 15 / 37 reproduce the item durability values
 * 165/240/225/195 and 407/592/555/481.
 */
public enum ModArmorMaterials implements ArmorMaterial {
    DWARVEN("dwarven", 15, 12, SoundEvents.ARMOR_EQUIP_IRON,
            Suppliers.memoize(() -> Ingredient.of(TagKey.create(
                    Registries.ITEM, new ResourceLocation("c", "ingots/bronze")))),
            1.0F, 0.15F,
            defenseMap(2, 6, 5, 2)),
    OVERPRESSURE("overpressure", 37, 15, SoundEvents.ARMOR_EQUIP_NETHERITE,
            Suppliers.memoize(() -> Ingredient.of(ModItems.MOLTANIUM_INGOT.get())),
            3.0F, 0.1F,
            defenseMap(3, 8, 6, 3));

    private final String name;
    private final int durabilityFactor;
    private final int enchantmentValue;
    private final SoundEvent equipSound;
    private final Supplier<Ingredient> repairIngredient;
    private final float toughness;
    private final float knockbackResistance;
    private final Map<ArmorItem.Type, Integer> defense;

    ModArmorMaterials(String name, int durabilityFactor, int enchantmentValue, SoundEvent equipSound,
            Supplier<Ingredient> repairIngredient, float toughness, float knockbackResistance,
            Map<ArmorItem.Type, Integer> defense) {
        this.name = name;
        this.durabilityFactor = durabilityFactor;
        this.enchantmentValue = enchantmentValue;
        this.equipSound = equipSound;
        this.repairIngredient = repairIngredient;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
        this.defense = defense;
    }

    private static Map<ArmorItem.Type, Integer> defenseMap(int helmet, int chestplate, int leggings, int boots) {
        EnumMap<ArmorItem.Type, Integer> map = new EnumMap<>(ArmorItem.Type.class);
        map.put(ArmorItem.Type.HELMET, helmet);
        map.put(ArmorItem.Type.CHESTPLATE, chestplate);
        map.put(ArmorItem.Type.LEGGINGS, leggings);
        map.put(ArmorItem.Type.BOOTS, boots);
        return map;
    }

    private static int baseDurability(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
        };
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return baseDurability(type) * this.durabilityFactor;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return this.defense.getOrDefault(type, 0);
    }

    @Override
    public int getEnchantmentValue() {
        return this.enchantmentValue;
    }

    @Override
    public SoundEvent getEquipSound() {
        return this.equipSound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return this.repairIngredient.get();
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public float getToughness() {
        return this.toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return this.knockbackResistance;
    }
}
