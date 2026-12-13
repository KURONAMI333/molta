package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

import java.util.function.BiConsumer;

public class ModChestLootTableProvider implements LootTableSubProvider {
    public static final ResourceKey<LootTable> DWARVEN_STEAM_OUTPOST = ResourceKey.create(
            net.minecraft.core.registries.Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "chests/dwarven_steam_outpost"));

    @SuppressWarnings("unused")
    private final HolderLookup.Provider registries;

    public ModChestLootTableProvider(HolderLookup.Provider registries) {
        this.registries = registries;
    }

    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        LootPool.Builder pool1 = LootPool.lootPool()
                .setRolls(uniform(2.0F, 4.0F))
                .add(LootItem.lootTableItem(ModItems.CAST_IRON_INGOT.get())
                        .apply(SetItemCountFunction.setCount(uniform(2.0F, 6.0F))))
                .add(LootItem.lootTableItem(ModItems.TIN_INGOT.get())
                        .apply(SetItemCountFunction.setCount(uniform(2.0F, 5.0F))))
                .add(LootItem.lootTableItem(ModItems.LEAD_INGOT.get())
                        .apply(SetItemCountFunction.setCount(uniform(2.0F, 5.0F))))
                .add(LootItem.lootTableItem(ModItems.COPPER_PLATE.get())
                        .apply(SetItemCountFunction.setCount(uniform(2.0F, 5.0F))))
                .add(LootItem.lootTableItem(ModItems.CAST_IRON_PLATE.get())
                        .apply(SetItemCountFunction.setCount(uniform(1.0F, 4.0F))))
                .add(LootItem.lootTableItem(ModItems.BRONZE_GEAR.get())
                        .apply(SetItemCountFunction.setCount(uniform(1.0F, 3.0F))))
                .add(LootItem.lootTableItem(Items.COAL)
                        .apply(SetItemCountFunction.setCount(uniform(4.0F, 12.0F))));

        LootPool.Builder pool2 = LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(ModItems.SMITHING_HAMMER.get()).setWeight(3))
                .add(LootItem.lootTableItem(ModItems.STEAM_SAVER_VALVE.get()).setWeight(2))
                .add(LootItem.lootTableItem(ModItems.AUTO_EJECT_GEAR.get()).setWeight(2))
                .add(LootItem.lootTableItem(ModItems.STEAM_AUTOMATON_CORE.get()).setWeight(1))
                .add(LootItem.lootTableItem(ModItems.BRONZE_INGOT.get()).setWeight(4)
                        .apply(SetItemCountFunction.setCount(uniform(3.0F, 6.0F))));

        output.accept(DWARVEN_STEAM_OUTPOST, LootTable.lootTable().withPool(pool1).withPool(pool2));
    }

    private static UniformGenerator uniform(float min, float max) {
        return new UniformGenerator(ConstantValue.exactly(min), ConstantValue.exactly(max));
    }
}
