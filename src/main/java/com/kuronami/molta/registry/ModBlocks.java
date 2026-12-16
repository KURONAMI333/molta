package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.CastIronItemPipeBlock;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.CopperPipeNozzleBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.GaugeDialBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.BlastDoorPartBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import com.kuronami.molta.registry.block.AuxiliaryBurnerBlock;
import com.kuronami.molta.registry.block.BronzeFluidPipeBlock;
import com.kuronami.molta.registry.block.BronzeItemPipeBlock;
import com.kuronami.molta.registry.block.FluidFilterBlock;
import com.kuronami.molta.registry.block.ItemFilterBlock;
import com.kuronami.molta.registry.block.MagmaBoilerBlock;
import com.kuronami.molta.registry.block.SidePortBlock;
import com.kuronami.molta.registry.block.SteamBoilerBlock;
import com.kuronami.molta.registry.block.SteamChargingStandBlock;
import com.kuronami.molta.registry.block.WasteHeatBoilerBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamAssemblerBlock;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.block.SteamPumpBlock;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.block.DecorativeChimneyBlock;
import com.kuronami.molta.registry.block.ForgedGlassBlock;
import com.kuronami.molta.registry.block.PressureGaugeBlock;
import com.kuronami.molta.registry.block.CamoPistonPanelBlock;
import com.kuronami.molta.registry.block.SteamLanternBlock;
import com.kuronami.molta.registry.block.BrassSconceBlock;
import com.kuronami.molta.registry.block.EmberGrateBlock;
import com.kuronami.molta.registry.block.SteamVentGrateBlock;
import com.kuronami.molta.registry.block.SteamLiftCallButtonBlock;
import com.kuronami.molta.registry.block.SteamLiftControllerBlock;
import com.kuronami.molta.registry.block.SteamLiftRailBlock;
import com.kuronami.molta.registry.block.SteamWhistleBlock;
import com.kuronami.molta.registry.block.WaterIntakeBlock;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import com.kuronami.molta.registry.block.SteamCondenserBlock;
import com.kuronami.molta.registry.block.HpBoilerPartBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Molta.MODID);

    /** Metals Molta defines itself; always present. */
    public static final java.util.List<String> NATIVE_METALS = java.util.List.of(
            "iron", "copper", "gold", "tin", "lead", "cast_iron", "bronze", "cinder_gold");
    /** Metals only processed for other mods; shown only while {@code c:ingots/<metal>} exists. */
    public static final java.util.List<String> COMPAT_METALS = java.util.List.of(
            "zinc", "silver", "nickel", "aluminum", "osmium",
            "brass", "electrum", "invar", "constantan", "steel");
    public static final java.util.List<String> METALS = java.util.stream.Stream.concat(
            NATIVE_METALS.stream(), COMPAT_METALS.stream()).toList();
    public static final java.util.Map<String, DeferredBlock<LiquidBlock>> MOLTEN_BLOCKS = new java.util.LinkedHashMap<>();

    static {
        for (String metal : METALS) {
            MOLTEN_BLOCKS.put(metal, BLOCKS.registerBlock("molten_" + metal + "_block",
                    props -> new LiquidBlock(ModFluids.sourceFor(metal).get(), props),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA)
                            .noLootTable()
                            .lightLevel(state -> 12)));
        }
    }

    public static DeferredBlock<LiquidBlock> moltenBlock(String metal) {
        return MOLTEN_BLOCKS.get(metal);
    }

    public static boolean isNativeMetal(String metal) {
        return NATIVE_METALS.contains(metal);
    }

    /**
     * Whether {@code metal} exists in this world: native metals always do,
     * compat metals only while another mod provides {@code c:ingots/<metal>}.
     */
    public static boolean isMetalPresent(net.minecraft.core.HolderLookup.Provider provider, String metal) {
        if (isNativeMetal(metal)) {
            return true;
        }
        if (provider == null) {
            return false;
        }
        net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag = net.minecraft.tags.TagKey.create(
                net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ingots/" + metal));
        return provider.lookupOrThrow(net.minecraft.core.registries.Registries.ITEM)
                .get(tag)
                .map(set -> set.size() > 0)
                .orElse(false);
    }

    public static final java.util.Map<String, DeferredBlock<LiquidBlock>> DISTILLED_BLOCKS = new java.util.LinkedHashMap<>();

    static {
        for (String name : ModFluids.DISTILLED) {
            BlockBehaviour.Properties props = BlockBehaviour.Properties.ofFullCopy(Blocks.WATER)
                    .noLootTable();
            if ("blaze_fuel".equals(name)) {
                props = props.lightLevel(state -> 8);
            }
            final BlockBehaviour.Properties fluidProps = props;
            DISTILLED_BLOCKS.put(name, BLOCKS.registerBlock(name + "_block",
                    p -> new LiquidBlock(ModFluids.sourceForDistilled(name).get(), p),
                    fluidProps));
        }
    }

    public static DeferredBlock<LiquidBlock> distilledBlock(String name) {
        return DISTILLED_BLOCKS.get(name);
    }

    public static final DeferredBlock<Block> TIN_ORE = BLOCKS.registerBlock("tin_ore",
            p -> new DropExperienceBlock(UniformInt.of(0, 1), p),
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)
                    .mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DEEPSLATE_TIN_ORE = BLOCKS.registerBlock("deepslate_tin_ore",
            p -> new DropExperienceBlock(UniformInt.of(0, 1), p),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> LEAD_ORE = BLOCKS.registerBlock("lead_ore",
            p -> new DropExperienceBlock(UniformInt.of(0, 1), p),
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)
                    .mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DEEPSLATE_LEAD_ORE = BLOCKS.registerBlock("deepslate_lead_ore",
            p -> new DropExperienceBlock(UniformInt.of(0, 1), p),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> RAW_TIN_BLOCK = registerMetalBlock("raw_tin_block", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> RAW_LEAD_BLOCK = registerMetalBlock("raw_lead_block", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> CAST_IRON_BLOCK = registerMetalBlock("cast_iron_block", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> TIN_BLOCK = registerMetalBlock("tin_block", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> LEAD_BLOCK = registerMetalBlock("lead_block", Blocks.IRON_BLOCK);

    public static final DeferredBlock<Block> CAST_IRON_CASING = registerMetalBlock("cast_iron_casing", Blocks.IRON_BLOCK);

    public static final DeferredBlock<Block> BRONZE_BLOCK = registerStorageBlock("bronze_block");
    public static final DeferredBlock<Block> BRONZE_CASING = registerStorageBlock("bronze_casing");
    public static final DeferredBlock<Block> CINDER_GOLD_BLOCK = registerStorageBlock("cinder_gold_block");

    public static final DeferredBlock<Block> RIVETED_CAST_IRON_PLATE =
            registerMetalBlock("riveted_cast_iron_plate", Blocks.IRON_BLOCK);

    public static final DeferredBlock<StairBlock> RIVETED_CAST_IRON_PLATE_STAIRS = BLOCKS.registerBlock(
            "riveted_cast_iron_plate_stairs",
            p -> new StairBlock(RIVETED_CAST_IRON_PLATE.get().defaultBlockState(), p),
            metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<SlabBlock> RIVETED_CAST_IRON_PLATE_SLAB = BLOCKS.registerBlock(
            "riveted_cast_iron_plate_slab", SlabBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<WallBlock> RIVETED_CAST_IRON_PLATE_WALL = BLOCKS.registerBlock(
            "riveted_cast_iron_plate_wall", WallBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<Block> CAST_IRON_GRATE = BLOCKS.registerBlock("cast_iron_grate", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final DeferredBlock<Block> COPPER_TRIMMED_DEEPSLATE_BRICKS = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICKS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<StairBlock> COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks_stairs",
            p -> new StairBlock(COPPER_TRIMMED_DEEPSLATE_BRICKS.get().defaultBlockState(), p),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICK_STAIRS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<SlabBlock> COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks_slab", SlabBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICK_SLAB)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<WallBlock> COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL = BLOCKS.registerBlock(
            "copper_trimmed_deepslate_bricks_wall", WallBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICK_WALL)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<DecorativeChimneyBlock> DECORATIVE_CHIMNEY = BLOCKS.registerBlock(
            "decorative_chimney", DecorativeChimneyBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS)
                    .mapColor(MapColor.STONE));

    public static final DeferredBlock<ForgedGlassBlock> FORGED_GLASS = BLOCKS.registerBlock(
            "forged_glass", ForgedGlassBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)
                    .noOcclusion());

    public static final DeferredBlock<SteamLanternBlock> STEAM_LANTERN = BLOCKS.registerBlock(
            "steam_lantern", SteamLanternBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN)
                    .mapColor(MapColor.METAL)
                    .lightLevel(state -> 15)
                    .noOcclusion());

    public static final DeferredBlock<RotatedPillarBlock> FORGED_PILLAR = BLOCKS.registerBlock(
            "forged_pillar", RotatedPillarBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICKS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<EmberGrateBlock> EMBER_GRATE = BLOCKS.registerBlock(
            "ember_grate", EmberGrateBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                    .lightLevel(state -> 12));

    public static final DeferredBlock<Block> GILDED_FORGE_TILES = BLOCKS.registerBlock(
            "gilded_forge_tiles", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILES)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<StairBlock> GILDED_FORGE_TILES_STAIRS = BLOCKS.registerBlock(
            "gilded_forge_tiles_stairs",
            p -> new StairBlock(GILDED_FORGE_TILES.get().defaultBlockState(), p),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILE_STAIRS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<SlabBlock> GILDED_FORGE_TILES_SLAB = BLOCKS.registerBlock(
            "gilded_forge_tiles_slab", SlabBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILE_SLAB)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<BrassSconceBlock> BRASS_SCONCE = BLOCKS.registerBlock(
            "brass_sconce", BrassSconceBlock::new,
            metalProps(Blocks.IRON_BLOCK)
                    .lightLevel(state -> 14)
                    .noOcclusion());

    public static final DeferredBlock<SteamVentGrateBlock> STEAM_VENT_GRATE = BLOCKS.registerBlock(
            "steam_vent_grate", SteamVentGrateBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK));

    public static final DeferredBlock<Block> CARVED_DWARVEN_KEYSTONE = BLOCKS.registerBlock(
            "carved_dwarven_keystone", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICKS)
                    .mapColor(MapColor.DEEPSLATE));

    public static final DeferredBlock<WaterIntakeBlock> WATER_INTAKE = BLOCKS.registerBlock(
            "water_intake", WaterIntakeBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<CastIronFluidPipeBlock> CAST_IRON_FLUID_PIPE = BLOCKS.registerBlock(
            "cast_iron_fluid_pipe", CastIronFluidPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final DeferredBlock<CastIronItemPipeBlock> CAST_IRON_ITEM_PIPE = BLOCKS.registerBlock(
            "cast_iron_item_pipe", CastIronItemPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final DeferredBlock<CopperValveBlock> COPPER_VALVE = BLOCKS.registerBlock(
            "copper_valve", CopperValveBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<PressureGaugeBlock> PRESSURE_GAUGE = BLOCKS.registerBlock(
            "pressure_gauge", PressureGaugeBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<PressureRegulatorBlock> PRESSURE_REGULATOR = BLOCKS.registerBlock(
            "pressure_regulator", PressureRegulatorBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.PressureDrumBlock> PRESSURE_DRUM =
            BLOCKS.registerBlock("pressure_drum",
                    com.kuronami.molta.registry.block.PressureDrumBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<com.kuronami.molta.registry.block.SafetyReliefValveBlock> SAFETY_RELIEF_VALVE =
            BLOCKS.registerBlock("safety_relief_valve",
                    com.kuronami.molta.registry.block.SafetyReliefValveBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamCondenserBlock> STEAM_CONDENSER = BLOCKS.registerBlock(
            "steam_condenser", SteamCondenserBlock::new, metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<CastIronTankBlock> CAST_IRON_TANK = BLOCKS.registerBlock(
            "cast_iron_tank", CastIronTankBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.MoltenTroughBlock> MOLTEN_TROUGH =
            BLOCKS.registerBlock("molten_trough",
                    com.kuronami.molta.registry.block.MoltenTroughBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .lightLevel(state -> state.getValue(
                                    com.kuronami.molta.registry.block.MoltenTroughBlock.LIT) ? 12 : 0));

    public static final DeferredBlock<com.kuronami.molta.registry.block.MoltenSpoutBlock> MOLTEN_SPOUT =
            BLOCKS.registerBlock("molten_spout",
                    com.kuronami.molta.registry.block.MoltenSpoutBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .lightLevel(state -> state.getValue(
                                    com.kuronami.molta.registry.block.MoltenSpoutBlock.POURING) ? 12 : 0));

    public static final DeferredBlock<SteamBoilerBlock> STEAM_BOILER = BLOCKS.registerBlock(
            "steam_boiler", SteamBoilerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final DeferredBlock<SteamCrusherBlock> STEAM_CRUSHER = BLOCKS.registerBlock(
            "steam_crusher", SteamCrusherBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamFurnaceBlock> STEAM_FURNACE = BLOCKS.registerBlock(
            "steam_furnace", SteamFurnaceBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final DeferredBlock<SteamRollerBlock> STEAM_ROLLER = BLOCKS.registerBlock(
            "steam_roller", SteamRollerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamAssemblerBlock> STEAM_ASSEMBLER = BLOCKS.registerBlock(
            "steam_assembler", SteamAssemblerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<OreWasherBlock> ORE_WASHER = BLOCKS.registerBlock(
            "ore_washer", OreWasherBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamSawBlock> STEAM_SAW = BLOCKS.registerBlock(
            "steam_saw", SteamSawBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamPumpBlock> STEAM_PUMP = BLOCKS.registerBlock(
            "steam_pump", SteamPumpBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<CrucibleMelterBlock> CRUCIBLE_MELTER = BLOCKS.registerBlock(
            "crucible_melter", CrucibleMelterBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final DeferredBlock<AlloyMixerBlock> ALLOY_MIXER = BLOCKS.registerBlock(
            "alloy_mixer", AlloyMixerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<CastingStamperBlock> CASTING_STAMPER = BLOCKS.registerBlock(
            "casting_stamper", CastingStamperBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<HeavyBlastDoorBlock> HEAVY_BLAST_DOOR = BLOCKS.registerBlock(
            "heavy_blast_door", HeavyBlastDoorBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    /** Proxy cell block of the blast door; never sold on its own. */
    public static final DeferredBlock<BlastDoorPartBlock> BLAST_DOOR_PART = BLOCKS.registerBlock(
            "blast_door_part", BlastDoorPartBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    /** Proxy cell block shared by multi-cell machines; never sold on its own. */
    public static final DeferredBlock<MachinePartBlock> MACHINE_PART = BLOCKS.registerBlock(
            "machine_part", MachinePartBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<MagmaBoilerBlock> MAGMA_BOILER = BLOCKS.registerBlock(
            "magma_boiler", MagmaBoilerBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 14 : 0));

    public static final DeferredBlock<WasteHeatBoilerBlock> WASTE_HEAT_BOILER = BLOCKS.registerBlock(
            "waste_heat_boiler", WasteHeatBoilerBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<AuxiliaryBurnerBlock> AUXILIARY_BURNER = BLOCKS.registerBlock(
            "auxiliary_burner", AuxiliaryBurnerBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 0));

    public static final DeferredBlock<SidePortBlock> SIDE_PORT = BLOCKS.registerBlock(
            "side_port", SidePortBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<BronzeFluidPipeBlock> BRONZE_FLUID_PIPE = BLOCKS.registerBlock(
            "bronze_fluid_pipe", BronzeFluidPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final DeferredBlock<BronzeItemPipeBlock> BRONZE_ITEM_PIPE = BLOCKS.registerBlock(
            "bronze_item_pipe", BronzeItemPipeBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final DeferredBlock<ItemFilterBlock> ITEM_FILTER = BLOCKS.registerBlock(
            "item_filter", ItemFilterBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<FluidFilterBlock> FLUID_FILTER = BLOCKS.registerBlock(
            "fluid_filter", FluidFilterBlock::new, metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<CopperBellowsBlock> COPPER_BELLOWS = BLOCKS.registerBlock(
            "copper_bellows", CopperBellowsBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<GaugeDialBlock> GAUGE_DIAL = BLOCKS.registerBlock(
            "gauge_dial", GaugeDialBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamChargingStandBlock> STEAM_CHARGING_STAND = BLOCKS.registerBlock(
            "steam_charging_stand", SteamChargingStandBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamLiftControllerBlock> STEAM_LIFT_CONTROLLER = BLOCKS.registerBlock(
            "steam_lift_controller", SteamLiftControllerBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamLiftRailBlock> STEAM_LIFT_RAIL = BLOCKS.registerBlock(
            "steam_lift_rail", SteamLiftRailBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<SteamLiftCallButtonBlock> STEAM_LIFT_CALL_BUTTON = BLOCKS.registerBlock(
            "steam_lift_call_button", SteamLiftCallButtonBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<CamoPistonPanelBlock> CAMO_PISTON_PANEL = BLOCKS.registerBlock(
            "camo_piston_panel", CamoPistonPanelBlock::new,
            metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<SteamWhistleBlock> STEAM_WHISTLE = BLOCKS.registerBlock(
            "steam_whistle", SteamWhistleBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<Block> TEMPERED_BLACKSTEEL_BLOCK = registerStorageBlock("tempered_blacksteel_block");
    public static final DeferredBlock<Block> BLACKSTEEL_CASING = registerMetalBlock("blacksteel_casing", Blocks.IRON_BLOCK);

    public static final DeferredBlock<com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock> HIGH_PRESSURE_BOILER_CONTROLLER =
            BLOCKS.registerBlock("high_pressure_boiler_controller",
                    com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 14 : 0));

    public static final DeferredBlock<com.kuronami.molta.registry.block.HighPressureBoilerVentBlock> HIGH_PRESSURE_BOILER_VENT =
            BLOCKS.registerBlock("high_pressure_boiler_vent",
                    com.kuronami.molta.registry.block.HighPressureBoilerVentBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    // Invisible placeholder substituted for casing/lead shell cells while the
    // high-pressure boiler is formed. Block only: no item, no creative tab entry.
    public static final DeferredBlock<HpBoilerPartBlock> HP_BOILER_PART =
            BLOCKS.registerBlock("hp_boiler_part", HpBoilerPartBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .requiresCorrectToolForDrops());

    public static final DeferredBlock<com.kuronami.molta.registry.block.DistillationAlembicBlock> DISTILLATION_ALEMBIC =
            BLOCKS.registerBlock("distillation_alembic",
                    com.kuronami.molta.registry.block.DistillationAlembicBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.QuenchingBathBlock> QUENCHING_BATH =
            BLOCKS.registerBlock("quenching_bath",
                    com.kuronami.molta.registry.block.QuenchingBathBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.MetalCrystalGrowerBlock> METAL_CRYSTAL_GROWER =
            BLOCKS.registerBlock("metal_crystal_grower",
                    com.kuronami.molta.registry.block.MetalCrystalGrowerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.CoolingJacketBlock> COOLING_JACKET =
            BLOCKS.registerBlock("cooling_jacket",
                    com.kuronami.molta.registry.block.CoolingJacketBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.SubterraneanBoreBlock> SUBTERRANEAN_BORE =
            BLOCKS.registerBlock("subterranean_bore",
                    com.kuronami.molta.registry.block.SubterraneanBoreBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<com.kuronami.molta.registry.block.CastIronVaultBlock> CAST_IRON_VAULT =
            BLOCKS.registerBlock("cast_iron_vault",
                    com.kuronami.molta.registry.block.CastIronVaultBlock::new,
                    metalProps(Blocks.IRON_BLOCK));

    public static final DeferredBlock<com.kuronami.molta.registry.block.SteamDynamoBlock> STEAM_DYNAMO =
            BLOCKS.registerBlock("steam_dynamo",
                    com.kuronami.molta.registry.block.SteamDynamoBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.CinderGoldFluidPipeBlock> CINDER_GOLD_FLUID_PIPE =
            BLOCKS.registerBlock("cinder_gold_fluid_pipe",
                    com.kuronami.molta.registry.block.CinderGoldFluidPipeBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion().forceSolidOn());

    public static final DeferredBlock<CopperPipeNozzleBlock> COPPER_PIPE_NOZZLE = BLOCKS.registerBlock(
            "copper_pipe_nozzle", CopperPipeNozzleBlock::new,
            metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.MagmaCoreControllerBlock> MAGMA_CORE_CONTROLLER =
            BLOCKS.registerBlock("magma_core_controller",
                    com.kuronami.molta.registry.block.MagmaCoreControllerBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 15 : 0));

    public static final DeferredBlock<com.kuronami.molta.registry.block.MagmaCorePortBlock> MAGMA_CORE_STEAM_PORT =
            BLOCKS.registerBlock("magma_core_steam_port",
                    p -> new com.kuronami.molta.registry.block.MagmaCorePortBlock(p,
                            com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity.Kind.STEAM),
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<com.kuronami.molta.registry.block.MagmaCorePortBlock> MAGMA_CORE_FLUID_PORT =
            BLOCKS.registerBlock("magma_core_fluid_port",
                    p -> new com.kuronami.molta.registry.block.MagmaCorePortBlock(p,
                            com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity.Kind.FLUID),
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<com.kuronami.molta.registry.block.MagmaCorePortBlock> MAGMA_CORE_FORGE_PORT =
            BLOCKS.registerBlock("magma_core_forge_port",
                    p -> new com.kuronami.molta.registry.block.MagmaCorePortBlock(p,
                            com.kuronami.molta.registry.blockentity.MagmaCorePortBlockEntity.Kind.FORGE),
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<com.kuronami.molta.registry.block.AnchorCoreBlock> ANCHOR_CORE =
            BLOCKS.registerBlock("anchor_core",
                    com.kuronami.molta.registry.block.AnchorCoreBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.SubterraneanRelayBlock> SUBTERRANEAN_RELAY =
            BLOCKS.registerBlock("subterranean_relay",
                    com.kuronami.molta.registry.block.SubterraneanRelayBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion());

    public static final DeferredBlock<com.kuronami.molta.registry.block.GreatForgePressBlock> GREAT_FORGE_PRESS =
            BLOCKS.registerBlock("great_forge_press",
                    com.kuronami.molta.registry.block.GreatForgePressBlock::new,
                    metalProps(Blocks.IRON_BLOCK).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<Block> CORE_ROD = registerMetalBlock("core_rod", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> CORE_REFLECTOR = registerMetalBlock("core_reflector", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> CORE_HEAT_PIPE = registerMetalBlock("core_heat_pipe", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> CORE_EXCHANGER = registerMetalBlock("core_exchanger", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> CORE_COOLANT_DUCT = registerMetalBlock("core_coolant_duct", Blocks.IRON_BLOCK);
    public static final DeferredBlock<Block> CORE_CATALYST_INJECTOR = registerMetalBlock("core_catalyst_injector", Blocks.IRON_BLOCK);

    public static final DeferredBlock<Block> CORE_ALLOY_BLOCK = registerStorageBlock("core_alloy_block");

    public static final net.minecraft.tags.TagKey<Block> PIPE_CONNECTABLE = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.BLOCK,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "pipe_connectable"));

    private ModBlocks() {
    }

    private static BlockBehaviour.Properties metalProps(Block base) {
        return BlockBehaviour.Properties.ofFullCopy(base)
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(5.0F, 6.0F);
    }

    private static DeferredBlock<Block> registerMetalBlock(String name, Block base) {
        return BLOCKS.registerBlock(name, Block::new, metalProps(base));
    }

    private static DeferredBlock<Block> registerStorageBlock(String name) {
        return BLOCKS.registerBlock(name, Block::new,
                metalProps(Blocks.IRON_BLOCK).requiresCorrectToolForDrops());
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
