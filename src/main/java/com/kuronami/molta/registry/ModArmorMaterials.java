package com.kuronami.molta.registry;

import com.google.common.base.Suppliers;
import com.kuronami.molta.Molta;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

/**
 * Armor materials: {@code dwarven} (helmet 2, chestplate 6, leggings 5,
 * boots 2, toughness 1.0, knocked-back resistance 0.15, repaired with bronze)
 * and the endgame {@code overpressure} set (helmet 3, chestplate 8, leggings
 * 6, boots 3, toughness 3.0, knocked-back resistance 0.1, repaired with core
 * alloy). Layer textures are {@code textures/models/armor/<name>_layer_1.png}
 * and {@code <name>_layer_2.png}.
 */
public final class ModArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, Molta.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> DWARVEN =
            ARMOR_MATERIALS.register("dwarven", () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), defense -> {
                        defense.put(ArmorItem.Type.BOOTS, 2);
                        defense.put(ArmorItem.Type.LEGGINGS, 5);
                        defense.put(ArmorItem.Type.CHESTPLATE, 6);
                        defense.put(ArmorItem.Type.HELMET, 2);
                        defense.put(ArmorItem.Type.BODY, 6);
                    }),
                    12,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    memoizedRepair(),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "dwarven"))),
                    1.0F,
                    0.15F));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> OVERPRESSURE =
            ARMOR_MATERIALS.register("overpressure", () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), defense -> {
                        defense.put(ArmorItem.Type.BOOTS, 3);
                        defense.put(ArmorItem.Type.LEGGINGS, 6);
                        defense.put(ArmorItem.Type.CHESTPLATE, 8);
                        defense.put(ArmorItem.Type.HELMET, 3);
                        defense.put(ArmorItem.Type.BODY, 8);
                    }),
                    15,
                    SoundEvents.ARMOR_EQUIP_NETHERITE,
                    memoizedCoreAlloyRepair(),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "overpressure"))),
                    3.0F,
                    0.1F));

    private static Supplier<Ingredient> memoizedRepair() {
        return Suppliers.memoize(() -> Ingredient.of(TagKey.create(
                Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/bronze"))));
    }

    private static Supplier<Ingredient> memoizedCoreAlloyRepair() {
        return Suppliers.memoize(() -> Ingredient.of(ModItems.CORE_ALLOY_INGOT.get()));
    }

    private ModArmorMaterials() {
    }

    public static void register(IEventBus modEventBus) {
        ARMOR_MATERIALS.register(modEventBus);
    }
}
