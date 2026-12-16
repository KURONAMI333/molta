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
 * Dwarven goggles (helmet, defense 2). Night vision is on by default while
 * worn; the toggle lives in {@link ModDataComponents#GOGGLES_NIGHT_VISION} and
 * only an explicit {@code false} turns it off (sneak + right-click in hand
 * flips it). While on it burns 1 mB of steam per second (handled server-side
 * in {@link SteamGearServer}).
 */
public class DwarvenGogglesItem extends ArmorItem {

    public DwarvenGogglesItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorItem.Type.HELMET, properties);
    }

    protected DwarvenGogglesItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Properties properties) {
        super(material, type, properties);
    }

    /** Night vision is enabled unless the stack carries an explicit {@code false}. */
    public static boolean isNightVisionEnabled(ItemStack stack) {
        return !Boolean.FALSE.equals(stack.get(ModDataComponents.GOGGLES_NIGHT_VISION.get()));
    }

    /** Writes the toggle; {@code false} is stored explicitly so it survives the default-on rule. */
    public static void setNightVisionEnabled(ItemStack stack, boolean enabled) {
        stack.set(ModDataComponents.GOGGLES_NIGHT_VISION.get(), enabled);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide()) {
            setNightVisionEnabled(stack, !isNightVisionEnabled(stack));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
