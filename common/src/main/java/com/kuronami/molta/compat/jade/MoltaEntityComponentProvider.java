package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IDisplayHelper;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.ui.ProgressStyle;
import snownee.jade.util.FluidTextHelper;

import java.util.ArrayList;
import java.util.List;

/** Client-side Jade tooltip lines for Molta entities, using Jade's fluid bar for steam. */
public class MoltaEntityComponentProvider implements IEntityComponentProvider {
    private static final int RESERVE_BAR_TOP = 0xFFE08A2E;
    private static final int RESERVE_BAR_BOTTOM = 0xFFB85A18;

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "entity_components");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null || data.isEmpty() || !data.contains("kind")) {
            return;
        }
        String kind = data.getString("kind");
        if ("automaton".equals(kind)) {
            addSteamBar(tooltip, accessor, data.getInt("steam"), data.getInt("steam_capacity"));
            tooltip.add(Component.translatable("jade.molta.automaton_role",
                    Component.translatable(roleKey(data.getString("role")))));
            tooltip.add(Component.translatable("jade.molta.automaton_behavior",
                    Component.translatable(behaviorKey(data.getString("behavior")))));
            if (data.getBoolean("broken_dormant")) {
                tooltip.add(Component.translatable("jade.molta.automaton_broken"));
            } else if (data.getBoolean("dormant")) {
                tooltip.add(Component.translatable("jade.molta.automaton_dormant"));
            } else if (data.getBoolean("waiting")) {
                tooltip.add(Component.translatable("jade.molta.automaton_waiting"));
            }
        } else if ("buggy".equals(kind)) {
            addSteamBar(tooltip, accessor, data.getInt("steam"), data.getInt("steam_capacity"));
            addReserveBar(tooltip, data.getInt("reserve"), data.getInt("reserve_capacity"));
            List<Component> modules = new ArrayList<>();
            if (data.getBoolean("drill")) {
                modules.add(Component.translatable("jade.molta.module_drill"));
            }
            if (data.getBoolean("tank")) {
                modules.add(Component.translatable("jade.molta.module_tank"));
            }
            if (data.getBoolean("sonar")) {
                modules.add(Component.translatable("jade.molta.module_sonar"));
            }
            Component moduleList = modules.isEmpty()
                    ? Component.translatable("jade.molta.none")
                    : ComponentUtils.formatList(modules, Component.literal(", "));
            tooltip.add(Component.translatable("jade.molta.buggy_modules", moduleList));
        } else if ("dock_bot".equals(kind)) {
            addSteamBar(tooltip, accessor, data.getInt("steam"), data.getInt("steam_capacity"));
            if (data.getBoolean("waiting")) {
                tooltip.add(Component.translatable("jade.molta.automaton_waiting"));
            }
        }
    }

    /** Renders steam with the exact same white animated fluid bar Jade uses on Molta machines. */
    private static void addSteamBar(ITooltip tooltip, EntityAccessor accessor, int steam, int capacity) {
        if (capacity <= 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(steam, capacity));
        float ratio = clamped / (float) capacity;
        IElementHelper helper = IElementHelper.get();
        IThemeHelper theme = IThemeHelper.get();
        Component fluidName = theme.info(IDisplayHelper.get().stripColor(
                com.kuronami.molta.transfer.MoltaTransfer.get().getFluidDisplayName(
                        new com.kuronami.molta.transfer.MoltaFluidStack(ModFluids.STEAM.get(), 1000))));
        String currentText = FluidTextHelper.getUnicodeMillibuckets(clamped, true);
        Component amount = accessor.showDetails()
                ? Component.translatable("jade.fluid.with_capacity",
                        theme.info(currentText), FluidTextHelper.getUnicodeMillibuckets(capacity, true))
                : theme.info(currentText);
        Component label = Component.translatable("jade.fluid", fluidName, amount);
        ProgressStyle style = helper.progressStyle();
        if (clamped > 0) {
            style.overlay(helper.fluid(JadeFluidObject.of(ModFluids.STEAM.get(), clamped)));
        }
        tooltip.add(helper.progress(ratio, label, style, BoxStyle.getNestedBox(), true));
    }

    /** Renders the buggy's coal reserve as a warm-amber nested Jade bar matching the steam bar. */
    private static void addReserveBar(ITooltip tooltip, int reserve, int capacity) {
        if (capacity <= 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(reserve, capacity));
        float ratio = clamped / (float) capacity;
        IElementHelper helper = IElementHelper.get();
        Component label = Component.translatable("jade.molta.buggy_reserve", clamped, capacity);
        ProgressStyle style = helper.progressStyle().color(RESERVE_BAR_TOP, RESERVE_BAR_BOTTOM);
        tooltip.add(helper.progress(ratio, label, style, BoxStyle.getNestedBox(), true));
    }

    private static String roleKey(String role) {
        return switch (role == null ? "" : role) {
            case "guard" -> "jade.molta.role_guard";
            case "nozzle" -> "jade.molta.role_nozzle";
            case "hammer" -> "jade.molta.role_hammer";
            default -> "jade.molta.role_none";
        };
    }

    private static String behaviorKey(String behavior) {
        return switch (behavior == null ? "" : behavior) {
            case "follow" -> "jade.molta.behavior_follow";
            case "wait" -> "jade.molta.behavior_wait";
            default -> "jade.molta.behavior_guard";
        };
    }
}
