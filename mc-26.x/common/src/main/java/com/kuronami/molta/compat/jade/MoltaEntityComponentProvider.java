package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.IDisplayHelper;
import snownee.jade.api.ui.JadeUI;
import snownee.jade.api.view.ProgressView;
import snownee.jade.util.FluidTextHelper;

import java.util.ArrayList;
import java.util.List;

/** Client-side Jade tooltip lines for Molta entities, using Jade's fluid bar for steam. */
public class MoltaEntityComponentProvider implements IEntityComponentProvider {
    private static final int RESERVE_BAR_TOP = 0xFFE08A2E;
    private static final int RESERVE_BAR_BOTTOM = 0xFFB85A18;

    @Override
    public Identifier getUid() {
        return Identifier.fromNamespaceAndPath(Molta.MODID, "entity_components");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null || data.isEmpty() || !data.contains("kind")) {
            return;
        }
        String kind = data.getStringOr("kind", "");
        if ("automaton".equals(kind)) {
            addSteamBar(tooltip, accessor, data.getIntOr("steam", 0), data.getIntOr("steam_capacity", 0));
            tooltip.add(Component.translatable("jade.molta.automaton_role",
                    Component.translatable(roleKey(data.getStringOr("role", "")))));
            tooltip.add(Component.translatable("jade.molta.automaton_behavior",
                    Component.translatable(behaviorKey(data.getStringOr("behavior", "")))));
            if (data.getBooleanOr("broken_dormant", false)) {
                tooltip.add(Component.translatable("jade.molta.automaton_broken"));
            } else if (data.getBooleanOr("dormant", false)) {
                tooltip.add(Component.translatable("jade.molta.automaton_dormant"));
            } else if (data.getBooleanOr("waiting", false)) {
                tooltip.add(Component.translatable("jade.molta.automaton_waiting"));
            }
        } else if ("buggy".equals(kind)) {
            addSteamBar(tooltip, accessor, data.getIntOr("steam", 0), data.getIntOr("steam_capacity", 0));
            addReserveBar(tooltip, data.getIntOr("reserve", 0), data.getIntOr("reserve_capacity", 0));
            List<Component> modules = new ArrayList<>();
            if (data.getBooleanOr("drill", false)) {
                modules.add(Component.translatable("jade.molta.module_drill"));
            }
            if (data.getBooleanOr("tank", false)) {
                modules.add(Component.translatable("jade.molta.module_tank"));
            }
            if (data.getBooleanOr("sonar", false)) {
                modules.add(Component.translatable("jade.molta.module_sonar"));
            }
            Component moduleList = modules.isEmpty()
                    ? Component.translatable("jade.molta.none")
                    : ComponentUtils.formatList(modules, Component.literal(", "));
            tooltip.add(Component.translatable("jade.molta.buggy_modules", moduleList));
        } else if ("dock_bot".equals(kind)) {
            addSteamBar(tooltip, accessor, data.getIntOr("steam", 0), data.getIntOr("steam_capacity", 0));
            if (data.getBooleanOr("waiting", false)) {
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
        IThemeHelper theme = IThemeHelper.get();
        Component fluidName = theme.info(IDisplayHelper.get().stripColor(
                com.kuronami.molta.transfer.MoltaTransfer.get().getFluidDisplayName(
                        new com.kuronami.molta.transfer.MoltaFluidStack(ModFluids.STEAM.get(), 1000))));
        Component currentText = FluidTextHelper.getMillibuckets(clamped, true);
        Component amount = accessor.showDetails()
                ? Component.translatable("jade.fluid.with_capacity",
                        theme.info(currentText), FluidTextHelper.getMillibuckets(capacity, true))
                : theme.info(currentText);
        Component label = Component.translatable("jade.fluid", fluidName, amount);
        Element overlay = JadeUI.fluid(JadeFluidObject.of(ModFluids.STEAM.get(), clamped));
        ProgressView view = new ProgressView(
                ProgressView.Part.of(ratio, overlay),
                label,
                JadeUI.progressStyle().canDecrease(true),
                BoxStyle.nestedBox());
        tooltip.add(JadeUI.progress(view));
    }

    /** Renders the buggy's coal reserve as a warm-amber nested Jade bar matching the steam bar. */
    private static void addReserveBar(ITooltip tooltip, int reserve, int capacity) {
        if (capacity <= 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(reserve, capacity));
        float ratio = clamped / (float) capacity;
        Component label = Component.translatable("jade.molta.buggy_reserve", clamped, capacity);
        ProgressView view = new ProgressView(
                ProgressView.Part.of(ratio, RESERVE_BAR_TOP),
                label,
                JadeUI.progressStyle().canDecrease(true),
                BoxStyle.nestedBox());
        tooltip.add(JadeUI.progress(view));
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
