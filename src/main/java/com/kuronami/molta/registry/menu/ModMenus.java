package com.kuronami.molta.registry.menu;

import com.kuronami.molta.Molta;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.MENU, Molta.MODID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamBoilerMenu>>
            STEAM_BOILER = MENUS.register("steam_boiler", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamBoilerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamCrusherMenu>>
            STEAM_CRUSHER = MENUS.register("steam_crusher", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamCrusherMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamFurnaceMenu>>
            STEAM_FURNACE = MENUS.register("steam_furnace", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamFurnaceMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamRollerMenu>>
            STEAM_ROLLER = MENUS.register("steam_roller", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamRollerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamAssemblerMenu>>
            STEAM_ASSEMBLER = MENUS.register("steam_assembler", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamAssemblerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<OreWasherMenu>>
            ORE_WASHER = MENUS.register("ore_washer", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new OreWasherMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamSawMenu>>
            STEAM_SAW = MENUS.register("steam_saw", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamSawMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamPumpMenu>>
            STEAM_PUMP = MENUS.register("steam_pump", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamPumpMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<CrucibleMelterMenu>>
            CRUCIBLE_MELTER = MENUS.register("crucible_melter", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new CrucibleMelterMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<AlloyMixerMenu>>
            ALLOY_MIXER = MENUS.register("alloy_mixer", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new AlloyMixerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<CastingStamperMenu>>
            CASTING_STAMPER = MENUS.register("casting_stamper", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new CastingStamperMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<MagmaBoilerMenu>>
            MAGMA_BOILER = MENUS.register("magma_boiler", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new MagmaBoilerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<AuxiliaryBurnerMenu>>
            AUXILIARY_BURNER = MENUS.register("auxiliary_burner", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new AuxiliaryBurnerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<ItemFilterMenu>>
            ITEM_FILTER = MENUS.register("item_filter", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new ItemFilterMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<FluidFilterMenu>>
            FLUID_FILTER = MENUS.register("fluid_filter", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new FluidFilterMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<HighPressureBoilerMenu>>
            HIGH_PRESSURE_BOILER = MENUS.register("high_pressure_boiler", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new HighPressureBoilerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<DistillationAlembicMenu>>
            DISTILLATION_ALEMBIC = MENUS.register("distillation_alembic", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new DistillationAlembicMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<QuenchingBathMenu>>
            QUENCHING_BATH = MENUS.register("quenching_bath", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new QuenchingBathMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<MetalCrystalGrowerMenu>>
            METAL_CRYSTAL_GROWER = MENUS.register("metal_crystal_grower", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new MetalCrystalGrowerMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SubterraneanBoreMenu>>
            SUBTERRANEAN_BORE = MENUS.register("subterranean_bore", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SubterraneanBoreMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<SteamDynamoMenu>>
            STEAM_DYNAMO = MENUS.register("steam_dynamo", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new SteamDynamoMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<MagmaCoreMenu>>
            MAGMA_CORE = MENUS.register("magma_core", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new MagmaCoreMenu(windowId, playerInventory, pos);
                    }));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<GreatForgePressMenu>>
            GREAT_FORGE_PRESS = MENUS.register("great_forge_press", () -> IMenuTypeExtension.create(
                    (windowId, playerInventory, buf) -> {
                        BlockPos pos = buf.readBlockPos();
                        return new GreatForgePressMenu(windowId, playerInventory, pos);
                    }));

    private ModMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
