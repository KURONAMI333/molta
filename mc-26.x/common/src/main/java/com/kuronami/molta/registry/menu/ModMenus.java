package com.kuronami.molta.registry.menu;

import com.kuronami.molta.Molta;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    public static final MoltaRegistry<MenuType<?>> MENUS =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<MenuType<SteamBoilerMenu>> STEAM_BOILER =
            MENUS.register("steam_boiler", () -> MoltaPlatform.get().createBlockPosMenuType(SteamBoilerMenu::new));

    public static final MoltaReg<MenuType<SteamCrusherMenu>> STEAM_CRUSHER =
            MENUS.register("steam_crusher", () -> MoltaPlatform.get().createBlockPosMenuType(SteamCrusherMenu::new));

    public static final MoltaReg<MenuType<SteamFurnaceMenu>> STEAM_FURNACE =
            MENUS.register("steam_furnace", () -> MoltaPlatform.get().createBlockPosMenuType(SteamFurnaceMenu::new));

    public static final MoltaReg<MenuType<SteamRollerMenu>> STEAM_ROLLER =
            MENUS.register("steam_roller", () -> MoltaPlatform.get().createBlockPosMenuType(SteamRollerMenu::new));

    public static final MoltaReg<MenuType<OreWasherMenu>> ORE_WASHER =
            MENUS.register("ore_washer", () -> MoltaPlatform.get().createBlockPosMenuType(OreWasherMenu::new));

    public static final MoltaReg<MenuType<SteamSawMenu>> STEAM_SAW =
            MENUS.register("steam_saw", () -> MoltaPlatform.get().createBlockPosMenuType(SteamSawMenu::new));

    public static final MoltaReg<MenuType<SteamPumpMenu>> STEAM_PUMP =
            MENUS.register("steam_pump", () -> MoltaPlatform.get().createBlockPosMenuType(SteamPumpMenu::new));

    public static final MoltaReg<MenuType<CrucibleMelterMenu>> CRUCIBLE_MELTER =
            MENUS.register("crucible_melter", () -> MoltaPlatform.get().createBlockPosMenuType(CrucibleMelterMenu::new));

    public static final MoltaReg<MenuType<AlloyMixerMenu>> ALLOY_MIXER =
            MENUS.register("alloy_mixer", () -> MoltaPlatform.get().createBlockPosMenuType(AlloyMixerMenu::new));

    public static final MoltaReg<MenuType<CastingStamperMenu>> CASTING_STAMPER =
            MENUS.register("casting_stamper", () -> MoltaPlatform.get().createBlockPosMenuType(CastingStamperMenu::new));

    public static final MoltaReg<MenuType<MagmaBoilerMenu>> MAGMA_BOILER =
            MENUS.register("magma_boiler", () -> MoltaPlatform.get().createBlockPosMenuType(MagmaBoilerMenu::new));

    public static final MoltaReg<MenuType<ItemFilterMenu>> ITEM_FILTER =
            MENUS.register("item_filter", () -> MoltaPlatform.get().createBlockPosMenuType(ItemFilterMenu::new));

    public static final MoltaReg<MenuType<FluidFilterMenu>> FLUID_FILTER =
            MENUS.register("fluid_filter", () -> MoltaPlatform.get().createBlockPosMenuType(FluidFilterMenu::new));

    public static final MoltaReg<MenuType<HighPressureBoilerMenu>> HIGH_PRESSURE_BOILER =
            MENUS.register("high_pressure_boiler", () -> MoltaPlatform.get().createBlockPosMenuType(HighPressureBoilerMenu::new));

    public static final MoltaReg<MenuType<DistillationAlembicMenu>> DISTILLATION_ALEMBIC =
            MENUS.register("distillation_alembic", () -> MoltaPlatform.get().createBlockPosMenuType(DistillationAlembicMenu::new));

    public static final MoltaReg<MenuType<SteamDigesterMenu>> STEAM_DIGESTER =
            MENUS.register("steam_digester", () -> MoltaPlatform.get().createBlockPosMenuType(SteamDigesterMenu::new));

    public static final MoltaReg<MenuType<QuenchingBathMenu>> QUENCHING_BATH =
            MENUS.register("quenching_bath", () -> MoltaPlatform.get().createBlockPosMenuType(QuenchingBathMenu::new));

    public static final MoltaReg<MenuType<SubterraneanBoreMenu>> SUBTERRANEAN_BORE =
            MENUS.register("subterranean_bore", () -> MoltaPlatform.get().createBlockPosMenuType(SubterraneanBoreMenu::new));

    public static final MoltaReg<MenuType<MagmaCoreMenu>> MAGMA_CORE =
            MENUS.register("magma_core", () -> MoltaPlatform.get().createBlockPosMenuType(MagmaCoreMenu::new));

    public static final MoltaReg<MenuType<GreatForgePressMenu>> GREAT_FORGE_PRESS =
            MENUS.register("great_forge_press", () -> MoltaPlatform.get().createBlockPosMenuType(GreatForgePressMenu::new));

    public static final MoltaReg<MenuType<LargeBronzeVaultMenu>> LARGE_BRONZE_VAULT =
            MENUS.register("large_bronze_vault", () -> MoltaPlatform.get().createBlockPosMenuType(LargeBronzeVaultMenu::new));

    public static final MoltaReg<MenuType<MetalCrateMenu>> METAL_CRATE =
            MENUS.register("metal_crate", () -> MoltaPlatform.get().createBlockPosMenuType(MetalCrateMenu::new));

    public static final MoltaReg<MenuType<SteamCrafterMenu>> STEAM_CRAFTER =
            MENUS.register("steam_crafter", () -> MoltaPlatform.get().createBlockPosMenuType(SteamCrafterMenu::new));

    public static final MoltaReg<MenuType<FluidBottlerMenu>> FLUID_BOTTLER =
            MENUS.register("fluid_bottler", () -> MoltaPlatform.get().createBlockPosMenuType(FluidBottlerMenu::new));

    public static final MoltaReg<MenuType<SteamDockMenu>> STEAM_DOCK =
            MENUS.register("steam_dock", () -> MoltaPlatform.get().createBlockPosMenuType(SteamDockMenu::new));

    public static final MoltaReg<MenuType<SteamHarvesterDockMenu>> STEAM_HARVESTER_DOCK =
            MENUS.register("steam_harvester_dock", () -> MoltaPlatform.get().createBlockPosMenuType(SteamHarvesterDockMenu::new));

    public static final MoltaReg<MenuType<SteamDronePortMenu>> STEAM_DRONE_PORT =
            MENUS.register("steam_drone_port", () -> MoltaPlatform.get().createBlockPosMenuType(SteamDronePortMenu::new));

    public static final MoltaReg<MenuType<SteamAutomatonMenu>> STEAM_AUTOMATON =
            MENUS.register("steam_automaton", () -> MoltaPlatform.get().createIntMenuType(SteamAutomatonMenu::new));

    private ModMenus() {
    }

    public static void registerAll(MoltaRegistrar<MenuType<?>> registrar) {
        MENUS.registerAll(registrar);
    }
}
