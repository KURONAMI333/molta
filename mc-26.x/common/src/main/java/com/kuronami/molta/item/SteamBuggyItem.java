package com.kuronami.molta.item;

import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.logic.BuggyPhysicsLogic;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Placeable steam buggy: using it on a block spawns the buggy facing the
 * player, carrying over the steam charge and supercharged state stored on
 * the item. The tooltip shows the bare steam figure when charged.
 */
public class SteamBuggyItem extends Item {

    public SteamBuggyItem(Properties properties) {
        super(properties);
    }

    /** Steam (mB) stored on this stack, 0 when unset. */
    public static int getSteam(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof SteamBuggyItem)) {
            return 0;
        }
        Integer value = stack.get(ModDataComponents.STEAM_MB.get());
        return BuggyPhysicsLogic.clampBoiler(value == null ? 0 : value);
    }

    /** Stores the steam charge on this stack, clamped to the boiler capacity. */
    public static void setSteam(ItemStack stack, int steamMb) {
        stack.set(ModDataComponents.STEAM_MB.get(), BuggyPhysicsLogic.clampBoiler(steamMb));
    }

    /** Supercharged state stored on this stack. */
    public static boolean isSupercharged(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof SteamBuggyItem)) {
            return false;
        }
        Boolean value = stack.get(ModDataComponents.BUGGY_SUPERCHARGED.get());
        return value != null && value;
    }

    /** Stores the supercharged state on this stack. */
    public static void setSupercharged(ItemStack stack, boolean supercharged) {
        stack.set(ModDataComponents.BUGGY_SUPERCHARGED.get(), supercharged);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        if (!level.isClientSide()) {
            SteamBuggyEntity buggy = new SteamBuggyEntity(ModEntities.STEAM_BUGGY.get(), level);
            buggy.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            buggy.setYRot(player.getYRot());
            buggy.setSteamMb(getSteam(stack));
            buggy.setSupercharged(isSupercharged(stack));
            level.addFreshEntity(buggy);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        int steam = getSteam(stack);
        if (steam > 0) {
            tooltip.accept(Component.literal(String.format(Locale.US, "%,d / %,d mB",
                    steam, BuggyPhysicsLogic.BOILER_CAPACITY_MB)));
        }
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
