package com.kuronami.molta.item;

import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class EngineersManualItem extends Item {
    public static final String BOOK_ID = "molta:molta";

    public EngineersManualItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() && MoltaPlatform.get().isModLoaded("kuronami_guide")) {
            MoltaClientPlatform.get().openGuideBook(BOOK_ID);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }
}
