package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Placeable steam automaton core: using it on a block spawns the automaton
 * facing the player, with the clicked spot as its home position.
 */
public class SteamAutomatonCoreItem extends Item {

    public SteamAutomatonCoreItem(Properties properties) {
        super(properties);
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
        if (!level.isClientSide) {
            SteamAutomatonEntity automaton = new SteamAutomatonEntity(ModEntities.STEAM_AUTOMATON.get(), level);
            automaton.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            automaton.setYRot(player.getYRot() + 180.0F);
            automaton.setHomePos(pos);
            automaton.setOwnerUuid(player.getUUID());
            automaton.setSteamMb(SteamAutomatonEntity.STEAM_CAPACITY_MB);
            automaton.setDormant(false);
            automaton.setPlayerCreated(true);
            automaton.setPersistenceRequired();
            level.addFreshEntity(automaton);
            MoltaSoundCues.playSteamPuff(level, pos, SoundSource.PLAYERS, 0.40F, 1.0F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
