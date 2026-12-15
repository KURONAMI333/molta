package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import com.kuronami.molta.registry.ModDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Dwarven goggles (helmet, defense 2). The night-vision toggle lives in
 * {@link ModDataComponents#GOGGLES_NIGHT_VISION}; flip it with the client
 * key or Shift+right-click. While on it burns 1 mB of steam per second
 * (handled server-side in {@link SteamGearServer}).
 */
public class DwarvenGogglesItem extends ArmorItem {

    public DwarvenGogglesItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorItem.Type.HELMET, properties);
    }

    protected DwarvenGogglesItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Properties properties) {
        super(material, type, properties);
    }

    public static boolean isNightVisionOn(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(ModDataComponents.GOGGLES_NIGHT_VISION.get()));
    }

    public static void setNightVision(ItemStack stack, boolean on) {
        if (on) {
            stack.set(ModDataComponents.GOGGLES_NIGHT_VISION.get(), Boolean.TRUE);
        } else {
            stack.remove(ModDataComponents.GOGGLES_NIGHT_VISION.get());
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player.isShiftKeyDown()) {
            setNightVision(stack, !isNightVisionOn(stack));
            return InteractionResultHolder.success(stack);
        }
        return super.use(level, player, hand);
    }
}
