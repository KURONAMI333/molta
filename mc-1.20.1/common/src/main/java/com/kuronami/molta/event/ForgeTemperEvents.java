package com.kuronami.molta.event;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamPileHammerItem;
import com.kuronami.molta.logic.ForgeTemperLogic;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Runtime bonuses, tooltip and hit sparks for items stamped with
 * {@link MoltaItemData#isForgeTempered(ItemStack)}.
 *
 * <p>Tempering bonuses are computed on demand instead of being written into
 * item data: loaders call {@link #computeTemperBonusAttributes(ItemStack, EquipmentSlot)}
 * from their attribute-modifier hooks and {@link #breakSpeedMultiplier(ItemStack)}
 * from their block-break-speed hooks.
 */
public final class ForgeTemperEvents {

    public static final ResourceLocation TEMPERED_DAMAGE_ID =
            new ResourceLocation(Molta.MODID, "forge_tempered_damage");
    public static final ResourceLocation TEMPERED_MINING_SPEED_ID =
            new ResourceLocation(Molta.MODID, "forge_tempered_mining_speed");
    private static final int TOOLTIP_COLOR = 0xF5B942;

    private ForgeTemperEvents() {
    }

    public static boolean isTempered(ItemStack stack) {
        return MoltaItemData.isForgeTempered(stack);
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof SwordItem
                || item instanceof AxeItem
                || item instanceof TridentItem
                || item instanceof SteamPileHammerItem
                || stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES);
    }

    public static boolean isMiningTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof TridentItem
                || stack.is(ItemTags.SWORDS)) {
            return false;
        }
        return item instanceof DiggerItem
                || item instanceof ShearsItem
                || item instanceof SteamPileHammerItem;
    }

    public static boolean isArmor(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof ArmorItem;
    }

    /** True only for weapons, mining tools and armor that actually receive tempering bonuses. */
    public static boolean isTemperableGear(ItemStack stack) {
        return ForgeTemperLogic.isTemperableGear(isWeapon(stack), isMiningTool(stack), isArmor(stack));
    }

    public static ResourceLocation toughnessModifierId(EquipmentSlot slot) {
        return new ResourceLocation(Molta.MODID, "forge_tempered_toughness_" + slot.getName());
    }

    public static String tooltipKeyFor(ItemStack stack) {
        boolean weapon = isWeapon(stack);
        boolean tool = isMiningTool(stack);
        if (weapon && tool) {
            return "tooltip.molta.forge_tempered.weapon_tool";
        }
        if (weapon) {
            return "tooltip.molta.forge_tempered.weapon";
        }
        if (tool) {
            return "tooltip.molta.forge_tempered.tool";
        }
        if (isArmor(stack)) {
            return "tooltip.molta.forge_tempered.armor";
        }
        return "tooltip.molta.forge_tempered";
    }

    /**
     * Attribute modifiers granted by tempering for {@code stack} when equipped
     * in {@code slot}. Loaders add these in their attribute-modifier events.
     */
    public static Multimap<Attribute, AttributeModifier> computeTemperBonusAttributes(
            ItemStack stack, EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> bonuses = ArrayListMultimap.create();
        if (stack == null || stack.isEmpty() || slot == null || !isTempered(stack)) {
            return bonuses;
        }
        if (slot == EquipmentSlot.MAINHAND && isWeapon(stack)) {
            double bonus = ForgeTemperLogic.weaponDamageBonus(true, true);
            if (bonus > 0.0D) {
                bonuses.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                        modifierUuid(TEMPERED_DAMAGE_ID), TEMPERED_DAMAGE_ID.toString(),
                        bonus, AttributeModifier.Operation.ADDITION));
            }
        }
        if (isArmor(stack) && stack.getItem() instanceof ArmorItem armor
                && armor.getEquipmentSlot() == slot) {
            double bonus = ForgeTemperLogic.armorToughnessBonus(true, true);
            if (bonus > 0.0D) {
                ResourceLocation id = toughnessModifierId(slot);
                bonuses.put(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(
                        modifierUuid(id), id.toString(),
                        bonus, AttributeModifier.Operation.ADDITION));
            }
        }
        return bonuses;
    }

    /**
     * Block mining speed multiplier granted by tempering to {@code stack}.
     * Loaders multiply it into their break-speed calculation.
     */
    public static float breakSpeedMultiplier(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 1.0F;
        }
        return ForgeTemperLogic.miningSpeed(isMiningTool(stack), isTempered(stack), 1.0F);
    }

    /**
     * Kept for callers that used to stamp attribute modifiers into item data.
     * On 1.20.1 the bonuses are derived from the tempered flag by the loader
     * attribute and break-speed hooks, so no item data is rewritten.
     *
     * @return always {@code false}
     */
    public static boolean applyTemperingModifiers(ItemStack stack) {
        return false;
    }

    /**
     * Kept for loader tick hooks. Older worlds needed lazy migration of
     * stored attribute modifiers; 1.20.1 derives bonuses from the tempered
     * flag on demand, so there is nothing to migrate.
     */
    public static void migrateTemperedInventory(Player player) {
    }

    public static void onTooltip(ItemStack stack, List<Component> tooltip) {
        if (isTempered(stack)) {
            tooltip.add(Component.translatable(tooltipKeyFor(stack))
                    .withStyle(style -> style.withColor(TOOLTIP_COLOR)));
        }
    }

    public static void onAttackEntity(Player player, Entity target) {
        if (player == null || target == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!isTempered(player.getMainHandItem())) {
            return;
        }
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                ForgeTemperLogic.TEMPER_SPARK_COUNT, 0.25D, 0.25D, 0.25D, 0.06D);
    }

    private static UUID modifierUuid(ResourceLocation id) {
        return UUID.nameUUIDFromBytes(id.toString().getBytes(StandardCharsets.UTF_8));
    }
}
