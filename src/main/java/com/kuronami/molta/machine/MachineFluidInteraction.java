package com.kuronami.molta.machine;

import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.MetalCrystalGrowerBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.Nullable;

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
        if (FluidUtil.getFluidHandler(stack.copyWithCount(1)).isEmpty()) {
            return false;
        }
        BlockPos targetPos = resolveMaster(level, pos);
        if (level.isClientSide()) {
            return hasTargetHandler(level, targetPos, face);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }

        FluidStack heldFluid = FluidUtil.getFluidContained(stack).orElse(FluidStack.EMPTY);
        BlockEntity be = level.getBlockEntity(targetPos);
        IFluidHandler machineHandler = be instanceof IMoltaMachine machine
                ? machine.externalFluidHandler() : null;
        FluidStack beforeFluid = firstFluid(level, targetPos, face, machineHandler);

        boolean success = FluidUtil.interactWithFluidHandler(player, hand, level, targetPos, face);
        if (!success && machineHandler != null) {
            success = FluidUtil.interactWithFluidHandler(player, hand, machineHandler);
        }
        if (!success) {
            return false;
        }

        FluidStack movedFluid = !heldFluid.isEmpty() ? heldFluid : beforeFluid;
        if (be != null) {
            be.setChanged();
            if (be instanceof CastingStamperBlockEntity || be instanceof CrucibleMelterBlockEntity
                    || be instanceof QuenchingBathBlockEntity || be instanceof AlloyMixerBlockEntity
                    || be instanceof OreWasherBlockEntity || be instanceof MetalCrystalGrowerBlockEntity) {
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
        if (level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, face) != null) {
            return true;
        }
        BlockEntity be = level.getBlockEntity(targetPos);
        return be instanceof IMoltaMachine machine && machine.externalFluidHandler() != null;
    }

    private static FluidStack firstFluid(Level level, BlockPos targetPos, @Nullable Direction face,
            @Nullable IFluidHandler machineHandler) {
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, face);
        if (handler == null) {
            handler = machineHandler;
        }
        if (handler == null) {
            return FluidStack.EMPTY;
        }
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack fluid = handler.getFluidInTank(tank);
            if (!fluid.isEmpty()) {
                return fluid.copy();
            }
        }
        return FluidStack.EMPTY;
    }

    private static void spawnFeedback(ServerLevel level, BlockPos pos, @Nullable FluidStack moved) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.85;
        double z = pos.getZ() + 0.5;
        Fluid fluid = moved == null || moved.isEmpty() ? null : moved.getFluid();
        ResourceLocation fluidId = fluid == null ? null : BuiltInRegistries.FLUID.getKey(fluid);
        boolean lavaLike = fluid != null && (fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA);
        boolean molten = fluidId != null && fluidId.getPath().startsWith("molten_");
        if (lavaLike || molten) {
            level.sendParticles(ParticleTypes.LAVA, x, y, z, 3, 0.25, 0.15, 0.25, 0.05);
            if (molten) {
                level.playSound(null, pos, ModSounds.MOLTEN_POUR.get(), SoundSource.BLOCKS, 0.55F, 1.0F);
            }
        } else {
            level.sendParticles(ParticleTypes.SPLASH, x, y, z, 4, 0.25, 0.15, 0.25, 0.08);
        }
    }
}
