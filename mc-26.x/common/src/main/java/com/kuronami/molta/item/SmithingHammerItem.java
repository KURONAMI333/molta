package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineAtmosphere;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class SmithingHammerItem extends Item {
    public SmithingHammerItem(Properties properties) {
        super(properties);
    }

    // NeoForge IItemExtension hook (omits @Override for pure-vanilla common compile; Fabric hooks FabricItem#getRecipeRemainder).
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    // NeoForge IItemExtension hook (omits @Override for pure-vanilla common compile).
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copy();
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();

        if (ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) {
            InteractionResult pickup = HammerPickupHelper.tryPickup(ctx);
            if (pickup != InteractionResult.PASS) {
                return pickup;
            }
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof IWrenchable wrenchable) {
            InteractionResult result = wrenchable.onHammerUse(ctx);
            if (result.consumesAction() && !level.isClientSide()) {
                MoltaSoundCues.playHammerStrike(level, pos, SoundSource.PLAYERS, 0.50F, 1.0F);
                MachineAtmosphere.burstHammerSpark(level, pos);
            }
            return result;
        }
        return super.useOn(ctx);
    }
}
