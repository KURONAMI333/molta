package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;

/** Client-side Jade tooltip lines for Molta entities. */
public class MoltaEntityComponentProvider implements IEntityComponentProvider {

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
            tooltip.add(Component.translatable("jade.molta.automaton_steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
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
            tooltip.add(Component.translatable("jade.molta.buggy_steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("jade.molta.buggy_reserve",
                    data.getInt("reserve"), data.getInt("reserve_capacity")));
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
        }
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
