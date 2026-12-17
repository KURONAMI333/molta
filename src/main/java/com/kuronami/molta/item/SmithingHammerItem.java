package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.api.IWrenchable;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.logic.AutomatonRoleLogic;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineAtmosphere;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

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
        ItemStack held = ctx.getItemInHand();

        // Automaton link/zone marking armed by sneak-right-click on the automaton:
        // this click places the next point (porter source/dest, miner corner 1/2).
        if (applyAutomatonConfig(level, held, pos)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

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

    private boolean applyAutomatonConfig(Level level, ItemStack held, BlockPos pos) {
        CustomData data = held.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        CompoundTag cfg = data.copyTag();
        String uuidText = cfg.getString(SteamAutomatonEntity.CFG_AUTOMATON_UUID);
        if (uuidText.isEmpty()) {
            return false;
        }
        if (level.isClientSide()) {
            return true;
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(uuidText);
        } catch (IllegalArgumentException ignored) {
            clearConfig(held, cfg);
            return true;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        if (!(serverLevel.getEntity(uuid) instanceof SteamAutomatonEntity automaton)) {
            clearConfig(held, cfg);
            return true;
        }

        boolean finished = false;
        if (automaton.hasPorterHarness()) {
            if (automaton.getPorterSourcePos() == null || automaton.getPorterDestPos() != null) {
                automaton.setPorterSourcePos(pos);
                automaton.setPorterDestPos(null);
            } else {
                automaton.setPorterDestPos(pos);
                finished = true;
            }
        } else if (automaton.hasDrillArm()) {
            BlockPos c1 = automaton.getMineCorner1();
            if (c1 == null || automaton.getMineCorner2() != null) {
                automaton.setMineCorner1(pos);
                automaton.setMineCorner2(null);
            } else if (AutomatonRoleLogic.validateMineBox(
                    c1.getX(), c1.getY(), c1.getZ(), pos.getX(), pos.getY(), pos.getZ())) {
                automaton.setMineCorner2(pos);
                finished = true;
            } else {
                // Oversized box rejected: keep corner 1, refuse corner 2.
                MoltaSoundCues.playSteamPuff(level, pos, SoundSource.PLAYERS, 0.40F, 0.7F);
                return true;
            }
        } else {
            clearConfig(held, cfg);
            return true;
        }

        MoltaSoundCues.playHammerStrike(level, pos, SoundSource.PLAYERS, 0.50F, 1.0F);
        serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 3, 0.25D, 0.25D, 0.25D, 0.04D);
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D, 6, 0.3D, 0.3D, 0.3D, 0.04D);
        if (finished) {
            clearConfig(held, cfg);
        } else {
            held.set(DataComponents.CUSTOM_DATA, CustomData.of(cfg));
        }
        return true;
    }

    private static void clearConfig(ItemStack held, CompoundTag cfg) {
        cfg.remove(SteamAutomatonEntity.CFG_AUTOMATON_UUID);
        cfg.remove(SteamAutomatonEntity.CFG_MODE);
        if (cfg.isEmpty()) {
            held.remove(DataComponents.CUSTOM_DATA);
        } else {
            held.set(DataComponents.CUSTOM_DATA, CustomData.of(cfg));
        }
    }
}
