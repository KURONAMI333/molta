package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public class MoltaBlockComponentProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return Identifier.fromNamespaceAndPath(Molta.MODID, "components");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null || data.isEmpty() || !data.contains("kind")) {
            return;
        }
        String kind = data.getStringOr("kind", "");
        boolean hideSteamPressure = wearingGoggles();
        addPressureGate(tooltip, data);
        if ("boiler".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getIntOr("water", 0), data.getIntOr("water_capacity", 0)));
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
        } else if ("pressure_drum".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("crusher".equals(kind) || "furnace".equals(kind) || "roller".equals(kind)
                || "forge_press".equals(kind) || "processing".equals(kind)
                || "steam_crafter".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
        } else if ("melter".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
            tooltip.add(Component.translatable("tooltip.molta.molten_output",
                    data.getIntOr("molten", 0), data.getIntOr("molten_capacity", 0)));
        } else if ("mixer".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
            tooltip.add(Component.translatable("tooltip.molta.input_a",
                    data.getIntOr("input_a", 0), data.getIntOr("input_a_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.input_b",
                    data.getIntOr("input_b", 0), data.getIntOr("input_b_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.molten_output",
                    data.getIntOr("molten", 0), data.getIntOr("molten_capacity", 0)));
        } else if ("assembler".equals(kind) || "saw".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
        } else if ("washer".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getIntOr("water", 0), data.getIntOr("water_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
        } else if ("pump".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getIntOr("pumped", 0), data.getIntOr("pumped_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
        } else if ("stamper".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
            tooltip.add(Component.translatable("tooltip.molta.molten",
                    data.getIntOr("molten", 0), data.getIntOr("molten_capacity", 0)));
        } else if ("waste_heat".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getIntOr("water", 0), data.getIntOr("water_capacity", 0)));
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("charging_stand".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("aux".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
        } else if ("filter".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.mode", data.getIntOr("mode", 0)));
        } else if ("tank".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.size",
                    data.getIntOr("width", 0), data.getIntOr("height", 0)));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getIntOr("fluid", 0), data.getIntOr("capacity", 0)));
        } else if ("intake".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getIntOr("fluid", 0), data.getIntOr("capacity", 0)));
        } else if ("whistle".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.whistle_mode",
                    data.getIntOr("mode", 0)));
            tooltip.add(Component.translatable("tooltip.molta.cooldown",
                    data.getIntOr("cooldown", 0)));
        } else if ("high_pressure_boiler".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getIntOr("water", 0), data.getIntOr("water_capacity", 0)));
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.mode", data.getIntOr("mode", 0)));
        } else if ("distillation_alembic".equals(kind) || "quenching_bath".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
            tooltip.add(Component.translatable("tooltip.molta.input",
                    data.getIntOr("input", 0), data.getIntOr("input_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.output",
                    data.getIntOr("output", 0), data.getIntOr("output_capacity", 0)));
        } else if ("subterranean_bore".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
            String drill = data.getStringOr("drill", "");
            tooltip.add(Component.translatable("tooltip.molta.drill",
                    drill.isEmpty() ? Component.translatable("tooltip.molta.none")
                            : Component.translatable(
                                    net.minecraft.core.registries.BuiltInRegistries.ITEM
                                            .get(Identifier.parse(drill))
                                            .map(holder -> holder.value().getDescriptionId())
                                            .orElse(drill))));
            tooltip.add(Component.translatable("tooltip.molta.bedrock_band",
                    Component.translatable(data.getIntOr("bedrock_band", 0) == 1
                            ? "tooltip.molta.yes" : "tooltip.molta.no")));
        } else if ("cooling_jacket".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.coolant",
                    data.getIntOr("coolant", 0), data.getIntOr("coolant_capacity", 0)));
        } else if ("magma_core".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.core_temperature",
                    data.getIntOr("temperature", 0)));
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getIntOr("water", 0), data.getIntOr("water_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.fuel",
                    data.getIntOr("blaze", 0), data.getIntOr("blaze_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.coolant",
                    data.getIntOr("coolant", 0), data.getIntOr("coolant_capacity", 0)));
            tooltip.add(Component.translatable("tooltip.molta.superheated_steam",
                    data.getIntOr("output", 0), data.getIntOr("output_capacity", 0)));
            if (data.getIntOr("scram", 0) > 0) {
                tooltip.add(Component.translatable("tooltip.molta.cooldown", data.getIntOr("scram", 0)));
            }
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
        } else if ("large_bronze_vault".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.slots",
                    data.getIntOr("used", 0), data.getIntOr("total", 0)));
        } else if ("large_bronze_tank".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getIntOr("fluid", 0), data.getIntOr("capacity", 0)));
        } else if ("copper_pipe_nozzle".equals(kind)) {
            String[] modes = {
                    "tooltip.molta.nozzle_mode_blaze",
                    "tooltip.molta.nozzle_mode_steam",
                    "tooltip.molta.nozzle_mode_superheated",
                    "tooltip.molta.nozzle_mode_growth",
                    "tooltip.molta.nozzle_mode_healing",
                    "tooltip.molta.nozzle_mode_molten"
            };
            int mode = data.getIntOr("mode", 0);
            Component modeName = mode >= 0 && mode < modes.length
                    ? Component.translatable(modes[mode]) : Component.translatable("tooltip.molta.fluid",
                            data.getIntOr("fluid", 0), data.getIntOr("capacity", 0));
            tooltip.add(Component.translatable("tooltip.molta.nozzle", modeName));
            if (mode >= 0 && mode < modes.length) {
                tooltip.add(Component.translatable("tooltip.molta.fluid",
                        data.getIntOr("fluid", 0), data.getIntOr("capacity", 0)));
            }
        } else if ("anchor".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.chunks", data.getIntOr("chunks", 0)));
        } else if ("relay".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable(data.getIntOr("linked", 0) == 1
                    ? "tooltip.molta.linked" : "tooltip.molta.unlinked"));
            if (data.getIntOr("linked", 0) == 1) {
                tooltip.add(Component.translatable("tooltip.molta.mode",
                        Component.translatable("SEND".equals(data.getStringOr("relay_mode", ""))
                                ? "tooltip.molta.relay_send" : "tooltip.molta.relay_receive")));
            }
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getIntOr("fluid", 0), data.getIntOr("fluid_capacity", 0)));
        } else if ("pressure_gauge".equals(kind)) {
            if (!hideSteamPressure) {
                addBoost(tooltip, data, false, "pressure_bar");
            }
            if (data.getIntOr("fill_pct", 0) > 0) {
                tooltip.add(Component.translatable("tooltip.molta.remaining", data.getIntOr("fill_pct", 0)));
            }
        } else if ("pressure_regulator".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.pressure_set",
                    String.format(java.util.Locale.ROOT, "%.1f", data.getDoubleOr("target_bar", 0.0))));
            if (!hideSteamPressure) {
                addBoost(tooltip, data, false, "current_bar");
            }
        } else if ("molten_trough".equals(kind) || "molten_spout".equals(kind)) {
            addFluidLine(tooltip, data);
        } else if ("steam_breaker".equals(kind) || "steam_placer".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("steam_dock".equals(kind) || "steam_harvester_dock".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("steam_drone_port".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getIntOr("cargo", 0), data.getIntOr("cargo_capacity", 0)));
            tooltip.add(Component.translatable(data.getIntOr("linked", 0) == 1
                    ? "tooltip.molta.linked" : "tooltip.molta.unlinked"));
        } else if ("fluid_bottler".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getIntOr("progress_pct", 0) + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getIntOr("bellows", 0)));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getIntOr("fluid", 0), data.getIntOr("fluid_capacity", 0)));
        } else if ("door".equals(kind)) {
            Component state = Component.translatable(data.getBooleanOr("open", false)
                    ? "tooltip.molta.open" : "tooltip.molta.closed");
            Component mode = Component.translatable(data.getBooleanOr("auto", false)
                    ? "tooltip.molta.auto" : "tooltip.molta.manual");
            tooltip.add(Component.translatable("tooltip.molta.door", state, mode));
        }
    }

    /** Recipe pressure window warning while the current pressure blocks processing. */
    private static void addPressureGate(ITooltip tooltip, CompoundTag data) {
        String gate = data.getStringOr("pressure_gate", "");
        if (gate.isEmpty() || "OK".equals(gate)) {
            return;
        }
        String range = com.kuronami.molta.logic.SteamPressureLogic.formatPressureRequirement(
                data.getFloatOr("required_min_bar", 0.0F), data.getFloatOr("required_max_bar", 0.0F));
        if ("TOO_LOW".equals(gate)) {
            tooltip.add(Component.translatable("tooltip.molta.pressure_too_low", range));
        } else if ("TOO_HIGH".equals(gate)) {
            tooltip.add(Component.translatable("tooltip.molta.pressure_too_high", range));
        }
    }

    /** Pressure row with the shared band multiplier, e.g. {@code 6.4 BAR x1.3}. */
    private static void addBoost(ITooltip tooltip, CompoundTag data, boolean suppressed) {
        addBoost(tooltip, data, suppressed, "pressure_bar");
    }

    private static void addBoost(ITooltip tooltip, CompoundTag data, boolean suppressed, String barKey) {
        if (suppressed) {
            return;
        }
        double bar = data.getDoubleOr(barKey, 0.0);
        double multiplier = data.contains("pressure_multiplier") && "pressure_bar".equals(barKey)
                ? data.getDoubleOr("pressure_multiplier", 0.0)
                : com.kuronami.molta.logic.SteamPressureLogic.speedMultiplier(bar,
                        com.kuronami.molta.logic.SteamPressureLogic.Profile.HEAVY, false);
        tooltip.add(Component.translatable("tooltip.molta.pressure_boost",
                String.format(java.util.Locale.ROOT, "%.1f", bar),
                String.format(java.util.Locale.ROOT, "%.1f", multiplier)));
    }

    /** Fluid name plus amount for open-fluid blocks (trough, spout). */
    private static void addFluidLine(ITooltip tooltip, CompoundTag data) {
        String id = data.getStringOr("fluid_id", "");
        Component name = id.isEmpty() ? Component.translatable("tooltip.molta.none")
                : com.kuronami.molta.transfer.MoltaTransfer.get().getFluidDisplayName(
                        new com.kuronami.molta.transfer.MoltaFluidStack(
                                net.minecraft.core.registries.BuiltInRegistries.FLUID
                                        .get(Identifier.parse(id))
                                        .map(holder -> holder.value())
                                        .orElse(net.minecraft.world.level.material.Fluids.EMPTY),
                                1000));
        tooltip.add(Component.translatable("tooltip.molta.fluid_line", name,
                data.getIntOr("fluid", 0), data.getIntOr("fluid_capacity", 0)));
    }

    /** Steam amount row; suppressed while the goggles HUD already shows it. */
    private static void addSteam(ITooltip tooltip, CompoundTag data, boolean suppressed) {
        if (!suppressed) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getIntOr("steam", 0), data.getIntOr("steam_capacity", 0)));
        }
    }

    /** True while the local player wears goggles (client tooltip only). */
    private static boolean wearingGoggles() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null) {
            return false;
        }
        ItemStack head = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
        return head != null && head.getItem() instanceof com.kuronami.molta.item.DwarvenGogglesItem;
    }
}
