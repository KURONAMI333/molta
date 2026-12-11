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
 * Dwarven armor material: helmet 2, chestplate 6, leggings 5, boots 2,
 * toughness 1.0, knockback resistance 0.15, repaired with bronze ingots.
 * Layer textures are {@code textures/models/armor/dwarven_layer_1.png} and
 * {@code dwarven_layer_2.png}.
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

    private static Supplier<Ingredient> memoizedRepair() {
        return Suppliers.memoize(() -> Ingredient.of(TagKey.create(
                Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/bronze"))));
    }

    private ModArmorMaterials() {
    }

    public static void register(IEventBus modEventBus) {
        ARMOR_MATERIALS.register(modEventBus);
    }
}
