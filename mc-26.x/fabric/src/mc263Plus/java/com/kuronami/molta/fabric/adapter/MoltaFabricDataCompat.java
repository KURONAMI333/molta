package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.registry.ModItems;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.Compostable;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

/** 26.3+ shape: fuel and compost are item components set through Fabric's default component events. */
public final class MoltaFabricDataCompat {

    private MoltaFabricDataCompat() {
    }

    public static void registerFuelAndCompost() {
        DefaultItemComponentEvents.MODIFY.register(context -> {
            context.modify(ModItems.SAWDUST.get(), builder -> {
                builder.set(DataComponents.COOKING_FUEL,
                        new CookingFuel(new ResolvableInt.Constant(100), new ResolvableFloat.Constant(1.0F)));
                builder.set(DataComponents.COMPOSTABLE,
                        new Compostable(ContextIntProviders.COMPOSTABLE_LOW_MEDIUM));
            });
            context.modify(ModItems.SAWDUST_BRIQUETTE.get(), builder -> builder.set(
                    DataComponents.COOKING_FUEL,
                    new CookingFuel(new ResolvableInt.Constant(1600), new ResolvableFloat.Constant(1.0F))));
        });
    }
}
