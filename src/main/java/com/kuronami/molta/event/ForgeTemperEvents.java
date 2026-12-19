package com.kuronami.molta.event;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamPileHammerItem;
import com.kuronami.molta.logic.ForgeTemperLogic;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModParticles;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Runtime bonuses, tooltip and hit sparks for items stamped with
 * {@link ModDataComponents#FORGE_TEMPERED}.
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class ForgeTemperEvents {

    private static final ResourceLocation TEMPERED_DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "forge_tempered_damage");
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

    @SubscribeEvent
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!isTempered(stack)) {
            return;
        }
        if (isWeapon(stack)) {
            double bonus = ForgeTemperLogic.weaponDamageBonus(true, true);
            if (bonus > 0.0D) {
                event.addModifier(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(TEMPERED_DAMAGE_ID, bonus, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
            }
        }
        if (stack.getItem() instanceof ArmorItem armor) {
            double bonus = ForgeTemperLogic.armorToughnessBonus(true, true);
            if (bonus > 0.0D) {
                EquipmentSlot slot = armor.getEquipmentSlot();
                event.addModifier(Attributes.ARMOR_TOUGHNESS,
                        new AttributeModifier(toughnessModifierId(slot), bonus, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.bySlot(slot));
            }
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack held = event.getEntity().getMainHandItem();
        if (isTempered(held) && isMiningTool(held) && event.getNewSpeed() > 0.0F) {
            event.setNewSpeed(ForgeTemperLogic.miningSpeed(true, true, event.getNewSpeed()));
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (isTempered(stack)) {
            event.getToolTip().add(Component.translatable(tooltipKeyFor(stack))
                    .withStyle(style -> style.withColor(TOOLTIP_COLOR)));
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!isTempered(player.getMainHandItem())) {
            return;
        }
        Entity target = event.getTarget();
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                ForgeTemperLogic.TEMPER_SPARK_COUNT, 0.25D, 0.25D, 0.25D, 0.06D);
    }
}
