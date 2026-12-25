package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public class MoltaBlockComponentProvider implements IBlockComponentProvider {

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "components");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null || data.isEmpty() || !data.contains("kind")) {
            return;
        }
        String kind = data.getString("kind");
        boolean hideSteamPressure = wearingGoggles();
        addPressureGate(tooltip, data);
        if ("boiler".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("pressure_drum".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("crusher".equals(kind) || "furnace".equals(kind) || "roller".equals(kind)
                || "forge_press".equals(kind) || "processing".equals(kind)
                || "steam_crafter".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("melter".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.molten_output",
                    data.getInt("molten"), data.getInt("molten_capacity")));
        } else if ("mixer".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.input_a",
                    data.getInt("input_a"), data.getInt("input_a_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.input_b",
                    data.getInt("input_b"), data.getInt("input_b_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.molten_output",
                    data.getInt("molten"), data.getInt("molten_capacity")));
        } else if ("assembler".equals(kind) || "saw".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("washer".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("pump".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("pumped"), data.getInt("pumped_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("stamper".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.molten",
                    data.getInt("molten"), data.getInt("molten_capacity")));
        } else if ("waste_heat".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("charging_stand".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
        } else if ("aux".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
        } else if ("filter".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.mode", data.getInt("mode")));
        } else if ("tank".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.size",
                    data.getInt("width"), data.getInt("height")));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("fluid"), data.getInt("capacity")));
        } else if ("intake".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("fluid"), data.getInt("capacity")));
        } else if ("whistle".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.whistle_mode",
                    data.getInt("mode")));
            tooltip.add(Component.translatable("tooltip.molta.cooldown",
                    data.getInt("cooldown")));
        } else if ("high_pressure_boiler".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.mode", data.getInt("mode")));
        } else if ("distillation_alembic".equals(kind) || "quenching_bath".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.input",
                    data.getInt("input"), data.getInt("input_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.output",
                    data.getInt("output"), data.getInt("output_capacity")));
        } else if ("subterranean_bore".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            String drill = data.getString("drill");
            tooltip.add(Component.translatable("tooltip.molta.drill",
                    drill.isEmpty() ? Component.translatable("tooltip.molta.none")
                            : Component.translatable(
                                    net.minecraft.core.registries.BuiltInRegistries.ITEM
                                            .get(ResourceLocation.parse(drill)).getDescriptionId())));
            tooltip.add(Component.translatable("tooltip.molta.bedrock_band",
                    Component.translatable(data.getInt("bedrock_band") == 1
                            ? "tooltip.molta.yes" : "tooltip.molta.no")));
        } else if ("cooling_jacket".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.coolant",
                    data.getInt("coolant"), data.getInt("coolant_capacity")));
        } else if ("magma_core".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.core_temperature",
                    data.getInt("temperature")));
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.fuel",
                    data.getInt("blaze"), data.getInt("blaze_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.coolant",
                    data.getInt("coolant"), data.getInt("coolant_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.superheated_steam",
                    data.getInt("output"), data.getInt("output_capacity")));
            if (data.getInt("scram") > 0) {
                tooltip.add(Component.translatable("tooltip.molta.cooldown", data.getInt("scram")));
            }
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
        } else if ("large_bronze_vault".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.slots",
                    data.getInt("used"), data.getInt("total")));
        } else if ("large_bronze_tank".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("fluid"), data.getInt("capacity")));
        } else if ("copper_pipe_nozzle".equals(kind)) {
            String[] modes = {
                    "tooltip.molta.nozzle_mode_blaze",
                    "tooltip.molta.nozzle_mode_steam",
                    "tooltip.molta.nozzle_mode_superheated",
                    "tooltip.molta.nozzle_mode_growth",
                    "tooltip.molta.nozzle_mode_healing",
                    "tooltip.molta.nozzle_mode_molten"
            };
            int mode = data.getInt("mode");
            Component modeName = mode >= 0 && mode < modes.length
                    ? Component.translatable(modes[mode]) : Component.translatable("tooltip.molta.fluid",
                            data.getInt("fluid"), data.getInt("capacity"));
            tooltip.add(Component.translatable("tooltip.molta.nozzle", modeName));
            if (mode >= 0 && mode < modes.length) {
                tooltip.add(Component.translatable("tooltip.molta.fluid",
                        data.getInt("fluid"), data.getInt("capacity")));
            }
        } else if ("anchor".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.chunks", data.getInt("chunks")));
        } else if ("relay".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable(data.getInt("linked") == 1
                    ? "tooltip.molta.linked" : "tooltip.molta.unlinked"));
            if (data.getInt("linked") == 1) {
                tooltip.add(Component.translatable("tooltip.molta.mode",
                        Component.translatable("SEND".equals(data.getString("relay_mode"))
                                ? "tooltip.molta.relay_send" : "tooltip.molta.relay_receive")));
            }
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("fluid"), data.getInt("fluid_capacity")));
        } else if ("pressure_gauge".equals(kind)) {
            if (!hideSteamPressure) {
                addBoost(tooltip, data, false, "pressure_bar");
            }
            if (data.getInt("fill_pct") > 0) {
                tooltip.add(Component.translatable("tooltip.molta.remaining", data.getInt("fill_pct")));
            }
        } else if ("pressure_regulator".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.pressure_set",
                    String.format(java.util.Locale.ROOT, "%.1f", data.getDouble("target_bar"))));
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
                    data.getInt("cargo"), data.getInt("cargo_capacity")));
            tooltip.add(Component.translatable(data.getInt("linked") == 1
                    ? "tooltip.molta.linked" : "tooltip.molta.unlinked"));
        } else if ("fluid_bottler".equals(kind)) {
            addSteam(tooltip, data, hideSteamPressure);
            addBoost(tooltip, data, hideSteamPressure);
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("fluid"), data.getInt("fluid_capacity")));
        } else if ("door".equals(kind)) {
            Component state = Component.translatable(data.getBoolean("open")
                    ? "tooltip.molta.open" : "tooltip.molta.closed");
            Component mode = Component.translatable(data.getBoolean("auto")
                    ? "tooltip.molta.auto" : "tooltip.molta.manual");
            tooltip.add(Component.translatable("tooltip.molta.door", state, mode));
        }
    }

    /** Recipe pressure window warning while the current pressure blocks processing. */
    private static void addPressureGate(ITooltip tooltip, CompoundTag data) {
        String gate = data.getString("pressure_gate");
        if (gate.isEmpty() || "OK".equals(gate)) {
            return;
        }
        String range = com.kuronami.molta.logic.SteamPressureLogic.formatPressureRequirement(
                data.getFloat("required_min_bar"), data.getFloat("required_max_bar"));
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
        double bar = data.getDouble(barKey);
        double multiplier = data.contains("pressure_multiplier") && "pressure_bar".equals(barKey)
                ? data.getDouble("pressure_multiplier")
                : com.kuronami.molta.logic.SteamPressureLogic.speedMultiplier(bar,
                        com.kuronami.molta.logic.SteamPressureLogic.Profile.HEAVY, false);
        tooltip.add(Component.translatable("tooltip.molta.pressure_boost",
                String.format(java.util.Locale.ROOT, "%.1f", bar),
                String.format(java.util.Locale.ROOT, "%.1f", multiplier)));
    }

    /** Fluid name plus amount for open-fluid blocks (trough, spout). */
    private static void addFluidLine(ITooltip tooltip, CompoundTag data) {
        String id = data.getString("fluid_id");
        Component name = id.isEmpty() ? Component.translatable("tooltip.molta.none")
                : com.kuronami.molta.transfer.MoltaTransfer.get().getFluidDisplayName(
                        new com.kuronami.molta.transfer.MoltaFluidStack(
                                net.minecraft.core.registries.BuiltInRegistries.FLUID
                                        .get(ResourceLocation.parse(id)), 1000));
        tooltip.add(Component.translatable("tooltip.molta.fluid_line", name,
                data.getInt("fluid"), data.getInt("fluid_capacity")));
    }

    /** Steam amount row; suppressed while the goggles HUD already shows it. */
    private static void addSteam(ITooltip tooltip, CompoundTag data, boolean suppressed) {
        if (!suppressed) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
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
