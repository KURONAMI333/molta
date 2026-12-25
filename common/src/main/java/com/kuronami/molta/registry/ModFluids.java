package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.bridge.MoltaFluidDef.Category;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Single loader-neutral source of truth for all 28 Molta fluids (56
 * {@link FlowingFluid} entries: 28 source + 28 flowing).
 *
 * <p>Each loader reads {@link #ALL_DEFS} to register its native fluid objects
 * and client rendering extensions, binding the {@link MoltaReg} handles declared
 * below.</p>
 */
public final class ModFluids {

    private static final ResourceLocation STEAM_STILL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_still");
    private static final ResourceLocation STEAM_FLOW =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_flow");
    private static final ResourceLocation DISTILLED_STILL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/distilled_fluid_still");
    private static final ResourceLocation DISTILLED_FLOW =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/distilled_fluid_flow");
    private static final ResourceLocation MOLTEN_STILL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/molten_metal_still");
    private static final ResourceLocation MOLTEN_FLOW =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/molten_metal_flow");

    private static final List<MoltaFluidDef> DEFS_BUILDER = new ArrayList<>();
    private static final Map<String, MoltaFluidDef> DEF_BY_ID = new LinkedHashMap<>();

    /** Distilled fluids produced by the distillation alembic and steam digester (placeable liquids). */
    public static final List<String> DISTILLED = List.of(
            "catalyst_oil", "coolant_fluid", "geothermal_fuel", "growth_mist", "healing_mist", "plant_oil");

    // ---- Steam gases (2) ----

    public static final MoltaFluidDef STEAM_DEF = define(
            "steam", -800, 420, 400, 0, 0xFFFFFFFF, STEAM_STILL, STEAM_FLOW, Category.STEAM,
            null, () -> ModItems.STEAM_BUCKET.get());
    public static final MoltaReg<FlowingFluid> STEAM = STEAM_DEF.source();
    public static final MoltaReg<FlowingFluid> STEAM_FLOWING = STEAM_DEF.flowing();

    public static final MoltaFluidDef SUPERHEATED_STEAM_DEF = define(
            "superheated_steam", -1000, 780, 400, 0, 0xE8FFE8C8, STEAM_STILL, STEAM_FLOW, Category.STEAM,
            null, () -> ModItems.SUPERHEATED_STEAM_BUCKET.get());
    public static final MoltaReg<FlowingFluid> SUPERHEATED_STEAM = SUPERHEATED_STEAM_DEF.source();
    public static final MoltaReg<FlowingFluid> SUPERHEATED_STEAM_FLOWING = SUPERHEATED_STEAM_DEF.flowing();

    // ---- Distilled liquids (5) ----

    public static final MoltaFluidDef CATALYST_OIL_DEF = defineDistilled("catalyst_oil", 900, 310, 0, 0xFF7B4CD8);
    public static final MoltaReg<FlowingFluid> CATALYST_OIL = CATALYST_OIL_DEF.source();
    public static final MoltaReg<FlowingFluid> CATALYST_OIL_FLOWING = CATALYST_OIL_DEF.flowing();

    public static final MoltaFluidDef COOLANT_FLUID_DEF = defineDistilled("coolant_fluid", 1050, 265, 0, 0xFF42C8E8);
    public static final MoltaReg<FlowingFluid> COOLANT_FLUID = COOLANT_FLUID_DEF.source();
    public static final MoltaReg<FlowingFluid> COOLANT_FLUID_FLOWING = COOLANT_FLUID_DEF.flowing();

    public static final MoltaFluidDef GEOTHERMAL_FUEL_DEF = defineDistilled("geothermal_fuel", 850, 600, 8, 0xFFE86818);
    public static final MoltaReg<FlowingFluid> GEOTHERMAL_FUEL = GEOTHERMAL_FUEL_DEF.source();
    public static final MoltaReg<FlowingFluid> GEOTHERMAL_FUEL_FLOWING = GEOTHERMAL_FUEL_DEF.flowing();

    public static final MoltaFluidDef GROWTH_MIST_DEF = defineDistilled("growth_mist", 950, 300, 0, 0xFF58D46A);
    public static final MoltaReg<FlowingFluid> GROWTH_MIST = GROWTH_MIST_DEF.source();
    public static final MoltaReg<FlowingFluid> GROWTH_MIST_FLOWING = GROWTH_MIST_DEF.flowing();

    public static final MoltaFluidDef HEALING_MIST_DEF = defineDistilled("healing_mist", 950, 300, 0, 0xFFE868A8);
    public static final MoltaReg<FlowingFluid> HEALING_MIST = HEALING_MIST_DEF.source();
    public static final MoltaReg<FlowingFluid> HEALING_MIST_FLOWING = HEALING_MIST_DEF.flowing();

    public static final MoltaFluidDef PLANT_OIL_DEF = defineDistilled("plant_oil", 920, 300, 0, 0xFFD4A024);
    public static final MoltaReg<FlowingFluid> PLANT_OIL = PLANT_OIL_DEF.source();
    public static final MoltaReg<FlowingFluid> PLANT_OIL_FLOWING = PLANT_OIL_DEF.flowing();

    // ---- Molten metals (21) ----

    public static final MoltaFluidDef MOLTEN_IRON_DEF = defineMolten("iron", 1400, 0xFFEE7C42);
    public static final MoltaReg<FlowingFluid> MOLTEN_IRON = MOLTEN_IRON_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_IRON_FLOWING = MOLTEN_IRON_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_COPPER_DEF = defineMolten("copper", 1200, 0xFFF28C48);
    public static final MoltaReg<FlowingFluid> MOLTEN_COPPER = MOLTEN_COPPER_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_COPPER_FLOWING = MOLTEN_COPPER_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_GOLD_DEF = defineMolten("gold", 1250, 0xFFFFD64E);
    public static final MoltaReg<FlowingFluid> MOLTEN_GOLD = MOLTEN_GOLD_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_GOLD_FLOWING = MOLTEN_GOLD_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_TIN_DEF = defineMolten("tin", 1200, 0xFFD4E0E8);
    public static final MoltaReg<FlowingFluid> MOLTEN_TIN = MOLTEN_TIN_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_TIN_FLOWING = MOLTEN_TIN_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_LEAD_DEF = defineMolten("lead", 1200, 0xFF9298BC);
    public static final MoltaReg<FlowingFluid> MOLTEN_LEAD = MOLTEN_LEAD_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_LEAD_FLOWING = MOLTEN_LEAD_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_CAST_IRON_DEF = defineMolten("cast_iron", 1450, 0xFF9C8680);
    public static final MoltaReg<FlowingFluid> MOLTEN_CAST_IRON = MOLTEN_CAST_IRON_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_CAST_IRON_FLOWING = MOLTEN_CAST_IRON_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_BRONZE_DEF = defineMolten("bronze", 1350, 0xFFB8BC76);
    public static final MoltaReg<FlowingFluid> MOLTEN_BRONZE = MOLTEN_BRONZE_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_BRONZE_FLOWING = MOLTEN_BRONZE_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_CINDER_GOLD_DEF = defineMolten("cinder_gold", 1350, 0xFFE84644);
    public static final MoltaReg<FlowingFluid> MOLTEN_CINDER_GOLD = MOLTEN_CINDER_GOLD_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_CINDER_GOLD_FLOWING = MOLTEN_CINDER_GOLD_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_TANTALUM_DEF = defineMolten("tantalum", 2200, 0xFF4A78B8);
    public static final MoltaReg<FlowingFluid> MOLTEN_TANTALUM = MOLTEN_TANTALUM_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_TANTALUM_FLOWING = MOLTEN_TANTALUM_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_PALLADIUM_DEF = defineMolten("palladium", 1850, 0xFFD4C8B2);
    public static final MoltaReg<FlowingFluid> MOLTEN_PALLADIUM = MOLTEN_PALLADIUM_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_PALLADIUM_FLOWING = MOLTEN_PALLADIUM_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_MOLTANIUM_DEF = defineMolten("moltanium", 2400, 0xFFFF5E2B);
    public static final MoltaReg<FlowingFluid> MOLTANIUM = MOLTEN_MOLTANIUM_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTANIUM_FLOWING = MOLTEN_MOLTANIUM_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_ZINC_DEF = defineMolten("zinc", 1200, 0xFFC0DACE);
    public static final MoltaReg<FlowingFluid> MOLTEN_ZINC = MOLTEN_ZINC_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_ZINC_FLOWING = MOLTEN_ZINC_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_SILVER_DEF = defineMolten("silver", 1250, 0xFFE4ECF6);
    public static final MoltaReg<FlowingFluid> MOLTEN_SILVER = MOLTEN_SILVER_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_SILVER_FLOWING = MOLTEN_SILVER_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_NICKEL_DEF = defineMolten("nickel", 1450, 0xFFD6D2B6);
    public static final MoltaReg<FlowingFluid> MOLTEN_NICKEL = MOLTEN_NICKEL_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_NICKEL_FLOWING = MOLTEN_NICKEL_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_ALUMINUM_DEF = defineMolten("aluminum", 1300, 0xFFDEE6EE);
    public static final MoltaReg<FlowingFluid> MOLTEN_ALUMINUM = MOLTEN_ALUMINUM_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_ALUMINUM_FLOWING = MOLTEN_ALUMINUM_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_OSMIUM_DEF = defineMolten("osmium", 1500, 0xFFA8CEEC);
    public static final MoltaReg<FlowingFluid> MOLTEN_OSMIUM = MOLTEN_OSMIUM_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_OSMIUM_FLOWING = MOLTEN_OSMIUM_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_BRASS_DEF = defineMolten("brass", 1350, 0xFFECB83E);
    public static final MoltaReg<FlowingFluid> MOLTEN_BRASS = MOLTEN_BRASS_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_BRASS_FLOWING = MOLTEN_BRASS_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_ELECTRUM_DEF = defineMolten("electrum", 1300, 0xFFF6E880);
    public static final MoltaReg<FlowingFluid> MOLTEN_ELECTRUM = MOLTEN_ELECTRUM_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_ELECTRUM_FLOWING = MOLTEN_ELECTRUM_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_INVAR_DEF = defineMolten("invar", 1450, 0xFFB8C6CE);
    public static final MoltaReg<FlowingFluid> MOLTEN_INVAR = MOLTEN_INVAR_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_INVAR_FLOWING = MOLTEN_INVAR_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_CONSTANTAN_DEF = defineMolten("constantan", 1350, 0xFFE28660);
    public static final MoltaReg<FlowingFluid> MOLTEN_CONSTANTAN = MOLTEN_CONSTANTAN_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_CONSTANTAN_FLOWING = MOLTEN_CONSTANTAN_DEF.flowing();

    public static final MoltaFluidDef MOLTEN_STEEL_DEF = defineMolten("steel", 1500, 0xFFD6DAE4);
    public static final MoltaReg<FlowingFluid> MOLTEN_STEEL = MOLTEN_STEEL_DEF.source();
    public static final MoltaReg<FlowingFluid> MOLTEN_STEEL_FLOWING = MOLTEN_STEEL_DEF.flowing();

    /** Unmodifiable single-source-of-truth list of all 28 Molta fluid definitions. */
    public static final List<MoltaFluidDef> ALL_DEFS = Collections.unmodifiableList(DEFS_BUILDER);

    private static final TagKey<Fluid> COMMON_STEAM_TAG = TagKey.create(
            Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "steam"));

    private ModFluids() {
    }

    private static MoltaFluidDef define(
            String id, int density, int temperature, int viscosity, int lightLevel, int tintArgb,
            ResourceLocation stillTex, ResourceLocation flowTex, Category category,
            @Nullable Supplier<LiquidBlock> blockSupplier,
            @Nullable Supplier<? extends Item> bucketSupplier) {
        MoltaReg<FlowingFluid> source = MoltaReg.deferred(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, id));
        MoltaReg<FlowingFluid> flowing = MoltaReg.deferred(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, id + "_flowing"));
        MoltaFluidDef def = new MoltaFluidDef(
                id, density, temperature, viscosity, lightLevel, tintArgb,
                stillTex, flowTex, category, source, flowing, blockSupplier, bucketSupplier);
        DEFS_BUILDER.add(def);
        DEF_BY_ID.put(id, def);
        return def;
    }

    private static MoltaFluidDef defineDistilled(String name, int density, int temperature,
            int lightLevel, int tintArgb) {
        return define(name, density, temperature, 1000, lightLevel, tintArgb,
                DISTILLED_STILL, DISTILLED_FLOW, Category.DISTILLED,
                () -> ModBlocks.distilledBlock(name).get(),
                () -> ModItems.distilledBucket(name).get());
    }

    private static MoltaFluidDef defineMolten(String metal, int temperature, int tintArgb) {
        return define("molten_" + metal, 3000, temperature, 4000, 12, tintArgb,
                MOLTEN_STILL, MOLTEN_FLOW, Category.MOLTEN,
                () -> ModBlocks.moltenBlock(metal).get(),
                () -> ModItems.moltenBucket(metal).get());
    }

    @Nullable
    public static MoltaFluidDef defFor(String id) {
        return DEF_BY_ID.get(id);
    }

    public static MoltaReg<FlowingFluid> sourceFor(String metal) {
        return switch (metal) {
            case "iron" -> MOLTEN_IRON;
            case "copper" -> MOLTEN_COPPER;
            case "gold" -> MOLTEN_GOLD;
            case "tin" -> MOLTEN_TIN;
            case "lead" -> MOLTEN_LEAD;
            case "cast_iron" -> MOLTEN_CAST_IRON;
            case "bronze" -> MOLTEN_BRONZE;
            case "cinder_gold" -> MOLTEN_CINDER_GOLD;
            case "tantalum" -> MOLTEN_TANTALUM;
            case "palladium" -> MOLTEN_PALLADIUM;
            case "moltanium" -> MOLTANIUM;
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

    public static MoltaReg<FlowingFluid> flowingFor(String metal) {
        return switch (metal) {
            case "iron" -> MOLTEN_IRON_FLOWING;
            case "copper" -> MOLTEN_COPPER_FLOWING;
            case "gold" -> MOLTEN_GOLD_FLOWING;
            case "tin" -> MOLTEN_TIN_FLOWING;
            case "lead" -> MOLTEN_LEAD_FLOWING;
            case "cast_iron" -> MOLTEN_CAST_IRON_FLOWING;
            case "bronze" -> MOLTEN_BRONZE_FLOWING;
            case "cinder_gold" -> MOLTEN_CINDER_GOLD_FLOWING;
            case "tantalum" -> MOLTEN_TANTALUM_FLOWING;
            case "palladium" -> MOLTEN_PALLADIUM_FLOWING;
            case "moltanium" -> MOLTANIUM_FLOWING;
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

    public static MoltaReg<FlowingFluid> sourceForDistilled(String name) {
        return switch (name) {
            case "catalyst_oil" -> CATALYST_OIL;
            case "coolant_fluid" -> COOLANT_FLUID;
            case "geothermal_fuel" -> GEOTHERMAL_FUEL;
            case "growth_mist" -> GROWTH_MIST;
            case "healing_mist" -> HEALING_MIST;
            case "plant_oil" -> PLANT_OIL;
            default -> throw new IllegalArgumentException(name);
        };
    }

    public static MoltaReg<FlowingFluid> flowingForDistilled(String name) {
        return switch (name) {
            case "catalyst_oil" -> CATALYST_OIL_FLOWING;
            case "coolant_fluid" -> COOLANT_FLUID_FLOWING;
            case "geothermal_fuel" -> GEOTHERMAL_FUEL_FLOWING;
            case "growth_mist" -> GROWTH_MIST_FLOWING;
            case "healing_mist" -> HEALING_MIST_FLOWING;
            case "plant_oil" -> PLANT_OIL_FLOWING;
            default -> throw new IllegalArgumentException(name);
        };
    }

    /** True when the stack holds steam in any form (normal or superheated, source or flowing). */
    public static boolean isAnySteam(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == STEAM.get()
                || fluid == STEAM_FLOWING.get()
                || fluid == SUPERHEATED_STEAM.get()
                || fluid == SUPERHEATED_STEAM_FLOWING.get()
                || stack.is(COMMON_STEAM_TAG);
    }
}
