package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
        if ("boiler".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("pressure_drum".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
        } else if ("crusher".equals(kind) || "furnace".equals(kind) || "roller".equals(kind)
                || "forge_press".equals(kind) || "processing".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("melter".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.molten_output",
                    data.getInt("molten"), data.getInt("molten_capacity")));
        } else if ("mixer".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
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
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("washer".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("pump".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("pumped"), data.getInt("pumped_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
        } else if ("stamper".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.molten",
                    data.getInt("molten"), data.getInt("molten_capacity")));
        } else if ("waste_heat".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
        } else if ("charging_stand".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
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
        } else if ("lift".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.lift_height",
                    data.getInt("height")));
        } else if ("whistle".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.whistle_mode",
                    data.getInt("mode")));
            tooltip.add(Component.translatable("tooltip.molta.cooldown",
                    data.getInt("cooldown")));
        } else if ("camo".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.retracted",
                    data.getInt("retracted")));
        } else if ("high_pressure_boiler".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.mode", data.getInt("mode")));
        } else if ("distillation_alembic".equals(kind) || "quenching_bath".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.input",
                    data.getInt("input"), data.getInt("input_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.output",
                    data.getInt("output"), data.getInt("output_capacity")));
        } else if ("metal_crystal_grower".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            tooltip.add(Component.translatable("tooltip.molta.input",
                    data.getInt("input"), data.getInt("input_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.output",
                    data.getInt("output"), data.getInt("output_capacity")));
        } else if ("subterranean_bore".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
            tooltip.add(Component.translatable("tooltip.molta.bellows", data.getInt("bellows")));
            if (data.getInt("depleted") == 1) {
                tooltip.add(Component.translatable("tooltip.molta.depleted"));
            } else {
                tooltip.add(Component.translatable("tooltip.molta.remaining",
                        data.getInt("remaining_pct")));
            }
        } else if ("steam_dynamo".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.energy",
                    data.getInt("energy"), data.getInt("energy_capacity")));
        } else if ("cooling_jacket".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.coolant",
                    data.getInt("coolant"), data.getInt("coolant_capacity")));
        } else if ("magma_core".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.temperature",
                    data.getInt("temperature")));
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.fuel",
                    data.getInt("blaze"), data.getInt("blaze_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.coolant",
                    data.getInt("coolant"), data.getInt("coolant_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("catalyst"), data.getInt("catalyst_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.progress",
                    data.getInt("progress_pct") + "%"));
        } else if ("cast_iron_vault".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.slots",
                    data.getInt("used"), data.getInt("total")));
        } else if ("copper_pipe_nozzle".equals(kind)) {
            String[] modes = {
                    "tooltip.molta.nozzle_mode_blaze",
                    "tooltip.molta.nozzle_mode_steam",
                    "tooltip.molta.nozzle_mode_superheated",
                    "tooltip.molta.nozzle_mode_growth",
                    "tooltip.molta.nozzle_mode_healing"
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
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.chunks", data.getInt("chunks")));
        } else if ("relay".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable(data.getInt("linked") == 1
                    ? "tooltip.molta.linked" : "tooltip.molta.unlinked"));
            tooltip.add(Component.translatable("tooltip.molta.fluid",
                    data.getInt("fluid"), data.getInt("fluid_capacity")));
        } else if ("pressure_gauge".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.pressure",
                    String.format(java.util.Locale.ROOT, "%.1f", data.getDouble("pressure_bar"))));
        } else if ("pressure_regulator".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.pressure_set",
                    String.format(java.util.Locale.ROOT, "%.1f", data.getDouble("target_bar"))));
            tooltip.add(Component.translatable("tooltip.molta.pressure",
                    String.format(java.util.Locale.ROOT, "%.1f", data.getDouble("current_bar"))));
        } else if ("steam_condenser".equals(kind)) {
            tooltip.add(Component.translatable("tooltip.molta.steam",
                    data.getInt("steam"), data.getInt("steam_capacity")));
            tooltip.add(Component.translatable("tooltip.molta.water",
                    data.getInt("water"), data.getInt("water_capacity")));
        } else if ("door".equals(kind)) {
            Component state = Component.translatable(data.getBoolean("open")
                    ? "tooltip.molta.open" : "tooltip.molta.closed");
            Component mode = Component.translatable(data.getBoolean("auto")
                    ? "tooltip.molta.auto" : "tooltip.molta.manual");
            tooltip.add(Component.translatable("tooltip.molta.door", state, mode));
        }
    }
}
