package com.kuronami.molta.item;

import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.registry.ModSounds;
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

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copy();
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof IWrenchable wrenchable) {
            InteractionResult result = wrenchable.onHammerUse(ctx);
            if (result.consumesAction() && !level.isClientSide()) {
                level.playSound(null, pos, ModSounds.HAMMER_STRIKE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                MachineAtmosphere.burstHammerSpark(level, pos);
            }
            return result;
        }
        return super.useOn(ctx);
    }
}
