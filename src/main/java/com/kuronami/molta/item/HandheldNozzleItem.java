package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Handheld nozzle: right-click sprays from the worn steam backtank.
 * A blaze-fuel container in the inventory (25 mB or more) plus 40 mB of
 * steam gives a short flame jet; otherwise 80 mB of steam gives a strong
 * air blast. Ten ticks of cooldown either way, free in creative.
 */
public class HandheldNozzleItem extends Item {
    public static final int BLAZE_CONTAINER_MB = 25;
    public static final int BLAZE_STEAM_MB = 40;
    public static final int STEAM_BLAST_MB = 80;
    public static final int COOLDOWN_TICKS = 10;
    public static final int BLAZE_RANGE = 6;
    public static final int STEAM_RANGE = 8;
    public static final double STEAM_BLAST_SPEED = 0.8;

    public HandheldNozzleItem(Properties properties) {
        super(properties);
    }

    private record BlazeContainer(int slot, IFluidHandler handler, int drainAmount) {
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResultHolder.fail(stack);
        }
        boolean creative = player.getAbilities().instabuild;
        BlazeContainer blaze = creative ? null : findBlazeContainer(player);
        boolean blazeMode = false;
        if (blaze != null) {
            if (SteamBacktankItem.consumeFromPlayer(player, BLAZE_STEAM_MB)) {
                blazeMode = true;
            } else if (!SteamBacktankItem.consumeFromPlayer(player, STEAM_BLAST_MB)) {
                return InteractionResultHolder.fail(stack);
            }
        } else if (!creative && !SteamBacktankItem.consumeFromPlayer(player, STEAM_BLAST_MB)) {
            return InteractionResultHolder.fail(stack);
        }
        if (creative) {
            // Creative spray picks the blaze jet when a container is present.
            blazeMode = findBlazeContainer(player) != null;
        }

        player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN_TICKS);
        Vec3 look = player.getViewVector(1.0F);
        Direction direction = Direction.getNearest(look.x, look.y, look.z);
        BlockPos origin = BlockPos.containing(player.getEyePosition());
        level.playSound(null, player.blockPosition(), ModSounds.STEAM_PUFF.get(),
                SoundSource.PLAYERS, 1.0F, 1.0F);

        if (blazeMode) {
            if (!creative && blaze != null) {
                drainBlazeContainer(player, blaze);
            }
            List<BlockPos> cells = CopperPipeNozzleBlockEntity.lineCells(origin, direction, BLAZE_RANGE);
            for (LivingEntity living : CopperPipeNozzleBlockEntity.blazeTargets(level, cells, player)) {
                living.hurt(level.damageSources().onFire(), 2.0F);
                living.igniteForSeconds(2.0F);
            }
            if (level instanceof ServerLevel server) {
                CopperPipeNozzleBlockEntity.smeltItemsInJet(server, cells);
                for (BlockPos cell : cells) {
                    server.sendParticles(ParticleTypes.FLAME, cell.getX() + 0.5, cell.getY() + 0.5,
                            cell.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                }
            }
        } else {
            List<BlockPos> cells = CopperPipeNozzleBlockEntity.lineCells(origin, direction, STEAM_RANGE);
            CopperPipeNozzleBlockEntity.applySteamFlow(level, cells,
                    Vec3.atLowerCornerOf(direction.getNormal()), STEAM_BLAST_SPEED, player);
            if (level instanceof ServerLevel server) {
                for (BlockPos cell : cells) {
                    server.sendParticles(ModParticles.STEAM_JET.get(), cell.getX() + 0.5, cell.getY() + 0.5,
                            cell.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                }
            }
        }
        player.swing(hand);
        return InteractionResultHolder.success(stack);
    }

    /**
     * Finds an inventory container holding blaze fuel. Partial-capable
     * containers drain exactly {@link #BLAZE_CONTAINER_MB}; whole-bucket
     * containers (all-or-nothing) drain their full contents.
     */
    @Nullable
    private static BlazeContainer findBlazeContainer(Player player) {
        for (int slot = 0; slot < 36; slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.isEmpty()) {
                continue;
            }
            IFluidHandler handler = candidate.getCapability(Capabilities.FluidHandler.ITEM);
            if (handler == null || handler.getTanks() == 0) {
                continue;
            }
            FluidStack held = handler.getFluidInTank(0);
            if (held.isEmpty() || held.getFluid() != ModFluids.GEOTHERMAL_FUEL.get()
                    || held.getAmount() < BLAZE_CONTAINER_MB) {
                continue;
            }
            FluidStack exact = handler.drain(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(), BLAZE_CONTAINER_MB),
                    IFluidHandler.FluidAction.SIMULATE);
            if (exact.getAmount() >= BLAZE_CONTAINER_MB) {
                return new BlazeContainer(slot, handler, BLAZE_CONTAINER_MB);
            }
            FluidStack whole = handler.drain(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(), held.getAmount()),
                    IFluidHandler.FluidAction.SIMULATE);
            if (whole.getAmount() >= held.getAmount()) {
                return new BlazeContainer(slot, handler, held.getAmount());
            }
        }
        return null;
    }

    private static void drainBlazeContainer(Player player, BlazeContainer blaze) {
        blaze.handler().drain(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(), blaze.drainAmount()),
                IFluidHandler.FluidAction.EXECUTE);
        if (blaze.handler() instanceof IFluidHandlerItem itemHandler) {
            player.getInventory().setItem(blaze.slot(), itemHandler.getContainer());
        }
    }
}
