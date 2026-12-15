package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.AuxiliaryBurnerBlockEntity;
import com.kuronami.molta.registry.blockentity.BronzeFluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.BronzeItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.GaugeDialBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SidePortBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamAssemblerBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPumpBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
import com.kuronami.molta.registry.blockentity.CamoPistonPanelBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamLiftControllerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamWhistleBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCondenserBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Molta.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterIntakeBlockEntity>> WATER_INTAKE =
            BLOCK_ENTITY_TYPES.register("water_intake", () -> BlockEntityType.Builder
                    .of(WaterIntakeBlockEntity::new, ModBlocks.WATER_INTAKE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE =
            BLOCK_ENTITY_TYPES.register("cast_iron_fluid_pipe", () -> BlockEntityType.Builder
                    .of(FluidPipeBlockEntity::new, ModBlocks.CAST_IRON_FLUID_PIPE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemPipeBlockEntity>> ITEM_PIPE =
            BLOCK_ENTITY_TYPES.register("cast_iron_item_pipe", () -> BlockEntityType.Builder
                    .of(ItemPipeBlockEntity::new, ModBlocks.CAST_IRON_ITEM_PIPE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperValveBlockEntity>> COPPER_VALVE =
            BLOCK_ENTITY_TYPES.register("copper_valve", () -> BlockEntityType.Builder
                    .of(CopperValveBlockEntity::new, ModBlocks.COPPER_VALVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressureGaugeBlockEntity>> PRESSURE_GAUGE =
            BLOCK_ENTITY_TYPES.register("pressure_gauge", () -> BlockEntityType.Builder
                    .of(PressureGaugeBlockEntity::new, ModBlocks.PRESSURE_GAUGE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressureRegulatorBlockEntity>> PRESSURE_REGULATOR =
            BLOCK_ENTITY_TYPES.register("pressure_regulator", () -> BlockEntityType.Builder
                    .of(PressureRegulatorBlockEntity::new, ModBlocks.PRESSURE_REGULATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamCondenserBlockEntity>> STEAM_CONDENSER =
            BLOCK_ENTITY_TYPES.register("steam_condenser", () -> BlockEntityType.Builder
                    .of(SteamCondenserBlockEntity::new, ModBlocks.STEAM_CONDENSER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CastIronTankBlockEntity>> CAST_IRON_TANK =
            BLOCK_ENTITY_TYPES.register("cast_iron_tank", () -> BlockEntityType.Builder
                    .of(CastIronTankBlockEntity::new, ModBlocks.CAST_IRON_TANK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamBoilerBlockEntity>> STEAM_BOILER =
            BLOCK_ENTITY_TYPES.register("steam_boiler", () -> BlockEntityType.Builder
                    .of(SteamBoilerBlockEntity::new, ModBlocks.STEAM_BOILER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamCrusherBlockEntity>> STEAM_CRUSHER =
            BLOCK_ENTITY_TYPES.register("steam_crusher", () -> BlockEntityType.Builder
                    .of(SteamCrusherBlockEntity::new, ModBlocks.STEAM_CRUSHER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamFurnaceBlockEntity>> STEAM_FURNACE =
            BLOCK_ENTITY_TYPES.register("steam_furnace", () -> BlockEntityType.Builder
                    .of(SteamFurnaceBlockEntity::new, ModBlocks.STEAM_FURNACE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamRollerBlockEntity>> STEAM_ROLLER =
            BLOCK_ENTITY_TYPES.register("steam_roller", () -> BlockEntityType.Builder
                    .of(SteamRollerBlockEntity::new, ModBlocks.STEAM_ROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamAssemblerBlockEntity>> STEAM_ASSEMBLER =
            BLOCK_ENTITY_TYPES.register("steam_assembler", () -> BlockEntityType.Builder
                    .of(SteamAssemblerBlockEntity::new, ModBlocks.STEAM_ASSEMBLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OreWasherBlockEntity>> ORE_WASHER =
            BLOCK_ENTITY_TYPES.register("ore_washer", () -> BlockEntityType.Builder
                    .of(OreWasherBlockEntity::new, ModBlocks.ORE_WASHER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamSawBlockEntity>> STEAM_SAW =
            BLOCK_ENTITY_TYPES.register("steam_saw", () -> BlockEntityType.Builder
                    .of(SteamSawBlockEntity::new, ModBlocks.STEAM_SAW.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamPumpBlockEntity>> STEAM_PUMP =
            BLOCK_ENTITY_TYPES.register("steam_pump", () -> BlockEntityType.Builder
                    .of(SteamPumpBlockEntity::new, ModBlocks.STEAM_PUMP.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeavyBlastDoorBlockEntity>> HEAVY_BLAST_DOOR =
            BLOCK_ENTITY_TYPES.register("heavy_blast_door", () -> BlockEntityType.Builder
                    .of(HeavyBlastDoorBlockEntity::new, ModBlocks.HEAVY_BLAST_DOOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperBellowsBlockEntity>> COPPER_BELLOWS =
            BLOCK_ENTITY_TYPES.register("copper_bellows", () -> BlockEntityType.Builder
                    .of(CopperBellowsBlockEntity::new, ModBlocks.COPPER_BELLOWS.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GaugeDialBlockEntity>> GAUGE_DIAL =
            BLOCK_ENTITY_TYPES.register("gauge_dial", () -> BlockEntityType.Builder
                    .of(GaugeDialBlockEntity::new, ModBlocks.GAUGE_DIAL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrucibleMelterBlockEntity>> CRUCIBLE_MELTER =
            BLOCK_ENTITY_TYPES.register("crucible_melter", () -> BlockEntityType.Builder
                    .of(CrucibleMelterBlockEntity::new, ModBlocks.CRUCIBLE_MELTER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlloyMixerBlockEntity>> ALLOY_MIXER =
            BLOCK_ENTITY_TYPES.register("alloy_mixer", () -> BlockEntityType.Builder
                    .of(AlloyMixerBlockEntity::new, ModBlocks.ALLOY_MIXER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CastingStamperBlockEntity>> CASTING_STAMPER =
            BLOCK_ENTITY_TYPES.register("casting_stamper", () -> BlockEntityType.Builder
                    .of(CastingStamperBlockEntity::new, ModBlocks.CASTING_STAMPER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MoltenTroughBlockEntity>> MOLTEN_TROUGH =
            BLOCK_ENTITY_TYPES.register("molten_trough", () -> BlockEntityType.Builder
                    .of(MoltenTroughBlockEntity::new, ModBlocks.MOLTEN_TROUGH.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MoltenSpoutBlockEntity>> MOLTEN_SPOUT =
            BLOCK_ENTITY_TYPES.register("molten_spout", () -> BlockEntityType.Builder
                    .of(MoltenSpoutBlockEntity::new, ModBlocks.MOLTEN_SPOUT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MagmaBoilerBlockEntity>> MAGMA_BOILER =
            BLOCK_ENTITY_TYPES.register("magma_boiler", () -> BlockEntityType.Builder
                    .of(MagmaBoilerBlockEntity::new, ModBlocks.MAGMA_BOILER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WasteHeatBoilerBlockEntity>> WASTE_HEAT_BOILER =
            BLOCK_ENTITY_TYPES.register("waste_heat_boiler", () -> BlockEntityType.Builder
                    .of(WasteHeatBoilerBlockEntity::new, ModBlocks.WASTE_HEAT_BOILER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AuxiliaryBurnerBlockEntity>> AUXILIARY_BURNER =
            BLOCK_ENTITY_TYPES.register("auxiliary_burner", () -> BlockEntityType.Builder
                    .of(AuxiliaryBurnerBlockEntity::new, ModBlocks.AUXILIARY_BURNER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SidePortBlockEntity>> SIDE_PORT =
            BLOCK_ENTITY_TYPES.register("side_port", () -> BlockEntityType.Builder
                    .of(SidePortBlockEntity::new, ModBlocks.SIDE_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BronzeFluidPipeBlockEntity>> BRONZE_FLUID_PIPE =
            BLOCK_ENTITY_TYPES.register("bronze_fluid_pipe", () -> BlockEntityType.Builder
                    .of(BronzeFluidPipeBlockEntity::new, ModBlocks.BRONZE_FLUID_PIPE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BronzeItemPipeBlockEntity>> BRONZE_ITEM_PIPE =
            BLOCK_ENTITY_TYPES.register("bronze_item_pipe", () -> BlockEntityType.Builder
                    .of(BronzeItemPipeBlockEntity::new, ModBlocks.BRONZE_ITEM_PIPE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemFilterBlockEntity>> ITEM_FILTER =
            BLOCK_ENTITY_TYPES.register("item_filter", () -> BlockEntityType.Builder
                    .of(ItemFilterBlockEntity::new, ModBlocks.ITEM_FILTER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidFilterBlockEntity>> FLUID_FILTER =
            BLOCK_ENTITY_TYPES.register("fluid_filter", () -> BlockEntityType.Builder
                    .of(FluidFilterBlockEntity::new, ModBlocks.FLUID_FILTER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamChargingStandBlockEntity>> STEAM_CHARGING_STAND =
            BLOCK_ENTITY_TYPES.register("steam_charging_stand", () -> BlockEntityType.Builder
                    .of(SteamChargingStandBlockEntity::new, ModBlocks.STEAM_CHARGING_STAND.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamLiftControllerBlockEntity>> STEAM_LIFT_CONTROLLER =
            BLOCK_ENTITY_TYPES.register("steam_lift_controller", () -> BlockEntityType.Builder
                    .of(SteamLiftControllerBlockEntity::new, ModBlocks.STEAM_LIFT_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CamoPistonPanelBlockEntity>> CAMO_PISTON_PANEL =
            BLOCK_ENTITY_TYPES.register("camo_piston_panel", () -> BlockEntityType.Builder
                    .of(CamoPistonPanelBlockEntity::new, ModBlocks.CAMO_PISTON_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamWhistleBlockEntity>> STEAM_WHISTLE =
            BLOCK_ENTITY_TYPES.register("steam_whistle", () -> BlockEntityType.Builder
                    .of(SteamWhistleBlockEntity::new, ModBlocks.STEAM_WHISTLE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity>> HIGH_PRESSURE_BOILER_CONTROLLER =
            BLOCK_ENTITY_TYPES.register("high_pressure_boiler_controller", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity::new,
                            ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity>> HIGH_PRESSURE_BOILER_VENT =
            BLOCK_ENTITY_TYPES.register("high_pressure_boiler_vent", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity::new,
                            ModBlocks.HIGH_PRESSURE_BOILER_VENT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity>> HP_BOILER_PART =
            BLOCK_ENTITY_TYPES.register("hp_boiler_part", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity::new,
                            ModBlocks.HP_BOILER_PART.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity>> DISTILLATION_ALEMBIC =
            BLOCK_ENTITY_TYPES.register("distillation_alembic", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity::new,
                            ModBlocks.DISTILLATION_ALEMBIC.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity>> QUENCHING_BATH =
            BLOCK_ENTITY_TYPES.register("quenching_bath", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity::new,
                            ModBlocks.QUENCHING_BATH.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.MetalCrystalGrowerBlockEntity>> METAL_CRYSTAL_GROWER =
            BLOCK_ENTITY_TYPES.register("metal_crystal_grower", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.MetalCrystalGrowerBlockEntity::new,
                            ModBlocks.METAL_CRYSTAL_GROWER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity>> COOLING_JACKET =
            BLOCK_ENTITY_TYPES.register("cooling_jacket", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity::new,
                            ModBlocks.COOLING_JACKET.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity>> SUBTERRANEAN_BORE =
            BLOCK_ENTITY_TYPES.register("subterranean_bore", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity::new,
                            ModBlocks.SUBTERRANEAN_BORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.CastIronVaultBlockEntity>> CAST_IRON_VAULT =
            BLOCK_ENTITY_TYPES.register("cast_iron_vault", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.CastIronVaultBlockEntity::new,
                            ModBlocks.CAST_IRON_VAULT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.SteamDynamoBlockEntity>> STEAM_DYNAMO =
            BLOCK_ENTITY_TYPES.register("steam_dynamo", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.SteamDynamoBlockEntity::new,
                            ModBlocks.STEAM_DYNAMO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.CinderGoldFluidPipeBlockEntity>> CINDER_GOLD_FLUID_PIPE =
            BLOCK_ENTITY_TYPES.register("cinder_gold_fluid_pipe", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.CinderGoldFluidPipeBlockEntity::new,
                            ModBlocks.CINDER_GOLD_FLUID_PIPE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperPipeNozzleBlockEntity>> COPPER_PIPE_NOZZLE =
            BLOCK_ENTITY_TYPES.register("copper_pipe_nozzle", () -> BlockEntityType.Builder
                    .of(CopperPipeNozzleBlockEntity::new,
                            ModBlocks.COPPER_PIPE_NOZZLE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity>> MAGMA_CORE_CONTROLLER =
            BLOCK_ENTITY_TYPES.register("magma_core_controller", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity::new,
                            ModBlocks.MAGMA_CORE_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity>> MAGMA_CORE_STEAM_PORT =
            BLOCK_ENTITY_TYPES.register("magma_core_steam_port", () -> BlockEntityType.Builder
                    .of((p, s) -> new com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity(p, s,
                            com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity.Kind.STEAM),
                            ModBlocks.MAGMA_CORE_STEAM_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity>> MAGMA_CORE_FLUID_PORT =
            BLOCK_ENTITY_TYPES.register("magma_core_fluid_port", () -> BlockEntityType.Builder
                    .of((p, s) -> new com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity(p, s,
                            com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity.Kind.FLUID),
                            ModBlocks.MAGMA_CORE_FLUID_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity>> MAGMA_CORE_FORGE_PORT =
            BLOCK_ENTITY_TYPES.register("magma_core_forge_port", () -> BlockEntityType.Builder
                    .of((p, s) -> new com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity(p, s,
                            com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity.Kind.FORGE),
                            ModBlocks.MAGMA_CORE_FORGE_PORT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity>> ANCHOR_CORE =
            BLOCK_ENTITY_TYPES.register("anchor_core", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity::new,
                            ModBlocks.ANCHOR_CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity>> SUBTERRANEAN_RELAY =
            BLOCK_ENTITY_TYPES.register("subterranean_relay", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity::new,
                            ModBlocks.SUBTERRANEAN_RELAY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity>> GREAT_FORGE_PRESS =
            BLOCK_ENTITY_TYPES.register("great_forge_press", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity::new,
                            ModBlocks.GREAT_FORGE_PRESS.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity>> PRESSURE_DRUM =
            BLOCK_ENTITY_TYPES.register("pressure_drum", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity::new,
                            ModBlocks.PRESSURE_DRUM.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity>> SAFETY_RELIEF_VALVE =
            BLOCK_ENTITY_TYPES.register("safety_relief_valve", () -> BlockEntityType.Builder
                    .of(com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity::new,
                            ModBlocks.SAFETY_RELIEF_VALVE.get()).build(null));

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
