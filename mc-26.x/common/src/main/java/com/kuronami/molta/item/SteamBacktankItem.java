package com.kuronami.molta.item;

import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModArmorMaterials;
import com.kuronami.molta.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Worn steam backtank (chestplate): holds up to
 * {@link SteamGearLogic#BACKTANK_CAPACITY_MB} mB of steam, shown as a
 * durability-style bar and a bare numeric tooltip line. The overpressure
 * chestplate extends this class with a
 * {@link EndgameGearLogic#OVERPRESSURE_CHEST_CAPACITY_MB} reservoir.
 */
public class SteamBacktankItem extends Item implements com.geckolib.animatable.GeoItem {

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache =
            com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    protected final ArmorMaterial material;
    protected final ArmorType type;

    public SteamBacktankItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorType.CHESTPLATE, properties);
    }

    protected SteamBacktankItem(ArmorMaterial material, ArmorType type, Properties properties) {
        super(properties.humanoidArmor(material, type));
        this.material = material;
        this.type = type;
    }

    /** GeoLib armor model id under {@code geo/}, {@code textures/armor/} and {@code animations/}. */
    protected String armorGeoId() {
        return "steam_backtank_armor";
    }

    /** True when the armor has a {@code <id>_glowmask.png} emissive layer. */
    protected boolean armorGlows() {
        return false;
    }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        MoltaGeoArmor.registerIdleController(this, controllers, armorGeoId());
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public void createGeoRenderer(java.util.function.Consumer<com.geckolib.animatable.client.GeoRenderProvider> consumer) {
        MoltaGeoArmor.createRenderer(consumer, armorGeoId(), armorGlows());
    }

    /** Steam capacity (mB) of the given tank stack. */
    public static int capacityOf(ItemStack stack) {
        return stack != null && stack.getItem() instanceof OverpressureChestplateItem
                ? EndgameGearLogic.OVERPRESSURE_CHEST_CAPACITY_MB
                : SteamGearLogic.BACKTANK_CAPACITY_MB;
    }

    private static int clamp(int steamMb, int capacityMb) {
        return Math.max(0, Math.min(capacityMb, steamMb));
    }

    /** Steam (mB) on this stack, 0 when unset or not a steam tank. */
    public static int getSteam(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof SteamBacktankItem)) {
            return 0;
        }
        Integer value = stack.get(ModDataComponents.STEAM_MB.get());
        return clamp(value == null ? 0 : value, capacityOf(stack));
    }

    /** Sets the steam charge, clamped into {@code [0, capacity]}. */
    public static void setSteam(ItemStack stack, int steamMb) {
        stack.set(ModDataComponents.STEAM_MB.get(), clamp(steamMb, capacityOf(stack)));
    }

    /** Adds steam up to capacity; returns the amount actually added. */
    public static int fillSteam(ItemStack stack, int amountMb) {
        int current = getSteam(stack);
        int added = Math.max(0, Math.min(amountMb, capacityOf(stack) - current));
        setSteam(stack, current + added);
        return added;
    }

    /**
     * Steam moved into {@code stack} in one charging tick: limited by the
     * rate, the source tank's amount and the stack's free space.
     */
    public static int chargeAmount(ItemStack stack, int sourceMb, int rateMbPerTick) {
        int space = capacityOf(stack) - getSteam(stack);
        return Math.max(0, Math.min(rateMbPerTick, Math.min(Math.max(0, sourceMb), space)));
    }

    /**
     * The worn steam tank, in consumption-priority order: an overpressure
     * chestplate in the chest slot, then (only when Curios is loaded) a
     * Curios backtank, then a chest-slot steam backtank.
     * {@code null}/empty when none is worn.
     */
    @Nullable
    public static ItemStack wornBacktank(Player player) {
        if (player == null) {
            return null;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest != null && chest.getItem() instanceof OverpressureChestplateItem) {
            return chest;
        }
        ItemStack accessory = MoltaPlatform.get().findAccessoryBacktank(player);
        if (accessory != null && !accessory.isEmpty()) {
            return accessory;
        }
        if (chest != null && chest.getItem() instanceof SteamBacktankItem) {
            return chest;
        }
        return null;
    }

    /**
     * Pays {@code costMb} steam from the worn tank (see
     * {@link #wornBacktank(Player)}). Returns false (and pays nothing) when no
     * tank is worn or it is short.
     */
    public static boolean consumeFromPlayer(Player player, int costMb) {
        ItemStack worn = wornBacktank(player);
        if (worn == null || worn.isEmpty()) {
            return false;
        }
        int current = getSteam(worn);
        if (costMb < 0 || current < costMb) {
            return false;
        }
        setSteam(worn, current - costMb);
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
        return Math.round(13.0F * getSteam(stack) / capacityOf(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xB8DCE8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.literal(String.format(Locale.US, "%,d / %,d mB",
                getSteam(stack), capacityOf(stack))));
    }
}
