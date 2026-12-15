package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.FLUID_TYPES, Molta.MODID);
    public static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, Molta.MODID);

    public static final DeferredHolder<FluidType, FluidType> STEAM_TYPE = FLUID_TYPES.register("steam",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + Molta.MODID + ".steam")
                    .density(-800)
                    .temperature(420)
                    .viscosity(400)
                    .canConvertToSource(false)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> STEAM =
            FLUIDS.register("steam", () -> new BaseFlowingFluid.Source(steamProperties()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> STEAM_FLOWING =
            FLUIDS.register("steam_flowing", () -> new BaseFlowingFluid.Flowing(steamProperties()));

    public static final DeferredHolder<FluidType, FluidType> SUPERHEATED_STEAM_TYPE = FLUID_TYPES.register("superheated_steam",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + Molta.MODID + ".superheated_steam")
                    .density(-1000)
                    .temperature(780)
                    .viscosity(400)
                    .canConvertToSource(false)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> SUPERHEATED_STEAM =
            FLUIDS.register("superheated_steam", () -> new BaseFlowingFluid.Source(superheatedSteamProperties()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> SUPERHEATED_STEAM_FLOWING =
            FLUIDS.register("superheated_steam_flowing", () -> new BaseFlowingFluid.Flowing(superheatedSteamProperties()));

    /** Spent steam leaving a processing machine; only the condenser accepts it. Never in {@code c:steam}. */
    public static final DeferredHolder<FluidType, FluidType> EXHAUST_STEAM_TYPE = FLUID_TYPES.register("exhaust_steam",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + Molta.MODID + ".exhaust_steam")
                    .density(-600)
                    .temperature(370)
                    .viscosity(450)
                    .canConvertToSource(false)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> EXHAUST_STEAM =
            FLUIDS.register("exhaust_steam", () -> new BaseFlowingFluid.Source(exhaustSteamProperties()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> EXHAUST_STEAM_FLOWING =
            FLUIDS.register("exhaust_steam_flowing", () -> new BaseFlowingFluid.Flowing(exhaustSteamProperties()));

    /** Preheated condensate produced by the condenser; boilers burn fuel 20% slower on it. */
    public static final DeferredHolder<FluidType, FluidType> CONDENSATE_WATER_TYPE = FLUID_TYPES.register("condensate_water",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + Molta.MODID + ".condensate_water")
                    .density(990)
                    .temperature(355)
                    .viscosity(900)
                    .canConvertToSource(false)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> CONDENSATE_WATER =
            FLUIDS.register("condensate_water", () -> new BaseFlowingFluid.Source(condensateWaterProperties()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> CONDENSATE_WATER_FLOWING =
            FLUIDS.register("condensate_water_flowing", () -> new BaseFlowingFluid.Flowing(condensateWaterProperties()));

    /** Distilled fluids produced by the distillation alembic (placeable liquids). */
    public static final java.util.List<String> DISTILLED = java.util.List.of(
            "catalyst_oil", "coolant_fluid", "blaze_fuel", "growth_mist", "healing_mist");

    public static final DeferredHolder<FluidType, FluidType> CATALYST_OIL_TYPE = registerDistilledType("catalyst_oil", 900, 310, 0);
    public static final DeferredHolder<FluidType, FluidType> COOLANT_FLUID_TYPE = registerDistilledType("coolant_fluid", 1050, 265, 0);
    public static final DeferredHolder<FluidType, FluidType> BLAZE_FUEL_TYPE = registerDistilledType("blaze_fuel", 850, 600, 8);
    public static final DeferredHolder<FluidType, FluidType> GROWTH_MIST_TYPE = registerDistilledType("growth_mist", 950, 300, 0);
    public static final DeferredHolder<FluidType, FluidType> HEALING_MIST_TYPE = registerDistilledType("healing_mist", 950, 300, 0);

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> CATALYST_OIL =
            FLUIDS.register("catalyst_oil", () -> new BaseFlowingFluid.Source(distilledProperties("catalyst_oil", CATALYST_OIL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> CATALYST_OIL_FLOWING =
            FLUIDS.register("catalyst_oil_flowing", () -> new BaseFlowingFluid.Flowing(distilledProperties("catalyst_oil", CATALYST_OIL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> COOLANT_FLUID =
            FLUIDS.register("coolant_fluid", () -> new BaseFlowingFluid.Source(distilledProperties("coolant_fluid", COOLANT_FLUID_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> COOLANT_FLUID_FLOWING =
            FLUIDS.register("coolant_fluid_flowing", () -> new BaseFlowingFluid.Flowing(distilledProperties("coolant_fluid", COOLANT_FLUID_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> BLAZE_FUEL =
            FLUIDS.register("blaze_fuel", () -> new BaseFlowingFluid.Source(distilledProperties("blaze_fuel", BLAZE_FUEL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> BLAZE_FUEL_FLOWING =
            FLUIDS.register("blaze_fuel_flowing", () -> new BaseFlowingFluid.Flowing(distilledProperties("blaze_fuel", BLAZE_FUEL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> GROWTH_MIST =
            FLUIDS.register("growth_mist", () -> new BaseFlowingFluid.Source(distilledProperties("growth_mist", GROWTH_MIST_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> GROWTH_MIST_FLOWING =
            FLUIDS.register("growth_mist_flowing", () -> new BaseFlowingFluid.Flowing(distilledProperties("growth_mist", GROWTH_MIST_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> HEALING_MIST =
            FLUIDS.register("healing_mist", () -> new BaseFlowingFluid.Source(distilledProperties("healing_mist", HEALING_MIST_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> HEALING_MIST_FLOWING =
            FLUIDS.register("healing_mist_flowing", () -> new BaseFlowingFluid.Flowing(distilledProperties("healing_mist", HEALING_MIST_TYPE)));

    public static final DeferredHolder<FluidType, FluidType> MOLTEN_IRON_TYPE = registerMetalType("iron", 1400);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_COPPER_TYPE = registerMetalType("copper", 1200);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_GOLD_TYPE = registerMetalType("gold", 1250);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_TIN_TYPE = registerMetalType("tin", 1200);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_LEAD_TYPE = registerMetalType("lead", 1200);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_CAST_IRON_TYPE = registerMetalType("cast_iron", 1450);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_BRONZE_TYPE = registerMetalType("bronze", 1350);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_CINDER_GOLD_TYPE = registerMetalType("cinder_gold", 1350);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_ZINC_TYPE = registerMetalType("zinc", 1200);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_SILVER_TYPE = registerMetalType("silver", 1250);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_NICKEL_TYPE = registerMetalType("nickel", 1450);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_ALUMINUM_TYPE = registerMetalType("aluminum", 1300);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_OSMIUM_TYPE = registerMetalType("osmium", 1500);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_BRASS_TYPE = registerMetalType("brass", 1350);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_ELECTRUM_TYPE = registerMetalType("electrum", 1300);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_INVAR_TYPE = registerMetalType("invar", 1450);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_CONSTANTAN_TYPE = registerMetalType("constantan", 1350);
    public static final DeferredHolder<FluidType, FluidType> MOLTEN_STEEL_TYPE = registerMetalType("steel", 1500);

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_IRON = FLUIDS.register("molten_iron", () -> new BaseFlowingFluid.Source(moltenProperties("iron", MOLTEN_IRON_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_IRON_FLOWING = FLUIDS.register("molten_iron_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("iron", MOLTEN_IRON_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_COPPER = FLUIDS.register("molten_copper", () -> new BaseFlowingFluid.Source(moltenProperties("copper", MOLTEN_COPPER_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_COPPER_FLOWING = FLUIDS.register("molten_copper_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("copper", MOLTEN_COPPER_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_GOLD = FLUIDS.register("molten_gold", () -> new BaseFlowingFluid.Source(moltenProperties("gold", MOLTEN_GOLD_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_GOLD_FLOWING = FLUIDS.register("molten_gold_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("gold", MOLTEN_GOLD_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_TIN = FLUIDS.register("molten_tin", () -> new BaseFlowingFluid.Source(moltenProperties("tin", MOLTEN_TIN_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_TIN_FLOWING = FLUIDS.register("molten_tin_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("tin", MOLTEN_TIN_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_LEAD = FLUIDS.register("molten_lead", () -> new BaseFlowingFluid.Source(moltenProperties("lead", MOLTEN_LEAD_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_LEAD_FLOWING = FLUIDS.register("molten_lead_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("lead", MOLTEN_LEAD_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_CAST_IRON = FLUIDS.register("molten_cast_iron", () -> new BaseFlowingFluid.Source(moltenProperties("cast_iron", MOLTEN_CAST_IRON_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_CAST_IRON_FLOWING = FLUIDS.register("molten_cast_iron_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("cast_iron", MOLTEN_CAST_IRON_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_BRONZE = FLUIDS.register("molten_bronze", () -> new BaseFlowingFluid.Source(moltenProperties("bronze", MOLTEN_BRONZE_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_BRONZE_FLOWING = FLUIDS.register("molten_bronze_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("bronze", MOLTEN_BRONZE_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_CINDER_GOLD = FLUIDS.register("molten_cinder_gold", () -> new BaseFlowingFluid.Source(moltenProperties("cinder_gold", MOLTEN_CINDER_GOLD_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_CINDER_GOLD_FLOWING = FLUIDS.register("molten_cinder_gold_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("cinder_gold", MOLTEN_CINDER_GOLD_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_ZINC = FLUIDS.register("molten_zinc", () -> new BaseFlowingFluid.Source(moltenProperties("zinc", MOLTEN_ZINC_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_ZINC_FLOWING = FLUIDS.register("molten_zinc_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("zinc", MOLTEN_ZINC_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_SILVER = FLUIDS.register("molten_silver", () -> new BaseFlowingFluid.Source(moltenProperties("silver", MOLTEN_SILVER_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_SILVER_FLOWING = FLUIDS.register("molten_silver_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("silver", MOLTEN_SILVER_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_NICKEL = FLUIDS.register("molten_nickel", () -> new BaseFlowingFluid.Source(moltenProperties("nickel", MOLTEN_NICKEL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_NICKEL_FLOWING = FLUIDS.register("molten_nickel_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("nickel", MOLTEN_NICKEL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_ALUMINUM = FLUIDS.register("molten_aluminum", () -> new BaseFlowingFluid.Source(moltenProperties("aluminum", MOLTEN_ALUMINUM_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_ALUMINUM_FLOWING = FLUIDS.register("molten_aluminum_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("aluminum", MOLTEN_ALUMINUM_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_OSMIUM = FLUIDS.register("molten_osmium", () -> new BaseFlowingFluid.Source(moltenProperties("osmium", MOLTEN_OSMIUM_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_OSMIUM_FLOWING = FLUIDS.register("molten_osmium_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("osmium", MOLTEN_OSMIUM_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_BRASS = FLUIDS.register("molten_brass", () -> new BaseFlowingFluid.Source(moltenProperties("brass", MOLTEN_BRASS_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_BRASS_FLOWING = FLUIDS.register("molten_brass_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("brass", MOLTEN_BRASS_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_ELECTRUM = FLUIDS.register("molten_electrum", () -> new BaseFlowingFluid.Source(moltenProperties("electrum", MOLTEN_ELECTRUM_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_ELECTRUM_FLOWING = FLUIDS.register("molten_electrum_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("electrum", MOLTEN_ELECTRUM_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_INVAR = FLUIDS.register("molten_invar", () -> new BaseFlowingFluid.Source(moltenProperties("invar", MOLTEN_INVAR_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_INVAR_FLOWING = FLUIDS.register("molten_invar_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("invar", MOLTEN_INVAR_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_CONSTANTAN = FLUIDS.register("molten_constantan", () -> new BaseFlowingFluid.Source(moltenProperties("constantan", MOLTEN_CONSTANTAN_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_CONSTANTAN_FLOWING = FLUIDS.register("molten_constantan_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("constantan", MOLTEN_CONSTANTAN_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> MOLTEN_STEEL = FLUIDS.register("molten_steel", () -> new BaseFlowingFluid.Source(moltenProperties("steel", MOLTEN_STEEL_TYPE)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> MOLTEN_STEEL_FLOWING = FLUIDS.register("molten_steel_flowing", () -> new BaseFlowingFluid.Flowing(moltenProperties("steel", MOLTEN_STEEL_TYPE)));

    private ModFluids() {
    }

    private static DeferredHolder<FluidType, FluidType> registerMetalType(String metal, int temperature) {
        return FLUID_TYPES.register("molten_" + metal,
                () -> new FluidType(FluidType.Properties.create()
                        .descriptionId("fluid." + Molta.MODID + ".molten_" + metal)
                        .density(3000)
                        .viscosity(4000)
                        .temperature(temperature)
                        .lightLevel(12)
                        .canConvertToSource(false)
                        .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                        .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    }

    private static BaseFlowingFluid.Properties moltenProperties(String metal,
            DeferredHolder<FluidType, FluidType> type) {
        return new BaseFlowingFluid.Properties(type, sourceFor(metal), flowingFor(metal))
                .block(() -> ModBlocks.moltenBlock(metal).get())
                .bucket(() -> ModItems.moltenBucket(metal).get());
    }

    public static DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> sourceFor(String metal) {
        return switch (metal) {
            case "iron" -> MOLTEN_IRON;
            case "copper" -> MOLTEN_COPPER;
            case "gold" -> MOLTEN_GOLD;
            case "tin" -> MOLTEN_TIN;
            case "lead" -> MOLTEN_LEAD;
            case "cast_iron" -> MOLTEN_CAST_IRON;
            case "bronze" -> MOLTEN_BRONZE;
            case "cinder_gold" -> MOLTEN_CINDER_GOLD;
            case "zinc" -> MOLTEN_ZINC;
            case "silver" -> MOLTEN_SILVER;
            case "nickel" -> MOLTEN_NICKEL;
            case "aluminum" -> MOLTEN_ALUMINUM;
            case "osmium" -> MOLTEN_OSMIUM;
            case "brass" -> MOLTEN_BRASS;
            case "electrum" -> MOLTEN_ELECTRUM;
            case "invar" -> MOLTEN_INVAR;
            case "constantan" -> MOLTEN_CONSTANTAN;
            case "steel" -> MOLTEN_STEEL;
            default -> throw new IllegalArgumentException(metal);
        };
    }

    public static DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> flowingFor(String metal) {
        return switch (metal) {
            case "iron" -> MOLTEN_IRON_FLOWING;
            case "copper" -> MOLTEN_COPPER_FLOWING;
            case "gold" -> MOLTEN_GOLD_FLOWING;
            case "tin" -> MOLTEN_TIN_FLOWING;
            case "lead" -> MOLTEN_LEAD_FLOWING;
            case "cast_iron" -> MOLTEN_CAST_IRON_FLOWING;
            case "bronze" -> MOLTEN_BRONZE_FLOWING;
            case "cinder_gold" -> MOLTEN_CINDER_GOLD_FLOWING;
            case "zinc" -> MOLTEN_ZINC_FLOWING;
            case "silver" -> MOLTEN_SILVER_FLOWING;
            case "nickel" -> MOLTEN_NICKEL_FLOWING;
            case "aluminum" -> MOLTEN_ALUMINUM_FLOWING;
            case "osmium" -> MOLTEN_OSMIUM_FLOWING;
            case "brass" -> MOLTEN_BRASS_FLOWING;
            case "electrum" -> MOLTEN_ELECTRUM_FLOWING;
            case "invar" -> MOLTEN_INVAR_FLOWING;
            case "constantan" -> MOLTEN_CONSTANTAN_FLOWING;
            case "steel" -> MOLTEN_STEEL_FLOWING;
            default -> throw new IllegalArgumentException(metal);
        };
    }

    private static BaseFlowingFluid.Properties steamProperties() {
        return new BaseFlowingFluid.Properties(STEAM_TYPE, STEAM, STEAM_FLOWING)
                .bucket(() -> ModItems.STEAM_BUCKET.get());
    }

    private static BaseFlowingFluid.Properties superheatedSteamProperties() {
        return new BaseFlowingFluid.Properties(SUPERHEATED_STEAM_TYPE, SUPERHEATED_STEAM, SUPERHEATED_STEAM_FLOWING)
                .bucket(() -> ModItems.SUPERHEATED_STEAM_BUCKET.get());
    }

    private static BaseFlowingFluid.Properties exhaustSteamProperties() {
        return new BaseFlowingFluid.Properties(EXHAUST_STEAM_TYPE, EXHAUST_STEAM, EXHAUST_STEAM_FLOWING)
                .bucket(() -> ModItems.EXHAUST_STEAM_BUCKET.get());
    }

    private static BaseFlowingFluid.Properties condensateWaterProperties() {
        return new BaseFlowingFluid.Properties(CONDENSATE_WATER_TYPE, CONDENSATE_WATER, CONDENSATE_WATER_FLOWING)
                .bucket(() -> ModItems.CONDENSATE_WATER_BUCKET.get());
    }

    private static DeferredHolder<FluidType, FluidType> registerDistilledType(String name, int density,
            int temperature, int lightLevel) {
        FluidType.Properties props = FluidType.Properties.create()
                .descriptionId("fluid." + Molta.MODID + "." + name)
                .density(density)
                .temperature(temperature)
                .canConvertToSource(false)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
        if (lightLevel > 0) {
            props.lightLevel(lightLevel);
        }
        return FLUID_TYPES.register(name, () -> new FluidType(props));
    }

    private static BaseFlowingFluid.Properties distilledProperties(String name,
            DeferredHolder<FluidType, FluidType> type) {
        return new BaseFlowingFluid.Properties(type, sourceForDistilled(name), flowingForDistilled(name))
                .block(() -> ModBlocks.distilledBlock(name).get())
                .bucket(() -> ModItems.distilledBucket(name).get());
    }

    public static DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> sourceForDistilled(String name) {
        return switch (name) {
            case "catalyst_oil" -> CATALYST_OIL;
            case "coolant_fluid" -> COOLANT_FLUID;
            case "blaze_fuel" -> BLAZE_FUEL;
            case "growth_mist" -> GROWTH_MIST;
            case "healing_mist" -> HEALING_MIST;
            default -> throw new IllegalArgumentException(name);
        };
    }

    public static DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> flowingForDistilled(String name) {
        return switch (name) {
            case "catalyst_oil" -> CATALYST_OIL_FLOWING;
            case "coolant_fluid" -> COOLANT_FLUID_FLOWING;
            case "blaze_fuel" -> BLAZE_FUEL_FLOWING;
            case "growth_mist" -> GROWTH_MIST_FLOWING;
            case "healing_mist" -> HEALING_MIST_FLOWING;
            default -> throw new IllegalArgumentException(name);
        };
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }
}
