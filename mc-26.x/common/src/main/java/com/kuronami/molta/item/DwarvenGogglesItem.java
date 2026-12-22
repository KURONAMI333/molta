package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModArmorMaterials;
import com.kuronami.molta.registry.ModDataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.Level;

/**
 * Dwarven goggles (helmet, defense 2). Night vision is on by default while
 * worn; the toggle lives in {@link ModDataComponents#GOGGLES_NIGHT_VISION} and
 * only an explicit {@code false} turns it off (sneak + right-click in hand
 * flips it). While on it burns 1 mB of steam per second (handled server-side
 * in {@link SteamGearServer}).
 */
public class DwarvenGogglesItem extends Item implements com.geckolib.animatable.GeoItem {

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache =
            com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    protected final ArmorMaterial material;
    protected final ArmorType type;

    public DwarvenGogglesItem(Properties properties) {
        this(ModArmorMaterials.DWARVEN, ArmorType.HELMET, properties);
    }

    protected DwarvenGogglesItem(ArmorMaterial material, ArmorType type, Properties properties) {
        super(properties.humanoidArmor(material, type));
        this.material = material;
        this.type = type;
    }

    /** GeoLib armor model id under {@code geo/}, {@code textures/armor/} and {@code animations/}. */
    protected String armorGeoId() {
        return "dwarven_goggles_armor";
    }

    /** True when the armor has a {@code <id>_glowmask.png} emissive layer. */
    protected boolean armorGlows() {
        return true;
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

    /** Night vision is enabled unless the stack carries an explicit {@code false}. */
    public static boolean isNightVisionEnabled(ItemStack stack) {
        return !Boolean.FALSE.equals(stack.get(ModDataComponents.GOGGLES_NIGHT_VISION.get()));
    }

    /** Writes the toggle; {@code false} is stored explicitly so it survives the default-on rule. */
    public static void setNightVisionEnabled(ItemStack stack, boolean enabled) {
        stack.set(ModDataComponents.GOGGLES_NIGHT_VISION.get(), enabled);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide()) {
            setNightVisionEnabled(stack, !isNightVisionEnabled(stack));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }
}
