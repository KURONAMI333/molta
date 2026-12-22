package com.kuronami.molta.neoforge.adapter;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.FuelValues;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/** 26.1.2/26.2 shape: fuel values live on the server and burn time is a level lookup. */
public final class MoltaFuelCompat {

    private MoltaFuelCompat() {
    }

    public static int burnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return 0;
        }
        FuelValues fuelValues = server.fuelValues();
        return fuelValues == null ? 0 : fuelValues.burnDuration(stack);
    }
}
