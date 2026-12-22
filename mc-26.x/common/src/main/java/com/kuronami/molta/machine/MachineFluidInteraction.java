package com.kuronami.molta.machine;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.MoltaFluids;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;

import javax.annotation.Nullable;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Shared right-click fluid handling for Molta machines: a held fluid
 * container (bucket, tank, ...) transfers with the clicked machine the
 * same way it does with a cast iron tank. Non-fluid stacks (hammer,
 * items) are refused immediately so {@code useWithoutItem} GUI opening
 * and hammer rotation stay untouched.
 */
public final class MachineFluidInteraction {

    private MachineFluidInteraction() {
    }

    /**
     * @return true when the held fluid container was handled by the target
     *         machine (or, on the client, would be handled there).
     */
    public static boolean tryInteract(ItemStack stack, Level level, BlockPos pos, Player player,
            InteractionHand hand, @Nullable Direction face) {
        if (stack == null || stack.isEmpty() || level == null || pos == null || player == null || hand == null) {
            return false;
        }
        if (!MoltaTransfer.get().hasFluidHandler(stack.copyWithCount(1))) {
            return false;
        }
        BlockPos targetPos = resolveMaster(level, pos);
        if (level.isClientSide()) {
            return hasTargetHandler(level, targetPos, face);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }

        MoltaFluidStack heldFluid = MoltaTransfer.get().getFluidContained(stack);
        BlockEntity be = level.getBlockEntity(targetPos);
        MoltaFluidHandler machineHandler = be instanceof IMoltaMachine machine
                ? machine.externalFluidHandler() : null;
        MoltaFluidStack beforeFluid = firstFluid(level, targetPos, face, machineHandler);

        boolean success = MoltaTransfer.get().interactWithFluidHandler(player, hand, level, targetPos, face);
        if (!success && machineHandler != null) {
            success = MoltaTransfer.get().interactWithFluidHandler(player, hand, machineHandler);
        }
        if (!success) {
            return false;
        }

        MoltaFluidStack movedFluid = !heldFluid.isEmpty() ? heldFluid : beforeFluid;
        if (be != null) {
            be.setChanged();
            if (be instanceof CastingStamperBlockEntity || be instanceof CrucibleMelterBlockEntity
                    || be instanceof QuenchingBathBlockEntity || be instanceof AlloyMixerBlockEntity
                    || be instanceof OreWasherBlockEntity) {
                serverLevel.sendBlockUpdated(targetPos, be.getBlockState(), be.getBlockState(), 3);
            }
        }
        spawnFeedback(serverLevel, targetPos, movedFluid);
        return true;
    }

    /** Resolves a proxy part cell to its controller position. */
    private static BlockPos resolveMaster(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return pos;
        }
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachinePartBlock) {
            BlockPos master = MachineFootprint.masterPos(pos, state);
            return level.isLoaded(master) ? master : pos;
        }
        return pos;
    }

    private static boolean hasTargetHandler(Level level, BlockPos targetPos, @Nullable Direction face) {
        if (MoltaTransfer.get().findBlockFluid(level, targetPos, face) != null) {
            return true;
        }
        BlockEntity be = level.getBlockEntity(targetPos);
        return be instanceof IMoltaMachine machine && machine.externalFluidHandler() != null;
    }

    private static MoltaFluidStack firstFluid(Level level, BlockPos targetPos, @Nullable Direction face,
            @Nullable MoltaFluidHandler machineHandler) {
        MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, targetPos, face);
        if (handler == null) {
            handler = machineHandler;
        }
        if (handler == null) {
            return MoltaFluidStack.EMPTY;
        }
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            MoltaFluidStack fluid = handler.getFluidInTank(tank);
            if (!fluid.isEmpty()) {
                return fluid.copy();
            }
        }
        return MoltaFluidStack.EMPTY;
    }

    private static void spawnFeedback(ServerLevel level, BlockPos pos, @Nullable MoltaFluidStack moved) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.85;
        double z = pos.getZ() + 0.5;
        Fluid fluid = moved == null || moved.isEmpty() ? null : moved.getFluid();
        Identifier fluidId = fluid == null ? null : BuiltInRegistries.FLUID.getKey(fluid);
        boolean lavaLike = fluid != null && MoltaFluids.isLava(fluid);
        boolean molten = fluidId != null && fluidId.getPath().startsWith("molten_");
        if (lavaLike || molten) {
            level.sendParticles(ParticleTypes.LAVA, x, y, z, 3, 0.25, 0.15, 0.25, 0.05);
            if (molten) {
                MoltaSoundCues.playMoltenPour(level, pos, SoundSource.BLOCKS, 0.55F, 1.0F);
            }
        } else {
            level.sendParticles(ParticleTypes.SPLASH, x, y, z, 4, 0.25, 0.15, 0.25, 0.08);
        }
    }
}
