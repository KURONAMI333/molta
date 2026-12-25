package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.BronzeFluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.BronzeItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CinderGoldFluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.MachinePartBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.kuronami.molta.registry.blockentity.SidePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SlagDrainBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPumpBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamWhistleBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final MoltaRegistry<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<BlockEntityType<WaterIntakeBlockEntity>> WATER_INTAKE =
            BLOCK_ENTITY_TYPES.register("water_intake", () -> MoltaPlatform.get()
                    .createBlockEntityType(WaterIntakeBlockEntity::new, ModBlocks.WATER_INTAKE.get()));
    public static final MoltaReg<BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE =
            BLOCK_ENTITY_TYPES.register("cast_iron_fluid_pipe", () -> MoltaPlatform.get()
                    .createBlockEntityType(FluidPipeBlockEntity::new, ModBlocks.CAST_IRON_FLUID_PIPE.get()));
    public static final MoltaReg<BlockEntityType<ItemPipeBlockEntity>> ITEM_PIPE =
            BLOCK_ENTITY_TYPES.register("cast_iron_item_pipe", () -> MoltaPlatform.get()
                    .createBlockEntityType(ItemPipeBlockEntity::new, ModBlocks.CAST_IRON_ITEM_PIPE.get()));
    public static final MoltaReg<BlockEntityType<CopperValveBlockEntity>> COPPER_VALVE =
            BLOCK_ENTITY_TYPES.register("copper_valve", () -> MoltaPlatform.get()
                    .createBlockEntityType(CopperValveBlockEntity::new, ModBlocks.COPPER_VALVE.get()));
    public static final MoltaReg<BlockEntityType<PressureGaugeBlockEntity>> PRESSURE_GAUGE =
            BLOCK_ENTITY_TYPES.register("pressure_gauge", () -> MoltaPlatform.get()
                    .createBlockEntityType(PressureGaugeBlockEntity::new, ModBlocks.PRESSURE_GAUGE.get()));
    public static final MoltaReg<BlockEntityType<PressureRegulatorBlockEntity>> PRESSURE_REGULATOR =
            BLOCK_ENTITY_TYPES.register("pressure_regulator", () -> MoltaPlatform.get()
                    .createBlockEntityType(PressureRegulatorBlockEntity::new, ModBlocks.PRESSURE_REGULATOR.get()));
    public static final MoltaReg<BlockEntityType<CastIronTankBlockEntity>> CAST_IRON_TANK =
            BLOCK_ENTITY_TYPES.register("cast_iron_tank", () -> MoltaPlatform.get()
                    .createBlockEntityType(CastIronTankBlockEntity::new, ModBlocks.CAST_IRON_TANK.get()));
    public static final MoltaReg<BlockEntityType<SteamBoilerBlockEntity>> STEAM_BOILER =
            BLOCK_ENTITY_TYPES.register("steam_boiler", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamBoilerBlockEntity::new, ModBlocks.STEAM_BOILER.get()));
    public static final MoltaReg<BlockEntityType<SteamCrusherBlockEntity>> STEAM_CRUSHER =
            BLOCK_ENTITY_TYPES.register("steam_crusher", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamCrusherBlockEntity::new, ModBlocks.STEAM_CRUSHER.get()));
    public static final MoltaReg<BlockEntityType<SteamFurnaceBlockEntity>> STEAM_FURNACE =
            BLOCK_ENTITY_TYPES.register("steam_furnace", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamFurnaceBlockEntity::new, ModBlocks.STEAM_FURNACE.get()));
    public static final MoltaReg<BlockEntityType<SteamRollerBlockEntity>> STEAM_ROLLER =
            BLOCK_ENTITY_TYPES.register("steam_roller", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamRollerBlockEntity::new, ModBlocks.STEAM_ROLLER.get()));
    public static final MoltaReg<BlockEntityType<OreWasherBlockEntity>> ORE_WASHER =
            BLOCK_ENTITY_TYPES.register("ore_washer", () -> MoltaPlatform.get()
                    .createBlockEntityType(OreWasherBlockEntity::new, ModBlocks.ORE_WASHER.get()));
    public static final MoltaReg<BlockEntityType<SteamSawBlockEntity>> STEAM_SAW =
            BLOCK_ENTITY_TYPES.register("steam_saw", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamSawBlockEntity::new, ModBlocks.STEAM_SAW.get()));
    public static final MoltaReg<BlockEntityType<SteamPumpBlockEntity>> STEAM_PUMP =
            BLOCK_ENTITY_TYPES.register("steam_pump", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamPumpBlockEntity::new, ModBlocks.STEAM_PUMP.get()));
    public static final MoltaReg<BlockEntityType<HeavyBlastDoorBlockEntity>> HEAVY_BLAST_DOOR =
            BLOCK_ENTITY_TYPES.register("heavy_blast_door", () -> MoltaPlatform.get()
                    .createBlockEntityType(HeavyBlastDoorBlockEntity::new, ModBlocks.HEAVY_BLAST_DOOR.get()));
    public static final MoltaReg<BlockEntityType<CopperBellowsBlockEntity>> COPPER_BELLOWS =
            BLOCK_ENTITY_TYPES.register("copper_bellows", () -> MoltaPlatform.get()
                    .createBlockEntityType(CopperBellowsBlockEntity::new, ModBlocks.COPPER_BELLOWS.get()));
    public static final MoltaReg<BlockEntityType<CrucibleMelterBlockEntity>> CRUCIBLE_MELTER =
            BLOCK_ENTITY_TYPES.register("crucible_melter", () -> MoltaPlatform.get()
                    .createBlockEntityType(CrucibleMelterBlockEntity::new, ModBlocks.CRUCIBLE_MELTER.get()));
    public static final MoltaReg<BlockEntityType<AlloyMixerBlockEntity>> ALLOY_MIXER =
            BLOCK_ENTITY_TYPES.register("alloy_mixer", () -> MoltaPlatform.get()
                    .createBlockEntityType(AlloyMixerBlockEntity::new, ModBlocks.ALLOY_MIXER.get()));
    public static final MoltaReg<BlockEntityType<CastingStamperBlockEntity>> CASTING_STAMPER =
            BLOCK_ENTITY_TYPES.register("casting_stamper", () -> MoltaPlatform.get()
                    .createBlockEntityType(CastingStamperBlockEntity::new, ModBlocks.CASTING_STAMPER.get()));
    public static final MoltaReg<BlockEntityType<MoltenTroughBlockEntity>> MOLTEN_TROUGH =
            BLOCK_ENTITY_TYPES.register("molten_trough", () -> MoltaPlatform.get()
                    .createBlockEntityType(MoltenTroughBlockEntity::new, ModBlocks.MOLTEN_TROUGH.get()));
    public static final MoltaReg<BlockEntityType<MoltenSpoutBlockEntity>> MOLTEN_SPOUT =
            BLOCK_ENTITY_TYPES.register("molten_spout", () -> MoltaPlatform.get()
                    .createBlockEntityType(MoltenSpoutBlockEntity::new, ModBlocks.MOLTEN_SPOUT.get()));

    public static final MoltaReg<BlockEntityType<MagmaBoilerBlockEntity>> MAGMA_BOILER =
            BLOCK_ENTITY_TYPES.register("magma_boiler", () -> MoltaPlatform.get()
                    .createBlockEntityType(MagmaBoilerBlockEntity::new, ModBlocks.MAGMA_BOILER.get()));
    public static final MoltaReg<BlockEntityType<WasteHeatBoilerBlockEntity>> WASTE_HEAT_BOILER =
            BLOCK_ENTITY_TYPES.register("waste_heat_boiler", () -> MoltaPlatform.get()
                    .createBlockEntityType(WasteHeatBoilerBlockEntity::new, ModBlocks.WASTE_HEAT_BOILER.get()));
    public static final MoltaReg<BlockEntityType<SidePortBlockEntity>> SIDE_PORT =
            BLOCK_ENTITY_TYPES.register("side_port", () -> MoltaPlatform.get()
                    .createBlockEntityType(SidePortBlockEntity::new, ModBlocks.SIDE_PORT.get()));
    public static final MoltaReg<BlockEntityType<BronzeFluidPipeBlockEntity>> BRONZE_FLUID_PIPE =
            BLOCK_ENTITY_TYPES.register("bronze_fluid_pipe", () -> MoltaPlatform.get()
                    .createBlockEntityType(BronzeFluidPipeBlockEntity::new, ModBlocks.BRONZE_FLUID_PIPE.get()));
    public static final MoltaReg<BlockEntityType<BronzeItemPipeBlockEntity>> BRONZE_ITEM_PIPE =
            BLOCK_ENTITY_TYPES.register("bronze_item_pipe", () -> MoltaPlatform.get()
                    .createBlockEntityType(BronzeItemPipeBlockEntity::new, ModBlocks.BRONZE_ITEM_PIPE.get()));
    public static final MoltaReg<BlockEntityType<ItemFilterBlockEntity>> ITEM_FILTER =
            BLOCK_ENTITY_TYPES.register("item_filter", () -> MoltaPlatform.get()
                    .createBlockEntityType(ItemFilterBlockEntity::new, ModBlocks.ITEM_FILTER.get()));
    public static final MoltaReg<BlockEntityType<FluidFilterBlockEntity>> FLUID_FILTER =
            BLOCK_ENTITY_TYPES.register("fluid_filter", () -> MoltaPlatform.get()
                    .createBlockEntityType(FluidFilterBlockEntity::new, ModBlocks.FLUID_FILTER.get()));
    public static final MoltaReg<BlockEntityType<SteamChargingStandBlockEntity>> STEAM_CHARGING_STAND =
            BLOCK_ENTITY_TYPES.register("steam_charging_stand", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamChargingStandBlockEntity::new, ModBlocks.STEAM_CHARGING_STAND.get()));
    public static final MoltaReg<BlockEntityType<SteamWhistleBlockEntity>> STEAM_WHISTLE =
            BLOCK_ENTITY_TYPES.register("steam_whistle", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamWhistleBlockEntity::new, ModBlocks.STEAM_WHISTLE.get()));
    public static final MoltaReg<BlockEntityType<HighPressureBoilerBlockEntity>> HIGH_PRESSURE_BOILER_CONTROLLER =
            BLOCK_ENTITY_TYPES.register("high_pressure_boiler_controller", () -> MoltaPlatform.get()
                    .createBlockEntityType(HighPressureBoilerBlockEntity::new,
                            ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get()));
    public static final MoltaReg<BlockEntityType<HighPressureBoilerVentBlockEntity>> HIGH_PRESSURE_BOILER_VENT =
            BLOCK_ENTITY_TYPES.register("high_pressure_boiler_vent", () -> MoltaPlatform.get()
                    .createBlockEntityType(HighPressureBoilerVentBlockEntity::new,
                            ModBlocks.HIGH_PRESSURE_BOILER_VENT.get()));
    public static final MoltaReg<BlockEntityType<HpBoilerPartBlockEntity>> HP_BOILER_PART =
            BLOCK_ENTITY_TYPES.register("hp_boiler_part", () -> MoltaPlatform.get()
                    .createBlockEntityType(HpBoilerPartBlockEntity::new, ModBlocks.HP_BOILER_PART.get()));
    public static final MoltaReg<BlockEntityType<MachinePartBlockEntity>> MACHINE_PART =
            BLOCK_ENTITY_TYPES.register("machine_part", () -> MoltaPlatform.get()
                    .createBlockEntityType(MachinePartBlockEntity::new, ModBlocks.MACHINE_PART.get()));
    public static final MoltaReg<BlockEntityType<DistillationAlembicBlockEntity>> DISTILLATION_ALEMBIC =
            BLOCK_ENTITY_TYPES.register("distillation_alembic", () -> MoltaPlatform.get()
                    .createBlockEntityType(DistillationAlembicBlockEntity::new, ModBlocks.DISTILLATION_ALEMBIC.get()));
    public static final MoltaReg<BlockEntityType<SteamDigesterBlockEntity>> STEAM_DIGESTER =
            BLOCK_ENTITY_TYPES.register("steam_digester", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamDigesterBlockEntity::new, ModBlocks.STEAM_DIGESTER.get()));
    public static final MoltaReg<BlockEntityType<QuenchingBathBlockEntity>> QUENCHING_BATH =
            BLOCK_ENTITY_TYPES.register("quenching_bath", () -> MoltaPlatform.get()
                    .createBlockEntityType(QuenchingBathBlockEntity::new, ModBlocks.QUENCHING_BATH.get()));
    public static final MoltaReg<BlockEntityType<CoolingJacketBlockEntity>> COOLING_JACKET =
            BLOCK_ENTITY_TYPES.register("cooling_jacket", () -> MoltaPlatform.get()
                    .createBlockEntityType(CoolingJacketBlockEntity::new, ModBlocks.COOLING_JACKET.get()));
    public static final MoltaReg<BlockEntityType<SubterraneanBoreBlockEntity>> SUBTERRANEAN_BORE =
            BLOCK_ENTITY_TYPES.register("subterranean_bore", () -> MoltaPlatform.get()
                    .createBlockEntityType(SubterraneanBoreBlockEntity::new, ModBlocks.SUBTERRANEAN_BORE.get()));
    public static final MoltaReg<BlockEntityType<LargeBronzeVaultBlockEntity>> LARGE_BRONZE_VAULT =
            BLOCK_ENTITY_TYPES.register("large_bronze_vault", () -> MoltaPlatform.get()
                    .createBlockEntityType(LargeBronzeVaultBlockEntity::new, ModBlocks.LARGE_BRONZE_VAULT.get()));
    public static final MoltaReg<BlockEntityType<LargeBronzeTankBlockEntity>> LARGE_BRONZE_TANK =
            BLOCK_ENTITY_TYPES.register("large_bronze_tank", () -> MoltaPlatform.get()
                    .createBlockEntityType(LargeBronzeTankBlockEntity::new, ModBlocks.LARGE_BRONZE_TANK.get()));
    public static final MoltaReg<BlockEntityType<CinderGoldFluidPipeBlockEntity>> CINDER_GOLD_FLUID_PIPE =
            BLOCK_ENTITY_TYPES.register("cinder_gold_fluid_pipe", () -> MoltaPlatform.get()
                    .createBlockEntityType(CinderGoldFluidPipeBlockEntity::new, ModBlocks.CINDER_GOLD_FLUID_PIPE.get()));
    public static final MoltaReg<BlockEntityType<CopperPipeNozzleBlockEntity>> COPPER_PIPE_NOZZLE =
            BLOCK_ENTITY_TYPES.register("copper_pipe_nozzle", () -> MoltaPlatform.get()
                    .createBlockEntityType(CopperPipeNozzleBlockEntity::new, ModBlocks.COPPER_PIPE_NOZZLE.get()));
    public static final MoltaReg<BlockEntityType<MagmaCoreBlockEntity>> MAGMA_CORE_CONTROLLER =
            BLOCK_ENTITY_TYPES.register("magma_core_controller", () -> MoltaPlatform.get()
                    .createBlockEntityType(MagmaCoreBlockEntity::new, ModBlocks.MAGMA_CORE_CONTROLLER.get()));
    public static final MoltaReg<BlockEntityType<AnchorCoreBlockEntity>> ANCHOR_CORE =
            BLOCK_ENTITY_TYPES.register("anchor_core", () -> MoltaPlatform.get()
                    .createBlockEntityType(AnchorCoreBlockEntity::new, ModBlocks.ANCHOR_CORE.get()));
    public static final MoltaReg<BlockEntityType<SubterraneanRelayBlockEntity>> SUBTERRANEAN_RELAY =
            BLOCK_ENTITY_TYPES.register("subterranean_relay", () -> MoltaPlatform.get()
                    .createBlockEntityType(SubterraneanRelayBlockEntity::new, ModBlocks.SUBTERRANEAN_RELAY.get()));
    public static final MoltaReg<BlockEntityType<GreatForgePressBlockEntity>> GREAT_FORGE_PRESS =
            BLOCK_ENTITY_TYPES.register("great_forge_press", () -> MoltaPlatform.get()
                    .createBlockEntityType(GreatForgePressBlockEntity::new, ModBlocks.GREAT_FORGE_PRESS.get()));
    public static final MoltaReg<BlockEntityType<PressureDrumBlockEntity>> PRESSURE_DRUM =
            BLOCK_ENTITY_TYPES.register("pressure_drum", () -> MoltaPlatform.get()
                    .createBlockEntityType(PressureDrumBlockEntity::new, ModBlocks.PRESSURE_DRUM.get()));
    public static final MoltaReg<BlockEntityType<SafetyReliefValveBlockEntity>> SAFETY_RELIEF_VALVE =
            BLOCK_ENTITY_TYPES.register("safety_relief_valve", () -> MoltaPlatform.get()
                    .createBlockEntityType(SafetyReliefValveBlockEntity::new, ModBlocks.SAFETY_RELIEF_VALVE.get()));
    public static final MoltaReg<BlockEntityType<SteamCrafterBlockEntity>> STEAM_CRAFTER =
            BLOCK_ENTITY_TYPES.register("steam_crafter", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamCrafterBlockEntity::new, ModBlocks.STEAM_CRAFTER.get()));
    public static final MoltaReg<BlockEntityType<SteamBreakerBlockEntity>> STEAM_BREAKER =
            BLOCK_ENTITY_TYPES.register("steam_breaker", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamBreakerBlockEntity::new, ModBlocks.STEAM_BREAKER.get()));
    public static final MoltaReg<BlockEntityType<SteamPlacerBlockEntity>> STEAM_PLACER =
            BLOCK_ENTITY_TYPES.register("steam_placer", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamPlacerBlockEntity::new, ModBlocks.STEAM_PLACER.get()));
    public static final MoltaReg<BlockEntityType<FluidBottlerBlockEntity>> FLUID_BOTTLER =
            BLOCK_ENTITY_TYPES.register("fluid_bottler", () -> MoltaPlatform.get()
                    .createBlockEntityType(FluidBottlerBlockEntity::new, ModBlocks.FLUID_BOTTLER.get()));
    public static final MoltaReg<BlockEntityType<SlagDrainBlockEntity>> SLAG_DRAIN =
            BLOCK_ENTITY_TYPES.register("slag_drain", () -> MoltaPlatform.get()
                    .createBlockEntityType(SlagDrainBlockEntity::new, ModBlocks.SLAG_DRAIN.get()));
    public static final MoltaReg<BlockEntityType<SteamScavengerDockBlockEntity>> STEAM_SCAVENGER_DOCK =
            BLOCK_ENTITY_TYPES.register("steam_scavenger_dock", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamScavengerDockBlockEntity::new, ModBlocks.STEAM_SCAVENGER_DOCK.get()));
    public static final MoltaReg<BlockEntityType<SteamHarvesterDockBlockEntity>> STEAM_HARVESTER_DOCK =
            BLOCK_ENTITY_TYPES.register("steam_harvester_dock", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamHarvesterDockBlockEntity::new, ModBlocks.STEAM_HARVESTER_DOCK.get()));
    public static final MoltaReg<BlockEntityType<MetalCrateBlockEntity>> METAL_CRATE =
            BLOCK_ENTITY_TYPES.register("metal_crate", () -> MoltaPlatform.get()
                    .createBlockEntityType(MetalCrateBlockEntity::new,
                            ModBlocks.CAST_IRON_CRATE.get(), ModBlocks.BRONZE_CRATE.get()));
    public static final MoltaReg<BlockEntityType<SteamDronePortBlockEntity>> STEAM_DRONE_PORT =
            BLOCK_ENTITY_TYPES.register("steam_drone_port", () -> MoltaPlatform.get()
                    .createBlockEntityType(SteamDronePortBlockEntity::new, ModBlocks.STEAM_DRONE_PORT.get()));

    private ModBlockEntities() {
    }

    public static void registerAll(MoltaRegistrar<BlockEntityType<?>> registrar) {
        BLOCK_ENTITY_TYPES.registerAll(registrar);
    }
}
