package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.BlastDoorPartBlock;
import com.kuronami.molta.registry.block.BrassSconceBlock;
import com.kuronami.molta.registry.block.BronzeFluidPipeBlock;
import com.kuronami.molta.registry.block.BronzeItemPipeBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.CastIronItemPipeBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.CopperPipeNozzleBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.EmberGrateBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.ForgedGlassBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.HpBoilerPartBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.block.SidePortBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamLanternBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.block.SteamVentGrateBlock;
import com.kuronami.molta.registry.block.SteamWhistleBlock;
import com.kuronami.molta.registry.block.WasteHeatBoilerBlock;
import com.kuronami.molta.registry.block.WaterIntakeBlock;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
    public static final MoltaRegistry<Block> BLOCKS = MoltaRegistry.create(Molta.MODID);

    /** Metals Molta defines itself; always present. */
    public static final java.util.List<String> NATIVE_METALS = java.util.List.of(
            "iron", "copper", "gold", "tin", "lead", "cast_iron", "bronze", "cinder_gold",
            "tantalum", "palladium", "moltanium");
    /** Metals only processed for other mods; shown only while {@code c:ingots/<metal>} exists. */
    public static final java.util.List<String> COMPAT_METALS = java.util.List.of(
            "zinc", "silver", "nickel", "aluminum", "osmium",
            "brass", "electrum", "invar", "constantan", "steel");
    public static final java.util.List<String> METALS = java.util.stream.Stream.concat(
            NATIVE_METALS.stream(), COMPAT_METALS.stream()).toList();
    public static final java.util.Map<String, MoltaReg<LiquidBlock>> MOLTEN_BLOCKS = new java.util.LinkedHashMap<>();

    static {
        for (String metal : METALS) {
            MOLTEN_BLOCKS.put(metal, BLOCKS.registerBlock("molten_" + metal + "_block",
                    props -> new LiquidBlock(ModFluids.sourceFor(metal).get(), props) {},
                    BlockBehaviour.Properties.copy(Blocks.LAVA)
                            .noLootTable()
                            .lightLevel(state -> 12)));
        }
    }

    public static MoltaReg<LiquidBlock> moltenBlock(String metal) {
        return MOLTEN_BLOCKS.get(metal);
    }

    public static boolean isNativeMetal(String metal) {
        return NATIVE_METALS.contains(metal);
    }

    /**
     * Whether {@code metal} exists in this world: native metals always do,
     * compat metals only while another mod provides
     * {@code c:ingots/<metal>} or {@code forge:ingots/<metal>}.
     */
    public static boolean isMetalPresent(String metal) {
        if (isNativeMetal(metal)) {
            return true;
        }
        for (String namespace : new String[] {"c", "forge"}) {
            try {
                net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag = net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ITEM,
                        new net.minecraft.resources.ResourceLocation(namespace, "ingots/" + metal));
                if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(tag)
                        .map(set -> set.size() > 0)
                        .orElse(false)) {
                    return true;
                }
            } catch (Throwable ignored) {
                // Tag lookups must never break registration-time callers.
            }
        }
        return false;
    }

    public static final java.util.Map<String, MoltaReg<LiquidBlock>> DISTILLED_BLOCKS = new java.util.LinkedHashMap<>();

    static {
        for (String name : ModFluids.DISTILLED) {
            BlockBehaviour.Properties props = BlockBehaviour.Properties.copy(Blocks.WATER)
                    .noLootTable();
            if ("geothermal_fuel".equals(name)) {
                props = props.lightLevel(state -> 8);
            }
            final BlockBehaviour.Properties fluidProps = props;
            DISTILLED_BLOCKS.put(name, BLOCKS.registerBlock(name + "_block",
                    p -> new LiquidBlock(ModFluids.sourceForDistilled(name).get(), p) {},
                    fluidProps));
        }
    }

    public static MoltaReg<LiquidBlock> distilledBlock(String name) {
        return DISTILLED_BLOCKS.get(name);
    }

    public static final MoltaReg<Block> TIN_ORE = BLOCKS.registerBlock("tin_ore",
            p -> new DropExperienceBlock(p, UniformInt.of(0, 1)),
            BlockBehaviour.Properties.copy(Blocks.IRON_ORE)
                    .mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops());

    public static final MoltaReg<Block> DEEPSLATE_TIN_ORE = BLOCKS.registerBlock("deepslate_tin_ore",
            p -> new DropExperienceBlock(p, UniformInt.of(0, 1)),
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_IRON_ORE)
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops());

    public static final MoltaReg<Block> LEAD_ORE = BLOCKS.registerBlock("lead_ore",
            p -> new DropExperienceBlock(p, UniformInt.of(0, 1)),
            BlockBehaviour.Properties.copy(Blocks.IRON_ORE)
                    .mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops());

    public static final MoltaReg<Block> DEEPSLATE_LEAD_ORE = BLOCKS.registerBlock("deepslate_lead_ore",
            p -> new DropExperienceBlock(p, UniformInt.of(0, 1)),
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_IRON_ORE)
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops());

    public static final MoltaReg<Block> RAW_TIN_BLOCK = registerMetalBlock("raw_tin_block", Blocks.IRON_BLOCK);
    public static final MoltaReg<Block> RAW_LEAD_BLOCK = registerMetalBlock("raw_lead_block", Blocks.IRON_BLOCK);
    public static final MoltaReg<Block> CAST_IRON_BLOCK = registerMetalBlock("cast_iron_block", Blocks.IRON_BLOCK);
    public static final MoltaReg<Block> TIN_BLOCK = registerMetalBlock("tin_block", Blocks.IRON_BLOCK);
    public static final MoltaReg<Block> LEAD_BLOCK = registerMetalBlock("lead_block", Blocks.IRON_BLOCK);

    public static final MoltaReg<Block> CAST_IRON_CASING = registerMetalBlock("cast_iron_casing", Blocks.IRON_BLOCK);

    public static final MoltaReg<Block> BRONZE_BLOCK = registerStorageBlock("bronze_block");
    public static final MoltaReg<Block> BRONZE_CASING = registerStorageBlock("bronze_casing");
    public static final MoltaReg<Block> CINDER_GOLD_BLOCK = registerStorageBlock("cinder_gold_block");

    public static final MoltaReg<Block> RIVETED_CAST_IRON_PLATE =
            registerMetalBlock("riveted_cast_iron_plate", Blocks.IRON_BLOCK);

    public static final MoltaReg<StairBlock> RIVETED_CAST_IRON_PLATE_STAIRS = BLOCKS.registerBlock(
            "riveted_cast_iron_plate_stairs",
            p -> new StairBlock(RIVETED_CAST_IRON_PLATE.get().defaultBlockState(), p) {},
            metalProps(Blocks.IRON_BLOCK));

    public static final MoltaReg<SlabBlock> RIVETED_CAST_IRON_PLATE_SLAB = BLOCKS.registerBlock(
            "riveted_cast_iron_plate_slab", SlabBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final MoltaReg<WallBlock> RIVETED_CAST_IRON_PLATE_WALL = BLOCKS.registerBlock(
            "riveted_cast_iron_plate_wall", WallBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final MoltaReg<Block> CAST_IRON_GRATE = BLOCKS.registerBlock("cast_iron_grate", Block::new,
            BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final MoltaReg<Block> COPPER_TRIMMED_DEEPSLATE_BRICKS = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks", Block::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICKS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<StairBlock> COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks_stairs",
            p -> new StairBlock(COPPER_TRIMMED_DEEPSLATE_BRICKS.get().defaultBlockState(), p) {},
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICK_STAIRS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<SlabBlock> COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks_slab", SlabBlock::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICK_SLAB)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<WallBlock> COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks_wall", WallBlock::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICK_WALL)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<com.kuronami.molta.registry.block.GrandSmokestackBlock> GRAND_SMOKESTACK =
            BLOCKS.registerBlock("grand_smokestack",
                    com.kuronami.molta.registry.block.GrandSmokestackBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<ForgedGlassBlock> FORGED_GLASS = BLOCKS.registerBlock(
            "forged_glass", ForgedGlassBlock::new,
            BlockBehaviour.Properties.copy(Blocks.GLASS)
                    .noOcclusion());

    public static final MoltaReg<SteamLanternBlock> STEAM_LANTERN = BLOCKS.registerBlock(
            "steam_lantern", SteamLanternBlock::new,
            BlockBehaviour.Properties.copy(Blocks.LANTERN)
                    .mapColor(MapColor.METAL)
                    .lightLevel(state -> 15)
                    .noOcclusion());

    public static final MoltaReg<RotatedPillarBlock> FORGED_PILLAR = BLOCKS.registerBlock(
            "forged_pillar", RotatedPillarBlock::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICKS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<EmberGrateBlock> EMBER_GRATE = BLOCKS.registerBlock(
            "ember_grate", EmberGrateBlock::new,
            BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .lightLevel(state -> 12));

    public static final MoltaReg<Block> GILDED_FORGE_TILES = BLOCKS.registerBlock(
            "gilded_forge_tiles", Block::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_TILES)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<StairBlock> GILDED_FORGE_TILES_STAIRS = BLOCKS.registerBlock(
            "gilded_forge_tiles_stairs",
            p -> new StairBlock(GILDED_FORGE_TILES.get().defaultBlockState(), p) {},
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_TILE_STAIRS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<SlabBlock> GILDED_FORGE_TILES_SLAB = BLOCKS.registerBlock(
            "gilded_forge_tiles_slab", SlabBlock::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_TILE_SLAB)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<BrassSconceBlock> BRASS_SCONCE = BLOCKS.registerBlock(
            "brass_sconce", BrassSconceBlock::new,
            metalProps(Blocks.IRON_BLOCK)
                    .lightLevel(state -> 14)
                    .noOcclusion());

    public static final MoltaReg<SteamVentGrateBlock> STEAM_VENT_GRATE = BLOCKS.registerBlock(
            "steam_vent_grate", SteamVentGrateBlock::new,
            BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK));

    public static final MoltaReg<Block> CARVED_DWARVEN_KEYSTONE = BLOCKS.registerBlock(
            "carved_dwarven_keystone", Block::new,
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICKS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final MoltaReg<WaterIntakeBlock> WATER_INTAKE = BLOCKS.registerBlock(
            "water_intake", WaterIntakeBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final MoltaReg<CastIronFluidPipeBlock> CAST_IRON_FLUID_PIPE = BLOCKS.registerBlock(
            "cast_iron_fluid_pipe", CastIronFluidPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final MoltaReg<CastIronItemPipeBlock> CAST_IRON_ITEM_PIPE = BLOCKS.registerBlock(
            "cast_iron_item_pipe", CastIronItemPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final MoltaReg<CopperValveBlock> COPPER_VALVE = BLOCKS.registerBlock(
            "copper_valve", CopperValveBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<PressureGaugeBlock> PRESSURE_GAUGE = BLOCKS.registerBlock(
            "pressure_gauge", PressureGaugeBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<PressureRegulatorBlock> PRESSURE_REGULATOR = BLOCKS.registerBlock(
            "pressure_regulator", PressureRegulatorBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.PressureDrumBlock> PRESSURE_DRUM =
            BLOCKS.registerBlock("pressure_drum",
                    com.kuronami.molta.registry.block.PressureDrumBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<com.kuronami.molta.registry.block.SafetyReliefValveBlock> SAFETY_RELIEF_VALVE =
            BLOCKS.registerBlock("safety_relief_valve",
                    com.kuronami.molta.registry.block.SafetyReliefValveBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<CastIronTankBlock> CAST_IRON_TANK = BLOCKS.registerBlock(
            "cast_iron_tank", CastIronTankBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.MoltenTroughBlock> MOLTEN_TROUGH =
            BLOCKS.registerBlock("molten_trough",
                    com.kuronami.molta.registry.block.MoltenTroughBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .lightLevel(state -> state.getValue(
                                    com.kuronami.molta.registry.block.MoltenTroughBlock.LIT) ? 12 : 0));

    public static final MoltaReg<com.kuronami.molta.registry.block.MoltenSpoutBlock> MOLTEN_SPOUT =
            BLOCKS.registerBlock("molten_spout",
                    com.kuronami.molta.registry.block.MoltenSpoutBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .lightLevel(state -> state.getValue(
                                    com.kuronami.molta.registry.block.MoltenSpoutBlock.POURING) ? 12 : 0));

    public static final MoltaReg<SteamBoilerBlock> STEAM_BOILER = BLOCKS.registerBlock(
            "steam_boiler", SteamBoilerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final MoltaReg<SteamCrusherBlock> STEAM_CRUSHER = BLOCKS.registerBlock(
            "steam_crusher", SteamCrusherBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<SteamFurnaceBlock> STEAM_FURNACE = BLOCKS.registerBlock(
            "steam_furnace", SteamFurnaceBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final MoltaReg<SteamRollerBlock> STEAM_ROLLER = BLOCKS.registerBlock(
            "steam_roller", SteamRollerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<OreWasherBlock> ORE_WASHER = BLOCKS.registerBlock(
            "ore_washer", OreWasherBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<SteamSawBlock> STEAM_SAW = BLOCKS.registerBlock(
            "steam_saw", SteamSawBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<SteamPumpBlock> STEAM_PUMP = BLOCKS.registerBlock(
            "steam_pump", SteamPumpBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<CrucibleMelterBlock> CRUCIBLE_MELTER = BLOCKS.registerBlock(
            "crucible_melter", CrucibleMelterBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final MoltaReg<AlloyMixerBlock> ALLOY_MIXER = BLOCKS.registerBlock(
            "alloy_mixer", AlloyMixerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<CastingStamperBlock> CASTING_STAMPER = BLOCKS.registerBlock(
            "casting_stamper", CastingStamperBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<HeavyBlastDoorBlock> HEAVY_BLAST_DOOR = BLOCKS.registerBlock(
            "heavy_blast_door", HeavyBlastDoorBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    /** Proxy cell block of the blast door; never sold on its own. */
    public static final MoltaReg<BlastDoorPartBlock> BLAST_DOOR_PART = BLOCKS.registerBlock(
            "blast_door_part", BlastDoorPartBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().dynamicShape());

    /** Proxy cell block shared by multi-cell machines; never sold on its own. */
    public static final MoltaReg<MachinePartBlock> MACHINE_PART = BLOCKS.registerBlock(
            "machine_part", MachinePartBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .dynamicShape());

    public static final MoltaReg<MagmaBoilerBlock> MAGMA_BOILER = BLOCKS.registerBlock(
            "magma_boiler", MagmaBoilerBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 14 : 0));

    public static final MoltaReg<WasteHeatBoilerBlock> WASTE_HEAT_BOILER = BLOCKS.registerBlock(
            "waste_heat_boiler", WasteHeatBoilerBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<SidePortBlock> SIDE_PORT = BLOCKS.registerBlock(
            "side_port", SidePortBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<BronzeFluidPipeBlock> BRONZE_FLUID_PIPE = BLOCKS.registerBlock(
            "bronze_fluid_pipe", BronzeFluidPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final MoltaReg<BronzeItemPipeBlock> BRONZE_ITEM_PIPE = BLOCKS.registerBlock(
            "bronze_item_pipe", BronzeItemPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final MoltaReg<ItemFilterBlock> ITEM_FILTER = BLOCKS.registerBlock(
            "item_filter", ItemFilterBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<FluidFilterBlock> FLUID_FILTER = BLOCKS.registerBlock(
            "fluid_filter", FluidFilterBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<CopperBellowsBlock> COPPER_BELLOWS = BLOCKS.registerBlock(
            "copper_bellows", CopperBellowsBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<SteamChargingStandBlock> STEAM_CHARGING_STAND = BLOCKS.registerBlock(
            "steam_charging_stand", SteamChargingStandBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<SteamWhistleBlock> STEAM_WHISTLE = BLOCKS.registerBlock(
            "steam_whistle", SteamWhistleBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<Block> TANTALUM_BLOCK = registerStorageBlock("tantalum_block");
    public static final MoltaReg<Block> TANTALUM_CASING = registerMetalBlock("tantalum_casing", Blocks.IRON_BLOCK);
    public static final MoltaReg<Block> PALLADIUM_BLOCK = registerStorageBlock("palladium_block");
    public static final MoltaReg<Block> MOLTANIUM_BLOCK = BLOCKS.registerBlock("moltanium_block", Block::new,
            metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops().lightLevel(state -> 6));
    public static final MoltaReg<Block> MOLTANIUM_TILES = BLOCKS.registerBlock("moltanium_tiles", Block::new,
            metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops().lightLevel(state -> 6));
    public static final MoltaReg<StairBlock> MOLTANIUM_TILES_STAIRS = BLOCKS.registerBlock(
            "moltanium_tiles_stairs",
            p -> new StairBlock(MOLTANIUM_TILES.get().defaultBlockState(), p) {},
            metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops().lightLevel(state -> 6));
    public static final MoltaReg<SlabBlock> MOLTANIUM_TILES_SLAB = BLOCKS.registerBlock(
            "moltanium_tiles_slab", SlabBlock::new,
            metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops().lightLevel(state -> 6));
    public static final MoltaReg<RotatedPillarBlock> MOLTANIUM_CORE_PILLAR = BLOCKS.registerBlock(
            "moltanium_core_pillar", RotatedPillarBlock::new,
            metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops().lightLevel(state -> 10));

    public static final MoltaReg<com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock> HIGH_PRESSURE_BOILER_CONTROLLER =
            BLOCKS.registerBlock("high_pressure_boiler_controller",
                    com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 14 : 0));

    public static final MoltaReg<com.kuronami.molta.registry.block.HighPressureBoilerVentBlock> HIGH_PRESSURE_BOILER_VENT =
            BLOCKS.registerBlock("high_pressure_boiler_vent",
                    com.kuronami.molta.registry.block.HighPressureBoilerVentBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    // Invisible placeholder substituted for casing/lead shell cells while the
    // high-pressure boiler is formed. Block only: no item, no creative tab entry.
    public static final MoltaReg<HpBoilerPartBlock> HP_BOILER_PART =
            BLOCKS.registerBlock("hp_boiler_part", HpBoilerPartBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .requiresCorrectToolForDrops()
                            .dynamicShape());

    public static final MoltaReg<com.kuronami.molta.registry.block.DistillationAlembicBlock> DISTILLATION_ALEMBIC =
            BLOCKS.registerBlock("distillation_alembic",
                    com.kuronami.molta.registry.block.DistillationAlembicBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamDigesterBlock> STEAM_DIGESTER =
            BLOCKS.registerBlock("steam_digester",
                    com.kuronami.molta.registry.block.SteamDigesterBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<com.kuronami.molta.registry.block.QuenchingBathBlock> QUENCHING_BATH =
            BLOCKS.registerBlock("quenching_bath",
                    com.kuronami.molta.registry.block.QuenchingBathBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.CoolingJacketBlock> COOLING_JACKET =
            BLOCKS.registerBlock("cooling_jacket",
                    com.kuronami.molta.registry.block.CoolingJacketBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SubterraneanBoreBlock> SUBTERRANEAN_BORE =
            BLOCKS.registerBlock("subterranean_bore",
                    com.kuronami.molta.registry.block.SubterraneanBoreBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamCrafterBlock> STEAM_CRAFTER =
            BLOCKS.registerBlock("steam_crafter",
                    com.kuronami.molta.registry.block.SteamCrafterBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamBreakerBlock> STEAM_BREAKER =
            BLOCKS.registerBlock("steam_breaker",
                    com.kuronami.molta.registry.block.SteamBreakerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamPlacerBlock> STEAM_PLACER =
            BLOCKS.registerBlock("steam_placer",
                    com.kuronami.molta.registry.block.SteamPlacerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.FluidBottlerBlock> FLUID_BOTTLER =
            BLOCKS.registerBlock("fluid_bottler",
                    com.kuronami.molta.registry.block.FluidBottlerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SlagDrainBlock> SLAG_DRAIN =
            BLOCKS.registerBlock("slag_drain",
                    com.kuronami.molta.registry.block.SlagDrainBlock::new,
                    metalProps(Blocks.IRON_BLOCK));

    public static final MoltaReg<com.kuronami.molta.registry.block.LargeBronzeVaultBlock> LARGE_BRONZE_VAULT =
            BLOCKS.registerBlock("large_bronze_vault",
                    com.kuronami.molta.registry.block.LargeBronzeVaultBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<com.kuronami.molta.registry.block.LargeBronzeTankBlock> LARGE_BRONZE_TANK =
            BLOCKS.registerBlock("large_bronze_tank",
                    com.kuronami.molta.registry.block.LargeBronzeTankBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<MetalCrateBlock> CAST_IRON_CRATE = BLOCKS.registerBlock(
            "cast_iron_crate",
            props -> new MetalCrateBlock(props, MetalCrateBlock.Tier.CAST_IRON),
            metalProps(Blocks.IRON_BLOCK).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<MetalCrateBlock> BRONZE_CRATE = BLOCKS.registerBlock(
            "bronze_crate",
            props -> new MetalCrateBlock(props, MetalCrateBlock.Tier.BRONZE),
            metalProps(Blocks.IRON_BLOCK).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final MoltaReg<com.kuronami.molta.registry.block.CinderGoldFluidPipeBlock> CINDER_GOLD_FLUID_PIPE =
            BLOCKS.registerBlock("cinder_gold_fluid_pipe",
                    com.kuronami.molta.registry.block.CinderGoldFluidPipeBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final MoltaReg<CopperPipeNozzleBlock> COPPER_PIPE_NOZZLE = BLOCKS.registerBlock(
            "copper_pipe_nozzle", CopperPipeNozzleBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.MagmaCoreControllerBlock> MAGMA_CORE_CONTROLLER =
            BLOCKS.registerBlock("magma_core_controller",
                    com.kuronami.molta.registry.block.MagmaCoreControllerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 15 : 0));

    public static final MoltaReg<com.kuronami.molta.registry.block.AnchorCoreBlock> ANCHOR_CORE =
            BLOCKS.registerBlock("anchor_core",
                    com.kuronami.molta.registry.block.AnchorCoreBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SubterraneanRelayBlock> SUBTERRANEAN_RELAY =
            BLOCKS.registerBlock("subterranean_relay",
                    com.kuronami.molta.registry.block.SubterraneanRelayBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.GreatForgePressBlock> GREAT_FORGE_PRESS =
            BLOCKS.registerBlock("great_forge_press",
                    com.kuronami.molta.registry.block.GreatForgePressBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final net.minecraft.tags.TagKey<Block> PIPE_CONNECTABLE = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.BLOCK,
            new net.minecraft.resources.ResourceLocation(Molta.MODID, "pipe_connectable"));

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamScavengerDockBlock> STEAM_SCAVENGER_DOCK =
            BLOCKS.registerBlock("steam_scavenger_dock",
                    com.kuronami.molta.registry.block.SteamScavengerDockBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamHarvesterDockBlock> STEAM_HARVESTER_DOCK =
            BLOCKS.registerBlock("steam_harvester_dock",
                    com.kuronami.molta.registry.block.SteamHarvesterDockBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final MoltaReg<com.kuronami.molta.registry.block.SteamDronePortBlock> STEAM_DRONE_PORT =
            BLOCKS.registerBlock("steam_drone_port",
                    com.kuronami.molta.registry.block.SteamDronePortBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    private ModBlocks() {
    }

    private static BlockBehaviour.Properties metalProps(Block base) {
        return BlockBehaviour.Properties.copy(base)
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(5.0F, 6.0F);
    }

    private static MoltaReg<Block> registerMetalBlock(String name, Block base) {
        return BLOCKS.registerBlock(name, Block::new, metalProps(base));
    }

    private static MoltaReg<Block> registerStorageBlock(String name) {
        return BLOCKS.registerBlock(name, Block::new,
                metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops());
    }

    public static void registerAll(MoltaRegistrar<Block> registrar) {
        BLOCKS.registerAll(registrar);
    }
}
