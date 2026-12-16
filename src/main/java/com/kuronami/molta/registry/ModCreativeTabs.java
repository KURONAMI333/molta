package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Molta.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MOLTA_TAB =
            CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.molta.main"))
                    .icon(() -> new ItemStack(ModItems.SMITHING_HAMMER.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.ENGINEERS_MANUAL.get());
                        // Tier 1: Steam Factory
                        output.accept(ModItems.SMITHING_HAMMER.get());
                        output.accept(ModItems.WATER_INTAKE.get());
                        output.accept(ModItems.STEAM_BOILER.get());
                        output.accept(ModItems.CAST_IRON_FLUID_PIPE.get());
                        output.accept(ModItems.CAST_IRON_ITEM_PIPE.get());
                        output.accept(ModItems.COPPER_VALVE.get());
                        output.accept(ModItems.PRESSURE_GAUGE.get());
                        output.accept(ModItems.PRESSURE_REGULATOR.get());
                        output.accept(ModItems.CAST_IRON_TANK.get());
                        output.accept(ModItems.PRESSURE_DRUM.get());
                        output.accept(ModItems.SAFETY_RELIEF_VALVE.get());
                        output.accept(ModItems.MOLTEN_TROUGH.get());
                        output.accept(ModItems.MOLTEN_SPOUT.get());
                        output.accept(ModItems.STEAM_CONDENSER.get());
                        output.accept(ModItems.STEAM_CRUSHER.get());
                        output.accept(ModItems.STEAM_FURNACE.get());
                        output.accept(ModItems.STEAM_ROLLER.get());
                        output.accept(ModItems.COPPER_BELLOWS.get());
                        output.accept(ModItems.GAUGE_DIAL.get());
                        output.accept(ModItems.STEAM_SAVER_VALVE.get());
                        output.accept(ModItems.AUTO_EJECT_GEAR.get());

                        // Tier 2: Molten Foundry, mid-game machines and dwarven gear
                        output.accept(ModItems.CRUCIBLE_MELTER.get());
                        output.accept(ModItems.ALLOY_MIXER.get());
                        output.accept(ModItems.CASTING_STAMPER.get());
                        output.accept(ModItems.INGOT_CAST.get());
                        output.accept(ModItems.PLATE_CAST.get());
                        output.accept(ModItems.GEAR_CAST.get());
                        output.accept(ModItems.ROD_CAST.get());
                        output.accept(ModItems.NUGGET_CAST.get());
                        output.accept(ModItems.MAGMA_BOILER.get());
                        output.accept(ModItems.WASTE_HEAT_BOILER.get());
                        output.accept(ModItems.AUXILIARY_BURNER.get());
                        output.accept(ModItems.SIDE_PORT.get());
                        output.accept(ModItems.BRONZE_FLUID_PIPE.get());
                        output.accept(ModItems.BRONZE_ITEM_PIPE.get());
                        output.accept(ModItems.FLUID_FILTER.get());
                        output.accept(ModItems.ITEM_FILTER.get());
                        output.accept(ModItems.STEAM_ASSEMBLER.get());
                        output.accept(ModItems.ORE_WASHER.get());
                        output.accept(ModItems.STEAM_SAW.get());
                        output.accept(ModItems.STEAM_PUMP.get());
                        output.accept(ModItems.BYPRODUCT_SIEVE.get());
                        output.accept(ModItems.OVERPRESSURE_CORE.get());
                        output.accept(ModItems.STEAM_CHARGING_STAND.get());
                        output.accept(ModItems.STEAM_BACKTANK.get());
                        output.accept(ModItems.DWARVEN_GOGGLES_HELMET.get());
                        output.accept(ModItems.DWARVEN_GREAVES.get());
                        output.accept(ModItems.DWARVEN_BOOTS.get());
                        output.accept(ModItems.OVERPRESSURE_GOGGLES_HELMET.get());
                        output.accept(ModItems.OVERPRESSURE_CHESTPLATE.get());
                        output.accept(ModItems.OVERPRESSURE_LEGGINGS.get());
                        output.accept(ModItems.OVERPRESSURE_BOOTS.get());
                        output.accept(ModItems.STEAM_GRAPPLE.get());
                        output.accept(ModItems.HIGH_PRESSURE_GRAPPLE.get());
                        output.accept(ModItems.SEISMIC_SONAR_HAMMER.get());
                        output.accept(ModItems.STEAM_PILE_HAMMER.get());
                        output.accept(ModItems.STEAM_BUGGY.get());
                        output.accept(ModItems.STEAM_AUTOMATON_CORE.get());
                        output.accept(ModItems.AUTOMATON_STOKER_SHOVEL.get());
                        output.accept(ModItems.AUTOMATON_PORTER_HARNESS.get());
                        output.accept(ModItems.AUTOMATON_DRILL_ARM.get());
                        output.accept(ModItems.AUTOMATON_BRASS_BUCKLER.get());
                        output.accept(ModItems.CORE_AUTOMATON_UPGRADE.get());

                        // Tier 3: Superheated, magma core and endgame
                        output.accept(ModItems.HIGH_PRESSURE_BOILER_CONTROLLER.get());
                        output.accept(ModItems.HIGH_PRESSURE_BOILER_VENT.get());
                        output.accept(ModItems.DISTILLATION_ALEMBIC.get());
                        output.accept(ModItems.QUENCHING_BATH.get());
                        output.accept(ModItems.METAL_CRYSTAL_GROWER.get());
                        output.accept(ModItems.COOLING_JACKET.get());
                        output.accept(ModItems.SUBTERRANEAN_BORE.get());
                        output.accept(ModItems.CAST_IRON_VAULT.get());
                        output.accept(ModItems.STEAM_DYNAMO.get());
                        output.accept(ModItems.CINDER_GOLD_FLUID_PIPE.get());
                        output.accept(ModItems.COPPER_PIPE_NOZZLE.get());
                        output.accept(ModItems.HANDHELD_NOZZLE.get());
                        output.accept(ModItems.MAGMA_CORE_CONTROLLER.get());
                        output.accept(ModItems.MAGMA_CORE_STEAM_PORT.get());
                        output.accept(ModItems.MAGMA_CORE_FLUID_PORT.get());
                        output.accept(ModItems.MAGMA_CORE_FORGE_PORT.get());
                        output.accept(ModItems.CORE_ROD.get());
                        output.accept(ModItems.CORE_REFLECTOR.get());
                        output.accept(ModItems.CORE_HEAT_PIPE.get());
                        output.accept(ModItems.CORE_EXCHANGER.get());
                        output.accept(ModItems.CORE_COOLANT_DUCT.get());
                        output.accept(ModItems.CORE_CATALYST_INJECTOR.get());
                        output.accept(ModItems.ANCHOR_CORE.get());
                        output.accept(ModItems.SUBTERRANEAN_RELAY.get());
                        output.accept(ModItems.GREAT_FORGE_PRESS.get());
                        output.accept(ModItems.PRECISION_REGULATOR.get());
                        output.accept(ModItems.PARALLEL_CHAMBER.get());
                        output.accept(ModItems.BUGGY_SUPERCHARGER.get());
                        output.accept(ModItems.BUGGY_DRILL_MODULE.get());
                        output.accept(ModItems.BUGGY_TANK_MODULE.get());
                        output.accept(ModItems.BUGGY_SONAR_TOWER.get());

                        // Dwarven workshop architecture and gimmicks
                        output.accept(ModItems.CAST_IRON_CASING.get());
                        output.accept(ModItems.BRONZE_CASING.get());
                        output.accept(ModItems.BLACKSTEEL_CASING.get());
                        output.accept(ModItems.FORGED_PILLAR.get());
                        output.accept(ModItems.GILDED_FORGE_TILES.get());
                        output.accept(ModItems.GILDED_FORGE_TILES_STAIRS.get());
                        output.accept(ModItems.GILDED_FORGE_TILES_SLAB.get());
                        output.accept(ModItems.EMBER_GRATE.get());
                        output.accept(ModItems.BRASS_SCONCE.get());
                        output.accept(ModItems.STEAM_VENT_GRATE.get());
                        output.accept(ModItems.CARVED_DWARVEN_KEYSTONE.get());
                        output.accept(ModItems.RIVETED_CAST_IRON_PLATE.get());
                        output.accept(ModItems.RIVETED_CAST_IRON_PLATE_STAIRS.get());
                        output.accept(ModItems.RIVETED_CAST_IRON_PLATE_SLAB.get());
                        output.accept(ModItems.RIVETED_CAST_IRON_PLATE_WALL.get());
                        output.accept(ModItems.CAST_IRON_GRATE.get());
                        output.accept(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS.get());
                        output.accept(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_STAIRS.get());
                        output.accept(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_SLAB.get());
                        output.accept(ModItems.COPPER_TRIMMED_DEEPSLATE_BRICKS_WALL.get());
                        output.accept(ModItems.DECORATIVE_CHIMNEY.get());
                        output.accept(ModItems.FORGED_GLASS.get());
                        output.accept(ModItems.STEAM_LANTERN.get());
                        output.accept(ModItems.HEAVY_BLAST_DOOR.get());
                        output.accept(ModItems.STEAM_LIFT_CONTROLLER.get());
                        output.accept(ModItems.STEAM_LIFT_RAIL.get());
                        output.accept(ModItems.STEAM_LIFT_CALL_BUTTON.get());
                        output.accept(ModItems.CAMO_PISTON_PANEL.get());
                        output.accept(ModItems.STEAM_WHISTLE.get());

                        // Materials and buckets
                        output.accept(ModItems.TIN_ORE.get());
                        output.accept(ModItems.DEEPSLATE_TIN_ORE.get());
                        output.accept(ModItems.LEAD_ORE.get());
                        output.accept(ModItems.DEEPSLATE_LEAD_ORE.get());
                        output.accept(ModItems.RAW_TIN.get());
                        output.accept(ModItems.RAW_LEAD.get());
                        output.accept(ModItems.CAST_IRON_INGOT.get());
                        output.accept(ModItems.TIN_INGOT.get());
                        output.accept(ModItems.LEAD_INGOT.get());
                        output.accept(ModItems.BRONZE_INGOT.get());
                        output.accept(ModItems.CINDER_GOLD_INGOT.get());
                        output.accept(ModItems.HOT_STEEL_INGOT.get());
                        output.accept(ModItems.TEMPERED_BLACKSTEEL_INGOT.get());
                        output.accept(ModItems.QUENCHED_PILE_HEAD.get());
                        output.accept(ModItems.QUENCHED_ARMOR_PLATE.get());
                        output.accept(ModItems.QUENCHED_DRILL_BIT.get());
                        output.accept(ModItems.CORE_ALLOY_INGOT.get());
                        output.accept(ModItems.CAST_IRON_NUGGET.get());
                        output.accept(ModItems.TIN_NUGGET.get());
                        output.accept(ModItems.LEAD_NUGGET.get());
                        output.accept(ModItems.COPPER_NUGGET.get());
                        output.accept(ModItems.BRONZE_NUGGET.get());
                        output.accept(ModItems.CINDER_GOLD_NUGGET.get());
                        output.accept(ModItems.TEMPERED_BLACKSTEEL_NUGGET.get());
                        output.accept(ModItems.CAST_IRON_DUST.get());
                        output.accept(ModItems.IRON_DUST.get());
                        output.accept(ModItems.COPPER_DUST.get());
                        output.accept(ModItems.GOLD_DUST.get());
                        output.accept(ModItems.TIN_DUST.get());
                        output.accept(ModItems.LEAD_DUST.get());
                        output.accept(ModItems.BRONZE_DUST.get());
                        output.accept(ModItems.CINDER_GOLD_DUST.get());
                        output.accept(ModItems.COAL_DUST.get());
                        output.accept(ModItems.WASHED_IRON_DUST.get());
                        output.accept(ModItems.WASHED_COPPER_DUST.get());
                        output.accept(ModItems.WASHED_GOLD_DUST.get());
                        output.accept(ModItems.WASHED_TIN_DUST.get());
                        output.accept(ModItems.WASHED_LEAD_DUST.get());
                        output.accept(ModItems.SAWDUST.get());
                        output.accept(ModItems.CAST_IRON_PLATE.get());
                        output.accept(ModItems.IRON_PLATE.get());
                        output.accept(ModItems.COPPER_PLATE.get());
                        output.accept(ModItems.GOLD_PLATE.get());
                        output.accept(ModItems.TIN_PLATE.get());
                        output.accept(ModItems.LEAD_PLATE.get());
                        output.accept(ModItems.BRONZE_PLATE.get());
                        output.accept(ModItems.CINDER_GOLD_PLATE.get());
                        output.accept(ModItems.TEMPERED_BLACKSTEEL_PLATE.get());
                        output.accept(ModItems.CORE_ALLOY_PLATE.get());
                        output.accept(ModItems.CAST_IRON_GEAR.get());
                        output.accept(ModItems.IRON_GEAR.get());
                        output.accept(ModItems.COPPER_GEAR.get());
                        output.accept(ModItems.TIN_GEAR.get());
                        output.accept(ModItems.LEAD_GEAR.get());
                        output.accept(ModItems.BRONZE_GEAR.get());
                        output.accept(ModItems.CINDER_GOLD_GEAR.get());
                        output.accept(ModItems.TEMPERED_BLACKSTEEL_GEAR.get());
                        output.accept(ModItems.RAW_TIN_BLOCK.get());
                        output.accept(ModItems.RAW_LEAD_BLOCK.get());
                        output.accept(ModItems.CAST_IRON_BLOCK.get());
                        output.accept(ModItems.TIN_BLOCK.get());
                        output.accept(ModItems.LEAD_BLOCK.get());
                        output.accept(ModItems.BRONZE_BLOCK.get());
                        output.accept(ModItems.CINDER_GOLD_BLOCK.get());
                        output.accept(ModItems.TEMPERED_BLACKSTEEL_BLOCK.get());
                        output.accept(ModItems.CORE_ALLOY_BLOCK.get());
                        output.accept(ModItems.STEAM_BUCKET.get());
                        output.accept(ModItems.SUPERHEATED_STEAM_BUCKET.get());
                        output.accept(ModItems.EXHAUST_STEAM_BUCKET.get());
                        output.accept(ModItems.CONDENSATE_WATER_BUCKET.get());
                        for (String distilled : ModFluids.DISTILLED) {
                            output.accept(ModItems.distilledBucket(distilled).get());
                        }
                        for (String metal : ModBlocks.METALS) {
                            if (ModBlocks.isMetalPresent(parameters.holders(), metal)) {
                                output.accept(ModItems.moltenBucket(metal).get());
                            }
                        }
                    })
                    .build());

    private ModCreativeTabs() {
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
