package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Placeable steam automaton core: using it on a block spawns the automaton
 * facing the player with the clicked spot as its home. A core recovered with
 * the smithing hammer carries the automaton's loadout, health, steam and
 * behavior mode, which are restored on summon.
 */
public class SteamAutomatonCoreItem extends Item {

    public SteamAutomatonCoreItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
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
            SteamAutomatonEntity automaton = new SteamAutomatonEntity(ModEntities.STEAM_AUTOMATON.get(), level);
            automaton.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            automaton.setYRot(player.getYRot() + 180.0F);
            CompoundTag snapshot = readSnapshot(stack);
            if (snapshot != null) {
                automaton.readCoreSnapshot(snapshot);
                if (automaton.getOwnerUuid() == null) {
                    automaton.setOwnerUuid(player.getUUID());
                }
            } else {
                automaton.setOwnerUuid(player.getUUID());
                automaton.setSteamMb(SteamAutomatonEntity.STEAM_CAPACITY_MB);
                automaton.setDormant(false);
                automaton.setBehaviorMode(SteamAutomatonEntity.BehaviorMode.FOLLOW);
            }
            automaton.setHomePos(pos);
            automaton.setPlayerCreated(true);
            automaton.setPersistenceRequired();
            level.addFreshEntity(automaton);
            MoltaSoundCues.playSteamPuff(level, pos, SoundSource.PLAYERS, 0.40F, 1.0F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    private static CompoundTag readSnapshot(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        CompoundTag custom = data.copyTag();
        if (!custom.contains(SteamAutomatonEntity.CORE_SNAPSHOT_KEY)) {
            return null;
        }
        return custom.getCompoundOrEmpty(SteamAutomatonEntity.CORE_SNAPSHOT_KEY);
    }
}
