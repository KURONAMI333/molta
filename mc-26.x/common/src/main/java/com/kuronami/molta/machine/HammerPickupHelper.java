package com.kuronami.molta.machine;

import com.mojang.logging.LogUtils;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.storage.TagValueOutput;
import org.slf4j.Logger;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.BlastDoorPartBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.block.SteamDigesterBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.GreatForgePressBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.block.HpBoilerPartBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.LargeBronzeTankBlock;
import com.kuronami.molta.registry.block.LargeBronzeVaultBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.block.MoltenSpoutBlock;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.PressureDrumBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.block.SafetyReliefValveBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.SlagDrainBlock;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
import com.kuronami.molta.registry.block.SteamPlacerBlock;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.block.SteamWhistleBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.block.WasteHeatBoilerBlock;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.sound.MoltaSoundCues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaItemInventory;

import javax.annotation.Nullable;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Sneak + right-click with the smithing hammer picks up an eligible machine
 * together with its block-entity contents (inventory, modules, fluids, etc.)
 * and turns it into a single item carrying {@code DataComponents.BLOCK_ENTITY_DATA}.
 * The item restores the block entity through vanilla's placement path.
 */
public final class HammerPickupHelper {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Master controller position whose onRemove content drop is currently suppressed. */
    private static final ThreadLocal<BlockPos> SUPPRESSED_DROP_POS = new ThreadLocal<>();

    /** Upper bound for serialized block-entity data carried by a picked-up item stack. */
    public static final int MAX_SERIALIZED_NBT_BYTES = 512 * 1024;

    private HammerPickupHelper() {
    }

    /** True while the pickup helper is removing {@code pos} and its onRemove must not drop contents. */
    public static boolean isSuppressingDrop(@Nullable BlockPos pos) {
        if (pos == null) {
            return false;
        }
        BlockPos suppressed = SUPPRESSED_DROP_POS.get();
        return suppressed != null && suppressed.equals(pos);
    }

    /**
     * Attempts a pickup for the clicked block. Returns {@link InteractionResult#PASS} when
     * the player is not sneaking or the target is not an eligible single machine, so the
     * caller can fall through to the hammer's normal wrench behaviour.
     */
    public static InteractionResult tryPickup(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = ctx.getLevel();
        BlockPos clickedPos = ctx.getClickedPos();
        if (!level.isLoaded(clickedPos)) {
            return InteractionResult.PASS;
        }
        BlockState clickedState = level.getBlockState(clickedPos);
        if (isExcludedBlock(clickedState.getBlock())) {
            return InteractionResult.PASS;
        }

        BlockPos masterPos = clickedPos;
        BlockState masterState = clickedState;
        if (clickedState.getBlock() instanceof MachinePartBlock) {
            masterPos = MachineFootprint.masterPos(clickedPos, clickedState);
            if (!level.isLoaded(masterPos)) {
                return InteractionResult.PASS;
            }
            masterState = level.getBlockState(masterPos);
        }
        if (!canPickup(level, masterPos, masterState)) {
            return InteractionResult.PASS;
        }
        if (!level.mayInteract(player, masterPos)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        if (!MoltaPlatform.get().canBreakBlock(serverLevel, player, masterPos, masterState)) {
            return InteractionResult.PASS;
        }

        BlockEntity be = level.getBlockEntity(masterPos);
        if (be == null || !isEligibleBlockEntity(be)) {
            return InteractionResult.PASS;
        }
        if (be instanceof PressureDrumBlockEntity drum) {
            drum.syncMirrorFromPool();
        }
        if (be instanceof com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity port
                && port.hasActiveDrone()) {
            // A drone is still flying: picking the port up would strand its cargo.
            return InteractionResult.FAIL;
        }
        if (be instanceof com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity dock) {
            dock.recallBot((ServerLevel) level);
        } else if (be instanceof com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity dock) {
            dock.recallBot((ServerLevel) level);
        }

        ItemStack drop = new ItemStack(masterState.getBlock());
        if (be instanceof MetalCrateBlockEntity crate) {
            if (!crate.isEmpty()) {
                crate.saveInto(drop, level.registryAccess());
            }
        } else {
            saveBlockEntityToItem(be, drop, level.registryAccess());
        }
        if (serializedBlockEntityDataBytes(drop) > MAX_SERIALIZED_NBT_BYTES) {
            return InteractionResult.FAIL;
        }

        BlockPos previous = SUPPRESSED_DROP_POS.get();
        SUPPRESSED_DROP_POS.set(masterPos.immutable());
        boolean removed;
        try {
            removed = level.removeBlock(masterPos, false);
        } finally {
            if (previous == null) {
                SUPPRESSED_DROP_POS.remove();
            } else {
                SUPPRESSED_DROP_POS.set(previous);
            }
        }
        if (!removed) {
            return InteractionResult.PASS;
        }
        clearBlockEntityContents(be);

        com.kuronami.molta.compat.MoltaCompat.placeItemBackInInventory(player, drop);
        MoltaSoundCues.playHammerStrike(level, masterPos, SoundSource.PLAYERS, 0.50F, 1.0F);
        MachineAtmosphere.burstHammerSpark(level, masterPos);
        return InteractionResult.FAIL;
    }

    private static void saveBlockEntityToItem(BlockEntity be, ItemStack stack,
            net.minecraft.core.HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(be.problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            be.saveCustomOnly(output);
            be.removeComponentsFromTag(output);
            BlockItem.setBlockEntityData(stack, be.getType(), output);
            stack.applyComponents(be.collectComponents());
        }
    }

    public static int serializedBlockEntityDataBytes(ItemStack stack) {
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) {
            return 0;
        }
        CompoundTag tag = data.copyTagWithoutId();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(bytes)) {
            NbtIo.write(tag, out);
            out.flush();
            return bytes.size();
        } catch (IOException failure) {
            return Integer.MAX_VALUE;
        }
    }

    /**
     * Empties the block entity's stored items after the block itself is gone so
     * a racing tick or menu cannot re-insert or duplicate the carried contents.
     */
    private static void clearBlockEntityContents(BlockEntity be) {
        if (be instanceof Clearable clearable) {
            clearable.clearContent();
            return;
        }
        if (be instanceof MetalCrateBlockEntity crate) {
            crate.clearContents();
        } else if (be instanceof LargeBronzeVaultBlockEntity vault) {
            clearInventory(vault.getInventory());
        } else if (be instanceof AbstractSteamProcessingBlockEntity machine) {
            clearInventory(machine.getInventory());
        } else if (be instanceof SteamBreakerBlockEntity breaker) {
            clearInventory(breaker.getInventory());
        } else if (be instanceof SteamPlacerBlockEntity placer) {
            clearInventory(placer.getInventory());
        } else if (be instanceof com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity dock) {
            clearInventory(dock.getInventory());
        } else if (be instanceof com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity dock) {
            clearInventory(dock.getInventory());
        } else if (be instanceof com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity port) {
            clearInventory(port.getInventory());
        }
    }

    private static void clearInventory(MoltaItemInventory inventory) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    private static boolean canPickup(Level level, BlockPos masterPos, BlockState masterState) {
        Block block = masterState.getBlock();
        if (isExcludedBlock(block) || !isEligibleBlock(block)) {
            return false;
        }
        if (block instanceof CastIronTankBlock && !isSingleStandaloneTank(level, masterPos)) {
            return false;
        }
        if (!level.isClientSide()) {
            BlockEntity be = level.getBlockEntity(masterPos);
            if (be == null || !isEligibleBlockEntity(be)) {
                return false;
            }
            if (be instanceof CastIronTankBlockEntity tank
                    && (!tank.isController() || tank.getWidth() != 1 || tank.getHeight() != 1
                            || !tank.getControllerPos().equals(masterPos))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSingleStandaloneTank(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CastIronTankBlockEntity tank
                && (!tank.isController() || tank.getWidth() != 1 || tank.getHeight() != 1
                        || !tank.getControllerPos().equals(pos))) {
            return false;
        }
        for (Direction dir : Direction.values()) {
            if (level.getBlockState(pos.relative(dir)).getBlock() instanceof CastIronTankBlock) {
                return false;
            }
        }
        return true;
    }

    private static boolean isEligibleBlock(Block block) {
        return block instanceof SteamCrusherBlock
                || block instanceof SteamFurnaceBlock
                || block instanceof SteamRollerBlock
                || block instanceof SteamSawBlock
                || block instanceof OreWasherBlock
                || block instanceof SteamPumpBlock
                || block instanceof CrucibleMelterBlock
                || block instanceof AlloyMixerBlock
                || block instanceof CastingStamperBlock
                || block instanceof DistillationAlembicBlock
                || block instanceof SteamDigesterBlock
                || block instanceof QuenchingBathBlock
                || block instanceof GreatForgePressBlock
                || block instanceof SubterraneanBoreBlock
                || block instanceof SteamBoilerBlock
                || block instanceof MagmaBoilerBlock
                || block instanceof WasteHeatBoilerBlock
                || block instanceof LargeBronzeTankBlock
                || block instanceof LargeBronzeVaultBlock
                || block instanceof PressureDrumBlock
                || block instanceof CastIronTankBlock
                || block instanceof MagmaCoreControllerBlock
                || block instanceof SteamChargingStandBlock
                || block instanceof SteamCrafterBlock
                || block instanceof SteamBreakerBlock
                || block instanceof SteamPlacerBlock
                || block instanceof MetalCrateBlock
                || block instanceof FluidBottlerBlock
                || block instanceof com.kuronami.molta.registry.block.SteamScavengerDockBlock
                || block instanceof com.kuronami.molta.registry.block.SteamHarvesterDockBlock
                || block instanceof com.kuronami.molta.registry.block.SteamDronePortBlock;
    }

    private static boolean isExcludedBlock(Block block) {
        return block instanceof AbstractPipeBlock
                || block instanceof SafetyReliefValveBlock
                || block instanceof CopperValveBlock
                || block instanceof PressureRegulatorBlock
                || block instanceof PressureGaugeBlock
                || block instanceof SteamWhistleBlock
                || block instanceof ItemFilterBlock
                || block instanceof FluidFilterBlock
                || block instanceof MoltenTroughBlock
                || block instanceof MoltenSpoutBlock
                || block instanceof HeavyBlastDoorBlock
                || block instanceof BlastDoorPartBlock
                || block instanceof HighPressureBoilerControllerBlock
                || block instanceof HpBoilerPartBlock
                || block instanceof SlagDrainBlock;
    }

    private static boolean isEligibleBlockEntity(BlockEntity be) {
        return be instanceof AbstractSteamProcessingBlockEntity
                || be instanceof SteamBoilerBlockEntity
                || be instanceof MagmaBoilerBlockEntity
                || be instanceof WasteHeatBoilerBlockEntity
                || be instanceof LargeBronzeTankBlockEntity
                || be instanceof LargeBronzeVaultBlockEntity
                || be instanceof PressureDrumBlockEntity
                || be instanceof CastIronTankBlockEntity
                || be instanceof MagmaCoreBlockEntity
                || be instanceof SteamChargingStandBlockEntity
                || be instanceof SteamBreakerBlockEntity
                || be instanceof SteamPlacerBlockEntity
                || be instanceof MetalCrateBlockEntity
                || be instanceof com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity
                || be instanceof com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity
                || be instanceof com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
    }
}
