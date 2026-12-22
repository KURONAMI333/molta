package com.kuronami.molta.fabric.adapter;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.FuelValues;
import org.jetbrains.annotations.Nullable;

/** 26.1.2/26.2 shape: fuel values live on the server and burn time is a level lookup. */
public final class MoltaFabricFuelCompat {

    private MoltaFabricFuelCompat() {
    }

    public static int burnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) {
        MinecraftServer server = FabricMoltaPlatform.currentServer();
        if (server == null) {
            return 0;
        }
        FuelValues fuelValues = server.fuelValues();
        return fuelValues == null ? 0 : fuelValues.burnDuration(stack);
    }
}
