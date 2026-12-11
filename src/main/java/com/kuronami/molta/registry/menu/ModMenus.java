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

    private ModMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
