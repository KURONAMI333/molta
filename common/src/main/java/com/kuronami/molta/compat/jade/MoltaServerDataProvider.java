package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPumpBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamWhistleBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity;
import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.logic.MoltenTroughLogic;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

public class MoltaServerDataProvider implements IServerDataProvider<BlockAccessor> {

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "server_data");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        Level level = accessor.getLevel();
        BlockPos pos = accessor.getPosition();
        BlockState state = accessor.getBlockState();
        if (level == null || pos == null || state == null) {
            return;
        }
        BlockEntity blockEntity = resolveController(level, pos, state);
        if (blockEntity instanceof SteamBoilerBlockEntity boiler) {
            tag.putString("kind", "boiler");
            tag.putInt("water", boiler.getWaterAmount());
            tag.putInt("water_capacity", SteamBoilerBlockEntity.WATER_CAPACITY_MB);
            tag.putInt("steam", boiler.getSteamAmount());
            tag.putInt("steam_capacity", SteamBoilerBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("bellows", boiler.getBellowsCount());
        } else if (blockEntity instanceof MagmaBoilerBlockEntity magma) {
            tag.putString("kind", "boiler");
            tag.putInt("water", magma.getWaterAmount());
            tag.putInt("water_capacity", MagmaBoilerBlockEntity.WATER_CAPACITY_MB);
            tag.putInt("steam", magma.getSteamAmount());
            tag.putInt("steam_capacity", MagmaBoilerBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("bellows", magma.getBellowsCount());
        } else if (blockEntity instanceof WasteHeatBoilerBlockEntity wasteHeat) {
            tag.putString("kind", "waste_heat");
            tag.putInt("water", wasteHeat.getWaterAmount());
            tag.putInt("water_capacity", WasteHeatBoilerBlockEntity.WATER_CAPACITY_MB);
            tag.putInt("steam", wasteHeat.getSteamAmount());
            tag.putInt("steam_capacity", WasteHeatBoilerBlockEntity.STEAM_CAPACITY_MB);
        } else if (blockEntity instanceof SteamChargingStandBlockEntity stand) {
            tag.putString("kind", "charging_stand");
            tag.putInt("steam", stand.getSteamAmount());
            tag.putInt("steam_capacity", SteamChargingStandBlockEntity.STEAM_CAPACITY_MB);
        } else if (blockEntity instanceof ItemFilterBlockEntity itemFilter) {
            tag.putString("kind", "filter");
            tag.putInt("mode", itemFilter.isWhitelist() ? 1 : 0);
        } else if (blockEntity instanceof FluidFilterBlockEntity fluidFilter) {
            tag.putString("kind", "filter");
            tag.putInt("mode", fluidFilter.isWhitelist() ? 1 : 0);
        } else if (blockEntity instanceof SteamCrusherBlockEntity crusher) {
            putProcessing(tag, "crusher", crusher);
        } else if (blockEntity instanceof SteamFurnaceBlockEntity furnace) {
            putProcessing(tag, "furnace", furnace);
        } else if (blockEntity instanceof SteamRollerBlockEntity roller) {
            putProcessing(tag, "roller", roller);
        } else if (blockEntity instanceof CrucibleMelterBlockEntity melter) {
            putProcessing(tag, "melter", melter);
            tag.putInt("molten", melter.getOutputAmount());
            tag.putInt("molten_capacity", melter.getOutputTank().getCapacity());
        } else if (blockEntity instanceof AlloyMixerBlockEntity mixer) {
            putProcessing(tag, "mixer", mixer);
            tag.putInt("input_a", mixer.getInputAAmount());
            tag.putInt("input_a_capacity", mixer.getInputA().getCapacity());
            tag.putInt("input_b", mixer.getInputBAmount());
            tag.putInt("input_b_capacity", mixer.getInputB().getCapacity());
            tag.putInt("molten", mixer.getOutputAmount());
            tag.putInt("molten_capacity", mixer.getOutputTank().getCapacity());
        } else if (blockEntity instanceof OreWasherBlockEntity washer) {
            putProcessing(tag, "washer", washer);
            tag.putInt("water", washer.getWaterAmount());
            tag.putInt("water_capacity", washer.getWaterTank().getCapacity());
        } else if (blockEntity instanceof SteamSawBlockEntity saw) {
            putProcessing(tag, "saw", saw);
        } else if (blockEntity instanceof SteamPumpBlockEntity pump) {
            tag.putString("kind", "pump");
            tag.putInt("steam", pump.getSteamAmount());
            tag.putInt("steam_capacity", AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("bellows", pump.getBellowsCount());
            tag.putInt("pumped", pump.getOutputAmount());
            tag.putInt("pumped_capacity", 8000);
            tag.putInt("lava", pump.isLavaStored() ? 1 : 0);
        } else if (blockEntity instanceof CastingStamperBlockEntity stamper) {
            putProcessing(tag, "stamper", stamper);
            tag.putInt("molten", stamper.getMoltenAmount());
            tag.putInt("molten_capacity", stamper.getMoltenTank().getCapacity());
        } else if (blockEntity instanceof HighPressureBoilerBlockEntity hp) {
            tag.putString("kind", "high_pressure_boiler");
            tag.putInt("water", hp.getWaterAmount());
            tag.putInt("water_capacity", HighPressureBoilerBlockEntity.WATER_CAPACITY_MB);
            tag.putInt("steam", hp.getSteamAmount());
            tag.putInt("steam_capacity", HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("mode", hp.isSuperheated() ? 1 : 0);
        } else if (blockEntity instanceof HighPressureBoilerVentBlockEntity vent) {
            var ctrl = vent.controller();
            tag.putString("kind", "high_pressure_boiler");
            tag.putInt("water", ctrl != null ? ctrl.getWaterAmount() : 0);
            tag.putInt("water_capacity", HighPressureBoilerBlockEntity.WATER_CAPACITY_MB);
            tag.putInt("steam", ctrl != null ? ctrl.getSteamAmount() : 0);
            tag.putInt("steam_capacity", HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("mode", ctrl != null && ctrl.isSuperheated() ? 1 : 0);
        } else if (blockEntity instanceof DistillationAlembicBlockEntity alembic) {
            putProcessing(tag, "distillation_alembic", alembic);
            tag.putInt("input", alembic.getInputFluidAmount());
            tag.putInt("input_capacity", DistillationAlembicBlockEntity.TANK_CAPACITY_MB);
            tag.putInt("output", alembic.getOutputAmount());
            tag.putInt("output_capacity", DistillationAlembicBlockEntity.TANK_CAPACITY_MB);
        } else if (blockEntity instanceof QuenchingBathBlockEntity bath) {
            putProcessing(tag, "quenching_bath", bath);
            tag.putInt("input", bath.getQuenchFluidAmount());
            tag.putInt("input_capacity", QuenchingBathBlockEntity.TANK_CAPACITY_MB);
            tag.putInt("output", 0);
            tag.putInt("output_capacity", QuenchingBathBlockEntity.TANK_CAPACITY_MB);
        } else if (blockEntity instanceof SubterraneanBoreBlockEntity bore) {
            putProcessing(tag, "subterranean_bore", bore);
            tag.putString("drill", bore.getDrillItemId());
            tag.putInt("bedrock_band", bore.getBedrockBandFlag());
        } else if (blockEntity instanceof CoolingJacketBlockEntity jacket) {
            tag.putString("kind", "cooling_jacket");
            tag.putInt("coolant", jacket.getCoolantAmount());
            tag.putInt("coolant_capacity", jacket.getCoolantTank().getCapacity());
        } else if (blockEntity instanceof MagmaCoreBlockEntity core) {
            putMagmaCore(tag, core);
        } else if (blockEntity instanceof LargeBronzeVaultBlockEntity vault) {
            tag.putString("kind", "large_bronze_vault");
            tag.putInt("used", vault.getUsedSlots());
            tag.putInt("total", LargeBronzeVaultBlockEntity.TOTAL_SLOTS);
        } else if (blockEntity instanceof LargeBronzeTankBlockEntity tank) {
            tag.putString("kind", "large_bronze_tank");
            tag.putInt("fluid", tank.getFluidAmount());
            tag.putInt("capacity", LargeBronzeTankBlockEntity.CAPACITY_MB);
        } else if (blockEntity instanceof GreatForgePressBlockEntity press) {
            putProcessing(tag, "forge_press", press);
        } else if (blockEntity instanceof SteamCrafterBlockEntity crafter) {
            putProcessing(tag, "steam_crafter", crafter);
        } else if (blockEntity instanceof FluidBottlerBlockEntity bottler) {
            putProcessing(tag, "fluid_bottler", bottler);
            putFluid(tag, bottler.getFluidTank().getFluidInTank(0), FluidBottlerBlockEntity.TANK_CAPACITY_MB);
        } else if (blockEntity instanceof AbstractSteamProcessingBlockEntity processing) {
            tag.putString("kind", "processing");
            tag.putInt("steam", processing.getSteamAmount());
            tag.putInt("steam_capacity", AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("bellows", processing.getBellowsCount());
            tag.putString("pressure_gate", processing.getLastPressureGate().name());
            tag.putFloat("required_min_bar", processing.getLastRequiredMinBar());
            tag.putFloat("required_max_bar", processing.getLastRequiredMaxBar());
            tag.putInt("progress_pct", 0);
        } else if (blockEntity instanceof AnchorCoreBlockEntity anchor) {
            tag.putString("kind", "anchor");
            tag.putInt("steam", anchor.getSteamAmount());
            tag.putInt("steam_capacity", AnchorCoreBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("chunks", anchor.getForcedChunkCount());
            tag.putInt("forcing", anchor.isForcingChunks() ? 1 : 0);
        } else if (blockEntity instanceof SubterraneanRelayBlockEntity relay) {
            tag.putString("kind", "relay");
            tag.putInt("steam", relay.getSteamAmount());
            tag.putInt("steam_capacity", SubterraneanRelayBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("linked", relay.isLinked() ? 1 : 0);
            tag.putString("relay_mode", relay.getRelayMode().name());
            tag.putInt("fluid", relay.getFluidBuffer().getFluidAmount());
            tag.putInt("fluid_capacity", SubterraneanRelayBlockEntity.BUFFER_CAPACITY_MB);
        } else if (blockEntity instanceof CastIronTankBlockEntity tank) {
            tag.putString("kind", "tank");
            tag.putInt("width", tank.getWidth());
            tag.putInt("height", tank.getHeight());
            tag.putInt("fluid", tank.getFluidAmountMb());
            tag.putInt("capacity", tank.getCapacityMb());
        } else if (blockEntity instanceof WaterIntakeBlockEntity intake) {
            tag.putString("kind", "intake");
            tag.putInt("fluid", intake.getFluidAmount());
            tag.putInt("capacity", WaterIntakeBlockEntity.CAPACITY_MB);
        } else if (blockEntity instanceof SteamWhistleBlockEntity whistle) {
            tag.putString("kind", "whistle");
            tag.putInt("mode", whistle.getMode().ordinal());
            tag.putInt("semitone", whistle.getSemitone());
            tag.putInt("cooldown", whistle.getCooldownTicks());
        } else if (blockEntity instanceof CopperPipeNozzleBlockEntity nozzle) {
            tag.putString("kind", "copper_pipe_nozzle");
            tag.putInt("mode", nozzle.getMode() == null ? -1 : nozzle.getMode().ordinal());
            tag.putInt("fluid", nozzle.getFluidAmount());
            tag.putInt("capacity", CopperPipeNozzleBlockEntity.CAPACITY_MB);
            tag.putInt("active", nozzle.isActive() ? 1 : 0);
        } else if (blockEntity instanceof PressureDrumBlockEntity drum) {
            tag.putString("kind", "pressure_drum");
            SteamSegment segment = drum.poolSegment();
            if (segment != null) {
                tag.putInt("steam", (int) Math.min(segment.amountMb(), Integer.MAX_VALUE));
                tag.putInt("steam_capacity", (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE));
            } else {
                tag.putInt("steam", drum.getSavedPoolShare().getAmount());
                tag.putInt("steam_capacity",
                        (int) com.kuronami.molta.logic.SteamPressureNetworkLogic.PRESSURE_DRUM_VOLUME_MB);
            }
        } else if (blockEntity instanceof PressureGaugeBlockEntity gauge) {
            tag.putString("kind", "pressure_gauge");
            tag.putDouble("pressure_bar", gauge.getPressureBar());
            tag.putInt("fill_pct", Math.round(gauge.getFillRatio() * 100.0F));
        } else if (blockEntity instanceof PressureRegulatorBlockEntity regulator) {
            tag.putString("kind", "pressure_regulator");
            tag.putDouble("target_bar", regulator.getTargetBar());
            tag.putDouble("current_bar", regulator.getCurrentBar());
        } else if (blockEntity instanceof HeavyBlastDoorBlockEntity door) {
            tag.putString("kind", "door");
            tag.putBoolean("open", door.isOpen());
            tag.putBoolean("auto", door.isAutoMode());
        } else if (blockEntity instanceof MoltenTroughBlockEntity trough) {
            tag.putString("kind", "molten_trough");
            putFluid(tag, trough.getTank().getFluid(), MoltenTroughLogic.TROUGH_CAPACITY_MB);
        } else if (blockEntity instanceof MoltenSpoutBlockEntity spout) {
            tag.putString("kind", "molten_spout");
            putFluid(tag, spout.getTank().getFluid(), MoltenTroughLogic.SPOUT_CAPACITY_MB);
        } else if (blockEntity instanceof SteamBreakerBlockEntity breaker) {
            tag.putString("kind", "steam_breaker");
            tag.putInt("steam", breaker.getSteamTank().getFluidAmount());
            tag.putInt("steam_capacity", SteamBreakerBlockEntity.CAPACITY_MB);
        } else if (blockEntity instanceof SteamPlacerBlockEntity placer) {
            tag.putString("kind", "steam_placer");
            tag.putInt("steam", placer.getSteamTank().getFluidAmount());
            tag.putInt("steam_capacity", SteamPlacerBlockEntity.CAPACITY_MB);
        } else if (blockEntity instanceof com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity dock) {
            tag.putString("kind", "steam_dock");
            tag.putInt("steam", dock.getSteamAmount());
            tag.putInt("steam_capacity", com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity.CAPACITY_MB);
        } else if (blockEntity instanceof com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity dock) {
            tag.putString("kind", "steam_harvester_dock");
            tag.putInt("steam", dock.getSteamAmount());
            tag.putInt("steam_capacity", com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity.CAPACITY_MB);
        } else if (blockEntity instanceof com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity port) {
            tag.putString("kind", "steam_drone_port");
            tag.putInt("steam", port.getSteamAmount());
            tag.putInt("steam_capacity", com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity.STEAM_CAPACITY_MB);
            tag.putInt("cargo", port.getCargoFluidAmount());
            tag.putInt("cargo_capacity", com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity.CARGO_CAPACITY_MB);
            tag.putInt("linked", port.getTargetPos() != null ? 1 : 0);
        }
    }

    private static void putFluid(CompoundTag tag, MoltaFluidStack fluid, int capacity) {
        tag.putString("fluid_id", fluid.isEmpty() ? ""
                : BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString());
        tag.putInt("fluid", fluid.getAmount());
        tag.putInt("fluid_capacity", capacity);
    }

    private static void putMagmaCore(CompoundTag tag, MagmaCoreBlockEntity core) {
        tag.putString("kind", "magma_core");
        tag.putInt("state", core != null ? core.stateCode() : MagmaCoreBlockEntity.STATE_INVALID);
        tag.putInt("water", core != null ? core.getWaterAmount() : 0);
        tag.putInt("water_capacity", MagmaCoreBlockEntity.WATER_CAPACITY_MB);
        tag.putInt("blaze", core != null ? core.getFuelAmount() : 0);
        tag.putInt("blaze_capacity", MagmaCoreBlockEntity.FUEL_CAPACITY_MB);
        tag.putInt("coolant", core != null ? core.getCoolantAmount() : 0);
        tag.putInt("coolant_capacity", MagmaCoreBlockEntity.COOLANT_CAPACITY_MB);
        tag.putInt("output", core != null ? core.getOutputAmount() : 0);
        tag.putInt("output_capacity", MagmaCoreBlockEntity.OUTPUT_CAPACITY_MB);
        tag.putInt("scram", core != null ? core.getScramCooldownTicks() : 0);
        tag.putInt("temperature", core != null ? core.getMaxTempK() : 300);
        tag.putInt("progress_pct", core != null && core.getForgeDuration() > 0
                ? Math.round(100.0F * core.getForgeProgress() / core.getForgeDuration()) : 0);
    }

    private static void putProcessing(CompoundTag tag, String kind,
            AbstractSteamProcessingBlockEntity processing) {
        tag.putString("kind", kind);
        SteamSegment segment = processing.adjacentPoolSegment();
        if (segment != null) {
            tag.putInt("steam", (int) Math.min(segment.amountMb(), Integer.MAX_VALUE));
            tag.putInt("steam_capacity", (int) Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE));
        } else {
            tag.putInt("steam", processing.getSteamAmount());
            tag.putInt("steam_capacity", AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
        }
        tag.putInt("bellows", processing.getBellowsCount());
        tag.putDouble("pressure_bar", processing.displayPressureBar());
        tag.putDouble("pressure_multiplier", processing.displayPressureMultiplier());
        tag.putString("pressure_gate", processing.getLastPressureGate().name());
        tag.putFloat("required_min_bar", processing.getLastRequiredMinBar());
        tag.putFloat("required_max_bar", processing.getLastRequiredMaxBar());
        int progress = 0;
        int effectiveTicks = 0;
        if (processing instanceof SteamCrafterBlockEntity crafter) {
            progress = crafter.getProgress();
            effectiveTicks = crafter.getEffectiveTicks();
        } else if (processing instanceof FluidBottlerBlockEntity bottler) {
            progress = bottler.getProgress();
            effectiveTicks = bottler.getEffectiveTicks();
        } else if (processing instanceof GreatForgePressBlockEntity press) {
            progress = press.getProgress();
            effectiveTicks = press.getEffectiveTicks();
        } else if (processing instanceof SteamCrusherBlockEntity crusher) {
            progress = crusher.getProgress();
            effectiveTicks = crusher.getEffectiveTicks();
        } else if (processing instanceof SteamFurnaceBlockEntity furnace) {
            progress = furnace.getProgress();
            effectiveTicks = furnace.getEffectiveTicks();
        } else if (processing instanceof SteamRollerBlockEntity roller) {
            progress = roller.getProgress();
            effectiveTicks = roller.getEffectiveTicks();
        } else if (processing instanceof CrucibleMelterBlockEntity melter) {
            progress = melter.getProgress();
            effectiveTicks = melter.getEffectiveTicks();
        } else if (processing instanceof AlloyMixerBlockEntity mixer) {
            progress = mixer.getProgress();
            effectiveTicks = mixer.getEffectiveTicks();
        } else if (processing instanceof CastingStamperBlockEntity stamper) {
            progress = stamper.getProgress();
            effectiveTicks = stamper.getEffectiveTicks();
        } else if (processing instanceof OreWasherBlockEntity washer) {
            progress = washer.getProgress();
            effectiveTicks = washer.getEffectiveTicks();
        } else if (processing instanceof SteamSawBlockEntity saw) {
            progress = saw.getProgress();
            effectiveTicks = saw.getEffectiveTicks();
        } else if (processing instanceof DistillationAlembicBlockEntity alembic) {
            progress = alembic.getProgress();
            effectiveTicks = alembic.getEffectiveTicks();
        } else if (processing instanceof QuenchingBathBlockEntity bath) {
            progress = bath.getProgress();
            effectiveTicks = bath.getEffectiveTicks();
        } else if (processing instanceof SubterraneanBoreBlockEntity bore) {
            progress = bore.getProgress();
            effectiveTicks = bore.getEffectiveTicks();
        }
        tag.putInt("progress_pct", effectiveTicks > 0
                ? Math.round(100.0F * progress / effectiveTicks) : 0);
    }

    private static BlockEntity resolveController(Level level, BlockPos pos, BlockState state) {
        if (state.is(ModBlocks.MACHINE_PART.get()) || state.is(ModBlocks.BLAST_DOOR_PART.get())) {
            BlockPos master = MachineFootprint.masterPos(pos, state);
            return level.getBlockEntity(master);
        }
        return level.getBlockEntity(pos);
    }
}
