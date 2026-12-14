package com.kuronami.molta.item;

import com.kuronami.molta.compat.curios.MoltaCuriosCompat;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.registry.ModArmorMaterials;
import com.kuronami.molta.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/**
 * Worn steam backtank (chestplate): holds up to
 * {@link SteamGearLogic#BACKTANK_CAPACITY_MB} mB of steam, shown as a
 * durability-style bar and a bare numeric tooltip line.
 */
public class SteamBacktankItem extends ArmorItem {

    public SteamBacktankItem(Properties properties) {
        super(ModArmorMaterials.DWARVEN, ArmorItem.Type.CHESTPLATE, properties);
    }

    /** Steam (mB) on this stack, 0 when unset or not a backtank. */
    public static int getSteam(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof SteamBacktankItem)) {
            return 0;
        }
        Integer value = stack.get(ModDataComponents.STEAM_MB.get());
        return SteamGearLogic.clampSteam(value == null ? 0 : value);
    }

    /** Sets the steam charge, clamped into {@code [0, capacity]}. */
    public static void setSteam(ItemStack stack, int steamMb) {
        stack.set(ModDataComponents.STEAM_MB.get(), SteamGearLogic.clampSteam(steamMb));
    }

    /** Adds steam up to capacity; returns the amount actually added. */
    public static int fillSteam(ItemStack stack, int amountMb) {
        int added = SteamGearLogic.chargeAmount(amountMb, getSteam(stack), Math.max(0, amountMb));
        setSteam(stack, getSteam(stack) + added);
        return added;
    }

    /**
     * The worn backtank stack: chest slot first, then (only when Curios is
     * loaded) any Curios slot. {@code null}/empty when none is worn.
     */
    @Nullable
    public static ItemStack wornBacktank(Player player) {
        if (player == null) {
            return null;
        }
        ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
        if (worn != null && worn.getItem() instanceof SteamBacktankItem) {
            return worn;
        }
        if (ModList.get().isLoaded("curios")) {
            return MoltaCuriosCompat.findBacktank(player);
        }
        return null;
    }

    /**
     * Pays {@code costMb} steam from the backtank worn in the chest slot.
     * Returns false (and pays nothing) when no backtank is worn or it is short.
     */
    public static boolean consumeFromPlayer(Player player, int costMb) {
        ItemStack worn = wornBacktank(player);
        if (worn == null || worn.isEmpty()) {
            return false;
        }
        int current = getSteam(worn);
        if (!SteamGearLogic.canAfford(current, costMb)) {
            return false;
        }
        setSteam(worn, SteamGearLogic.afterConsume(current, costMb));
        return true;
    }

    /** Steam currently worn, for creative-mode checks that skip payment. */
    public static int wornSteam(Player player) {
        ItemStack worn = wornBacktank(player);
        return worn == null ? 0 : getSteam(worn);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getSteam(stack) / SteamGearLogic.BACKTANK_CAPACITY_MB);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xB8DCE8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
            TooltipFlag flag) {
        tooltip.add(Component.literal(String.format(Locale.US, "%,d / %,d mB",
                getSteam(stack), SteamGearLogic.BACKTANK_CAPACITY_MB)));
    }
}
