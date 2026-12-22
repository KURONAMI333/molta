package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.item.SteamBacktankItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Optional Trinkets accessory lookup on Fabric 1.21.1. Uses reflection so
 * Trinkets stays completely optional at both compile and runtime.
 */
public final class MoltaTrinketsCompat {

    private static volatile boolean lookupFailed;
    private static Method getTrinketComponent;
    private static Method getEquipped;

    private MoltaTrinketsCompat() {
    }

    @Nullable
    public static ItemStack findBacktank(Player player) {
        if (player == null || lookupFailed) {
            return null;
        }
        try {
            if (getTrinketComponent == null) {
                Class<?> trinketsApi = Class.forName("dev.emi.trinkets.api.TrinketsApi");
                getTrinketComponent = trinketsApi.getMethod("getTrinketComponent", LivingEntity.class);
                Class<?> componentClass = Class.forName("dev.emi.trinkets.api.TrinketComponent");
                getEquipped = componentClass.getMethod("getEquipped", Predicate.class);
            }
            Object opt = getTrinketComponent.invoke(null, player);
            if (!(opt instanceof Optional<?> optional) || optional.isEmpty()) {
                return null;
            }
            Predicate<ItemStack> predicate = stack -> !stack.isEmpty()
                    && stack.getItem() instanceof SteamBacktankItem;
            Object equippedObj = getEquipped.invoke(optional.get(), predicate);
            if (equippedObj instanceof List<?> pairs && !pairs.isEmpty()) {
                Object first = pairs.get(0);
                // net.minecraft.util.Tuple<SlotReference, ItemStack> -> getB()
                Method getB = first.getClass().getMethod("getB");
                Object stackObj = getB.invoke(first);
                if (stackObj instanceof ItemStack stack && !stack.isEmpty()) {
                    return stack;
                }
            }
        } catch (Throwable ignored) {
            lookupFailed = true;
        }
        return null;
    }
}
