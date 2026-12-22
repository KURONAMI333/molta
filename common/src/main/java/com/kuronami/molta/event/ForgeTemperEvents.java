package com.kuronami.molta.event;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamPileHammerItem;
import com.kuronami.molta.logic.ForgeTemperLogic;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModParticles;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.List;

/**
 * Runtime bonuses, tooltip and hit sparks for items stamped with
 * {@link ModDataComponents#FORGE_TEMPERED}.
 *
 * <p>Tempering attribute bonuses (attack damage, block break speed and armor
 * toughness) are written directly into {@link DataComponents#ATTRIBUTE_MODIFIERS}
 * at temper time and lazily migrated on player tick for pre-existing worlds,
 * keeping behavior identical across all loaders without custom attribute events
 * or break-speed hooks.
 */
public final class ForgeTemperEvents {

    public static final ResourceLocation TEMPERED_DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "forge_tempered_damage");
    public static final ResourceLocation TEMPERED_MINING_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "forge_tempered_mining_speed");
    private static final int TOOLTIP_COLOR = 0xF5B942;

    private ForgeTemperEvents() {
    }

    public static boolean isTempered(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && Boolean.TRUE.equals(stack.get(ModDataComponents.FORGE_TEMPERED.get()));
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof SwordItem
                || item instanceof AxeItem
                || item instanceof TridentItem
                || item instanceof MaceItem
                || item instanceof SteamPileHammerItem
                || stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES);
    }

    public static boolean isMiningTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof MaceItem || item instanceof TridentItem
                || stack.is(ItemTags.SWORDS)) {
            return false;
        }
        return item instanceof DiggerItem
                || item instanceof ShearsItem
                || item instanceof SteamPileHammerItem
                || stack.has(DataComponents.TOOL);
    }

    public static boolean isArmor(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof ArmorItem;
    }

    /** True only for weapons, mining tools and armor that actually receive tempering bonuses. */
    public static boolean isTemperableGear(ItemStack stack) {
        return ForgeTemperLogic.isTemperableGear(isWeapon(stack), isMiningTool(stack), isArmor(stack));
    }

    public static ResourceLocation toughnessModifierId(EquipmentSlot slot) {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "forge_tempered_toughness_" + slot.getName());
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
     * Ensures {@code stack}'s {@link DataComponents#ATTRIBUTE_MODIFIERS} carries
     * all forge-tempering bonuses while preserving the item's default attributes.
     *
     * @return {@code true} if the stack's attribute modifiers component was updated
     */
    @SuppressWarnings("deprecation")
    public static boolean applyTemperingModifiers(ItemStack stack) {
        if (!isTempered(stack)) {
            return false;
        }
        boolean needsWeapon = isWeapon(stack) && ForgeTemperLogic.weaponDamageBonus(true, true) > 0.0D;
        boolean needsTool = isMiningTool(stack) && ForgeTemperLogic.TOOL_SPEED_BONUS > 1.0F;
        ArmorItem armor = stack.getItem() instanceof ArmorItem a
                && ForgeTemperLogic.armorToughnessBonus(true, true) > 0.0D ? a : null;
        if (!needsWeapon && !needsTool && armor == null) {
            return false;
        }

        ItemAttributeModifiers existing = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        boolean hasWeapon = !needsWeapon || hasModifier(existing, Attributes.ATTACK_DAMAGE, TEMPERED_DAMAGE_ID);
        boolean hasTool = !needsTool || hasModifier(existing, Attributes.BLOCK_BREAK_SPEED, TEMPERED_MINING_SPEED_ID);
        boolean hasArmor = armor == null
                || hasModifier(existing, Attributes.ARMOR_TOUGHNESS, toughnessModifierId(armor.getEquipmentSlot()));
        if (hasWeapon && hasTool && hasArmor) {
            return false;
        }

        ItemAttributeModifiers base = existing != null && !existing.modifiers().isEmpty()
                ? existing
                : stack.getItem().getDefaultAttributeModifiers();
        ItemAttributeModifiers updated = base;
        if (needsWeapon) {
            double bonus = ForgeTemperLogic.weaponDamageBonus(true, true);
            updated = updated.withModifierAdded(
                    Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(TEMPERED_DAMAGE_ID, bonus, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        if (needsTool) {
            double speedDelta = (double) ForgeTemperLogic.TOOL_SPEED_BONUS - 1.0D;
            updated = updated.withModifierAdded(
                    Attributes.BLOCK_BREAK_SPEED,
                    new AttributeModifier(TEMPERED_MINING_SPEED_ID, speedDelta,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                    EquipmentSlotGroup.MAINHAND);
        }
        if (armor != null) {
            EquipmentSlot slot = armor.getEquipmentSlot();
            double bonus = ForgeTemperLogic.armorToughnessBonus(true, true);
            updated = updated.withModifierAdded(
                    Attributes.ARMOR_TOUGHNESS,
                    new AttributeModifier(toughnessModifierId(slot), bonus, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.bySlot(slot));
        }
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, updated);
        return true;
    }

    private static boolean hasModifier(ItemAttributeModifiers modifiers, Holder<Attribute> attribute,
            ResourceLocation id) {
        if (modifiers == null || modifiers.modifiers().isEmpty()) {
            return false;
        }
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.matches(attribute, id)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lazily migrates pre-existing tempered items in a player's equipment and
     * inventory so worlds saved before component-based modifiers retain their
     * bonuses automatically.
     */
    public static void migrateTemperedInventory(Player player) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        applyTemperingModifiers(player.getMainHandItem());
        applyTemperingModifiers(player.getOffhandItem());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) {
                applyTemperingModifiers(player.getItemBySlot(slot));
            }
        }
        if (player.tickCount % 20 == 0) {
            var inv = player.getInventory();
            int size = inv.getContainerSize();
            for (int i = 0; i < size; i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.isEmpty()) {
                    applyTemperingModifiers(stack);
                }
            }
        }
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
}
