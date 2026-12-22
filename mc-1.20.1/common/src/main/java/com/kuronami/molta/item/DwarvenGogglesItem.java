package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Dwarven goggles (helmet, defense 2). Night vision is on by default while
 * worn; the toggle lives in the item NBT ({@code GOGGLES_NIGHT_VISION} via
 * {@link MoltaItemData}) and only an explicit {@code false} turns it off
 * (sneak + right-click in hand flips it). While on it burns 1 mB of steam per
 * second (handled server-side in {@link SteamGearServer}).
 */
public class DwarvenGogglesItem extends ArmorItem implements software.bernie.geckolib.animatable.GeoItem {

    private final software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache geoCache =
            software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    public DwarvenGogglesItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorItem.Type.HELMET, properties);
    }

    protected DwarvenGogglesItem(ArmorMaterial material, ArmorItem.Type type, Properties properties) {
        super(material, type, properties);
    }

    /** GeoLib armor model id under {@code geo/}, {@code textures/armor/} and {@code animations/}. */
    public String armorGeoId() {
        return "dwarven_goggles_armor";
    }

    /** True when the armor has a {@code <id>_glowmask.png} emissive layer. */
    public boolean armorGlows() {
        return true;
    }

    @Override
    public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar controllers) {
        MoltaGeoArmor.registerIdleController(this, controllers, armorGeoId());
    }

    @Override
    public software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // Satisfies GeckoLib 4.8.6 Fabric's SingletonGeoAnimatable contract (overridden by Fabric mixin; unused on Forge).
    public void createRenderer(java.util.function.Consumer<Object> consumer) {
    }

    public java.util.function.Supplier<Object> getRenderProvider() {
        return () -> null;
    }

    /** Night vision is enabled unless the stack carries an explicit {@code false}. */
    public static boolean isNightVisionEnabled(ItemStack stack) {
        return MoltaItemData.isGogglesNightVisionEnabled(stack);
    }

    /** Writes the toggle; {@code false} is stored explicitly so it survives the default-on rule. */
    public static void setNightVisionEnabled(ItemStack stack, boolean enabled) {
        MoltaItemData.setGogglesNightVisionEnabled(stack, enabled);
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
