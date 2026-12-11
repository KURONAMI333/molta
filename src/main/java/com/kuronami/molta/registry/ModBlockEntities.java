package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperBellowsBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.GaugeDialBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.HeavyBlastDoorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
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

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
