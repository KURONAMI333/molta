package com.kuronami.molta.data;

import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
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
                false, false);
        AdvancementHolder castIron = save(saver, root, ModItems.CAST_IRON_INGOT.get(), "cast_iron",
                null, true, true);
        save(saver, root, ModItems.RAW_TIN.get(), "tin_and_lead", null, true, true);
        AdvancementHolder waterAndPipes = save(saver, castIron, ModBlocks.WATER_INTAKE.get(),
                "water_and_pipes", null, true, true);
        save(saver, waterAndPipes, ModBlocks.CAST_IRON_TANK.get(), "variable_tank", null, true, true);
        AdvancementHolder firstBoiler = save(saver, waterAndPipes, ModBlocks.STEAM_BOILER.get(),
                "first_boiler", null, true, true);
        save(saver, firstBoiler, ModBlocks.STEAM_CRUSHER.get(), "steam_crusher", null, true, true);
        save(saver, firstBoiler, ModBlocks.STEAM_FURNACE.get(), "steam_furnace", null, true, true);
        AdvancementHolder steamRoller = save(saver, firstBoiler, ModBlocks.STEAM_ROLLER.get(),
                "steam_roller", null, true, true);
        save(saver, steamRoller, ModBlocks.HEAVY_BLAST_DOOR.get(), "heavy_blast_door", null, true, true);
        AdvancementHolder melter = save(saver, firstBoiler, ModBlocks.CRUCIBLE_MELTER.get(),
                "crucible_melter", null, true, true);
        AdvancementHolder bronzeAlloy = save(saver, melter, ModItems.BRONZE_INGOT.get(),
                "bronze_alloy", null, true, true);
        save(saver, bronzeAlloy, ModBlocks.MAGMA_BOILER.get(), "magma_boiler", null, true, true);
        save(saver, firstBoiler, ModBlocks.ORE_WASHER.get(), "ore_washer", null, true, true);
        AdvancementHolder backtank = save(saver, bronzeAlloy, ModItems.STEAM_BACKTANK.get(),
                "steam_backtank", null, true, true);
        AdvancementHolder buggy = save(saver, backtank, ModItems.STEAM_BUGGY.get(),
                "steam_buggy", null, true, true);
        save(saver, buggy, ModBlocks.STEAM_LIFT_CONTROLLER.get(), "steam_lift", null, true, true);
        AdvancementHolder highPressure = save(saver, bronzeAlloy, ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                "high_pressure_boiler", null, true, true);
        AdvancementHolder alembic = save(saver, highPressure, ModBlocks.DISTILLATION_ALEMBIC.get(),
                "distillation_alembic", null, true, true);
        AdvancementHolder tempered = save(saver, alembic, ModItems.TEMPERED_BLACKSTEEL_INGOT.get(),
                "tempered_blacksteel", null, true, true);
        AdvancementHolder nozzle = save(saver, tempered, ModItems.COPPER_PIPE_NOZZLE.get(),
                "copper_pipe_nozzle", null, true, true);
        AdvancementHolder magmaCore = save(saver, nozzle, ModBlocks.MAGMA_CORE_CONTROLLER.get(),
                "magma_core", null, true, true);
        AdvancementHolder coreAlloy = save(saver, magmaCore, ModItems.CORE_ALLOY_INGOT.get(),
                "core_alloy", null, true, true);
        save(saver, coreAlloy, ModBlocks.GREAT_FORGE_PRESS.get(), "great_forge_press", null, true, true);
    }

    private static AdvancementHolder save(Consumer<AdvancementHolder> saver,
            @Nullable AdvancementHolder parent, ItemLike icon, String name,
            @Nullable ResourceLocation background, boolean showToast, boolean announce) {
        var builder = Advancement.Builder.advancement();
        if (parent != null) {
            builder.parent(parent);
        }
        return builder.display(icon,
                        Component.translatable("advancements.molta." + name + ".title"),
                        Component.translatable("advancements.molta." + name + ".description"),
                        background, AdvancementType.TASK, showToast, announce, false)
                .addCriterion("has_" + name,
                        InventoryChangeTrigger.TriggerInstance.hasItems(icon))
                .save(saver, "molta:molta/" + name);
    }
}
