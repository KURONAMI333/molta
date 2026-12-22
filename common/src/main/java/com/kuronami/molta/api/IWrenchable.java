package com.kuronami.molta.api;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Interaction hook for blocks that respond to the smithing hammer.
 */
public interface IWrenchable {
    InteractionResult onHammerUse(UseOnContext ctx);
}
