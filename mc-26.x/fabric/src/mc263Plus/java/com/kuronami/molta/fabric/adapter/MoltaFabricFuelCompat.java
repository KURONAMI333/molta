package com.kuronami.molta.fabric.adapter;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** 26.3+ shape: burn time comes from the cooking-fuel component and loot providers. */
public final class MoltaFabricFuelCompat {

    private MoltaFabricFuelCompat() {
    }

    public static int burnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        CookingFuel fuel = stack.get(DataComponents.COOKING_FUEL);
        if (fuel == null) {
            return 0;
        }
        ResolvableInt burnTime = fuel.burnTime();
        if (burnTime instanceof ResolvableInt.Constant constant) {
            return constant.value();
        }
        MinecraftServer server = FabricMoltaPlatform.currentServer();
        if (server == null || !(burnTime instanceof ResolvableInt.Reference reference)) {
            return 0;
        }
        Optional<Holder.Reference<ContextIntProvider>> provider = server.registryAccess()
                .lookupOrThrow(Registries.CONTEXT_INT_PROVIDER).get(reference.key());
        if (provider.isEmpty()) {
            return 0;
        }
        LootContext context = new LootContext.Builder(
                new LootParams.Builder(server.overworld()).create(LootContextParamSets.EMPTY))
                .create(Optional.empty());
        return provider.get().value().getInt(context);
    }
}
