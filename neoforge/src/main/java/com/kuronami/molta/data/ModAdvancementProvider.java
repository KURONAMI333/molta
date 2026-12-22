package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.advancements.AdvancementProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

import javax.annotation.Nullable;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class ModAdvancementProvider extends AdvancementProvider {

    public ModAdvancementProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, List.of(ModAdvancementProvider::generate));
    }

    private static void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver) {
        AdvancementHolder root = save(saver, null, ModItems.SMITHING_HAMMER.get(), "root",
                ResourceLocation.withDefaultNamespace("textures/gui/advancements/backgrounds/stone.png"),
                AdvancementType.TASK, 0, false, false);
        AdvancementHolder castIron = save(saver, root, ModItems.CAST_IRON_INGOT.get(), "cast_iron",
                null, AdvancementType.TASK, 0, true, true);
        save(saver, root, ModItems.RAW_TIN.get(), "tin_and_lead",
                null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder waterAndPipes = save(saver, castIron, ModBlocks.WATER_INTAKE.get(),
                "water_and_pipes", null, AdvancementType.TASK, 0, true, true);
        save(saver, waterAndPipes, ModBlocks.CAST_IRON_TANK.get(), "variable_tank",
                null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder firstBoiler = save(saver, waterAndPipes, ModBlocks.STEAM_BOILER.get(),
                "first_boiler", null, AdvancementType.GOAL, 50, true, true);
        save(saver, firstBoiler, ModBlocks.STEAM_CRUSHER.get(), "steam_crusher",
                null, AdvancementType.TASK, 0, true, true);
        save(saver, firstBoiler, ModBlocks.STEAM_FURNACE.get(), "steam_furnace",
                null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder steamRoller = save(saver, firstBoiler, ModBlocks.STEAM_ROLLER.get(),
                "steam_roller", null, AdvancementType.TASK, 0, true, true);
        save(saver, steamRoller, ModBlocks.HEAVY_BLAST_DOOR.get(), "heavy_blast_door",
                null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder melter = save(saver, firstBoiler, ModBlocks.CRUCIBLE_MELTER.get(),
                "crucible_melter", null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder bronzeAlloy = save(saver, melter, ModItems.BRONZE_INGOT.get(),
                "bronze_alloy", null, AdvancementType.GOAL, 80, true, true);
        save(saver, bronzeAlloy, ModBlocks.STEAM_CRAFTER.get(), "steam_crafter",
                null, AdvancementType.TASK, 40, true, true);
        save(saver, bronzeAlloy, ModBlocks.STEAM_DRONE_PORT.get(), "drone_logistics",
                null, AdvancementType.GOAL, 100, true, true);
        save(saver, bronzeAlloy, ModBlocks.MAGMA_BOILER.get(), "magma_boiler",
                null, AdvancementType.TASK, 0, true, true);
        save(saver, firstBoiler, ModBlocks.ORE_WASHER.get(), "ore_washer",
                null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder backtank = save(saver, bronzeAlloy, ModItems.STEAM_BACKTANK.get(),
                "steam_backtank", null, AdvancementType.TASK, 0, true, true);
        save(saver, backtank, ModItems.STEAM_BUGGY.get(),
                "steam_buggy", null, AdvancementType.GOAL, 120, true, true);
        AdvancementHolder highPressure = save(saver, bronzeAlloy, ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                "high_pressure_boiler", null, AdvancementType.GOAL, 140, true, true);
        AdvancementHolder alembic = save(saver, highPressure, ModBlocks.DISTILLATION_ALEMBIC.get(),
                "distillation_alembic", null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder tantalum = save(saver, alembic, ModItems.TANTALUM_INGOT.get(),
                "tantalum", null, AdvancementType.GOAL, 150, true, true);
        save(saver, tantalum, ModBlocks.QUENCHING_BATH.get(), "quench_master",
                null, AdvancementType.GOAL, 120, true, true);
        AdvancementHolder nozzle = save(saver, tantalum, ModItems.COPPER_PIPE_NOZZLE.get(),
                "copper_pipe_nozzle", null, AdvancementType.TASK, 0, true, true);
        AdvancementHolder magmaCore = save(saver, nozzle, ModBlocks.MAGMA_CORE_CONTROLLER.get(),
                "magma_core", null, AdvancementType.GOAL, 180, true, true);
        AdvancementHolder moltanium = save(saver, magmaCore, ModItems.MOLTANIUM_INGOT.get(),
                "moltanium", null, AdvancementType.GOAL, 200, true, true);
        save(saver, moltanium, ModBlocks.GREAT_FORGE_PRESS.get(), "great_forge_press",
                null, AdvancementType.CHALLENGE, 350, true, true);
        save(saver, moltanium, ModItems.OVERPRESSURE_CHESTPLATE.get(), "overpressure_knight",
                null, AdvancementType.CHALLENGE, 400, true, true);
    }

    private static AdvancementHolder save(Consumer<AdvancementHolder> saver,
            @Nullable AdvancementHolder parent, ItemLike icon, String name,
            @Nullable ResourceLocation background, AdvancementType type, int experience,
            boolean showToast, boolean announce) {
        var builder = Advancement.Builder.advancement();
        if (parent != null) {
            builder.parent(parent);
        }
        if (experience > 0) {
            builder.rewards(AdvancementRewards.Builder.experience(experience));
        }
        return builder.display(icon,
                        Component.translatable("advancements.molta." + name + ".title"),
                        Component.translatable("advancements.molta." + name + ".description"),
                        background, type, showToast, announce, false)
                .addCriterion("has_" + name,
                        InventoryChangeTrigger.TriggerInstance.hasItems(icon))
                .save(saver, "molta:molta/" + name);
    }
}
