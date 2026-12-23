package com.kuronami.molta.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.molta.Molta;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java JSON config stored at {@code <configDir>/molta.json}.
 * Zero external config-library dependency: works identically on NeoForge, Forge, and Fabric.
 * Getters safely return balanced defaults before {@link #load(Path)} is called.
 */
public final class MoltaConfig {
    public static final String FILE_NAME = "molta.json";

    public static final int DEFAULT_BOILER_OUTPUT_PERCENT = 100;
    public static final int DEFAULT_ANCHOR_RADIUS = 1;
    public static final int DEFAULT_BORE_STEAM_COST_PERCENT = 100;
    public static final int DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK = 16;
    public static final boolean DEFAULT_OVERPRESSURE_VENT_KNOCKBACK = true;
    public static final int DEFAULT_AUTOMATON_WORK_SPEED_PERCENT = 100;
    public static final boolean DEFAULT_AUTOMATON_MINER_ENABLED = true;
    public static final boolean DEFAULT_BUGGY_DRILL_ENABLED = true;
    public static final int DEFAULT_CORE_FORGING_TIME_PERCENT = 100;
    public static final boolean DEFAULT_TIN_ORE_ENABLED = true;
    public static final boolean DEFAULT_LEAD_ORE_ENABLED = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static volatile boolean loaded = false;
    private static volatile int steamBoilerOutputPercent = DEFAULT_BOILER_OUTPUT_PERCENT;
    private static volatile int waterIntakeRateMbPerTick = DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK;
    private static volatile boolean overpressureVentKnockback = DEFAULT_OVERPRESSURE_VENT_KNOCKBACK;
    private static volatile boolean anchorCoreEnabled = true;
    private static volatile int anchorCoreChunkRadius = DEFAULT_ANCHOR_RADIUS;
    private static volatile int subterraneanBoreSteamCostPercent = DEFAULT_BORE_STEAM_COST_PERCENT;
    private static volatile boolean magmaCoreScramEnabled = true;
    private static volatile boolean dwarvenOutpostAutomatonEnabled = true;
    private static volatile int automatonWorkSpeedPercent = DEFAULT_AUTOMATON_WORK_SPEED_PERCENT;
    private static volatile boolean automatonMinerEnabled = DEFAULT_AUTOMATON_MINER_ENABLED;
    private static volatile boolean buggyDrillEnabled = DEFAULT_BUGGY_DRILL_ENABLED;
    private static volatile int coreForgingTimePercent = DEFAULT_CORE_FORGING_TIME_PERCENT;
    private static volatile boolean tinOreEnabled = DEFAULT_TIN_ORE_ENABLED;
    private static volatile boolean leadOreEnabled = DEFAULT_LEAD_ORE_ENABLED;

    private MoltaConfig() {
    }

    /**
     * Loads {@code <configDir>/molta.json}, clamping out-of-range values and
     * writing back any missing defaults. Creates the file on first launch.
     */
    public static synchronized void load(Path configDir) {
        resetDefaults();
        if (configDir == null) {
            loaded = true;
            return;
        }
        Path file = configDir.resolve(FILE_NAME);
        boolean shouldWrite = true;
        if (Files.isRegularFile(file)) {
            try {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                JsonElement parsed = JsonParser.parseString(raw);
                if (parsed != null && parsed.isJsonObject()) {
                    applyJson(parsed.getAsJsonObject());
                } else {
                    Molta.LOGGER.warn("Molta config {} is not a JSON object; using defaults", file);
                    shouldWrite = false;
                }
            } catch (Exception e) {
                Molta.LOGGER.warn("Failed to read Molta config {}; using defaults: {}", file, e.getMessage());
                shouldWrite = false;
            }
        }
        loaded = true;
        if (shouldWrite) {
            try {
                Files.createDirectories(configDir);
                Files.writeString(file, GSON.toJson(toJsonObject()) + "\n", StandardCharsets.UTF_8);
            } catch (IOException e) {
                Molta.LOGGER.warn("Failed to write Molta config {}: {}", file, e.getMessage());
            }
        }
    }

    public static synchronized void resetDefaults() {
        loaded = false;
        steamBoilerOutputPercent = DEFAULT_BOILER_OUTPUT_PERCENT;
        waterIntakeRateMbPerTick = DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK;
        overpressureVentKnockback = DEFAULT_OVERPRESSURE_VENT_KNOCKBACK;
        anchorCoreEnabled = true;
        anchorCoreChunkRadius = DEFAULT_ANCHOR_RADIUS;
        subterraneanBoreSteamCostPercent = DEFAULT_BORE_STEAM_COST_PERCENT;
        magmaCoreScramEnabled = true;
        dwarvenOutpostAutomatonEnabled = true;
        automatonWorkSpeedPercent = DEFAULT_AUTOMATON_WORK_SPEED_PERCENT;
        automatonMinerEnabled = DEFAULT_AUTOMATON_MINER_ENABLED;
        buggyDrillEnabled = DEFAULT_BUGGY_DRILL_ENABLED;
        coreForgingTimePercent = DEFAULT_CORE_FORGING_TIME_PERCENT;
        tinOreEnabled = DEFAULT_TIN_ORE_ENABLED;
        leadOreEnabled = DEFAULT_LEAD_ORE_ENABLED;
    }

    public static boolean isLoaded() {
        return loaded;
    }

    /** Returns an immutable ordered map of all 14 config keys and their current Integer/Boolean values. */
    public static Map<String, Object> valuesSnapshot() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("steamBoilerOutputPercent", steamBoilerOutputPercent);
        map.put("waterIntakeRateMbPerTick", waterIntakeRateMbPerTick);
        map.put("overpressureVentKnockback", overpressureVentKnockback);
        map.put("anchorCoreEnabled", anchorCoreEnabled);
        map.put("anchorCoreChunkRadius", anchorCoreChunkRadius);
        map.put("subterraneanBoreSteamCostPercent", subterraneanBoreSteamCostPercent);
        map.put("magmaCoreScramEnabled", magmaCoreScramEnabled);
        map.put("dwarvenOutpostAutomatonEnabled", dwarvenOutpostAutomatonEnabled);
        map.put("automatonWorkSpeedPercent", automatonWorkSpeedPercent);
        map.put("automatonMinerEnabled", automatonMinerEnabled);
        map.put("buggyDrillEnabled", buggyDrillEnabled);
        map.put("coreForgingTimePercent", coreForgingTimePercent);
        map.put("tinOreEnabled", tinOreEnabled);
        map.put("leadOreEnabled", leadOreEnabled);
        return Collections.unmodifiableMap(map);
    }

    private static void applyJson(JsonObject obj) {
        steamBoilerOutputPercent = readInt(obj, "steamBoilerOutputPercent", DEFAULT_BOILER_OUTPUT_PERCENT, 25, 400);
        waterIntakeRateMbPerTick = readInt(obj, "waterIntakeRateMbPerTick", DEFAULT_WATER_INTAKE_RATE_MB_PER_TICK, 1, 256);
        overpressureVentKnockback = readBool(obj, "overpressureVentKnockback", DEFAULT_OVERPRESSURE_VENT_KNOCKBACK);
        anchorCoreEnabled = readBool(obj, "anchorCoreEnabled", true);
        anchorCoreChunkRadius = readInt(obj, "anchorCoreChunkRadius", DEFAULT_ANCHOR_RADIUS, 0, 3);
        subterraneanBoreSteamCostPercent = readInt(obj, "subterraneanBoreSteamCostPercent", DEFAULT_BORE_STEAM_COST_PERCENT, 25, 400);
        magmaCoreScramEnabled = readBool(obj, "magmaCoreScramEnabled", true);
        dwarvenOutpostAutomatonEnabled = readBool(obj, "dwarvenOutpostAutomatonEnabled", true);
        automatonWorkSpeedPercent = readInt(obj, "automatonWorkSpeedPercent", DEFAULT_AUTOMATON_WORK_SPEED_PERCENT, 25, 400);
        automatonMinerEnabled = readBool(obj, "automatonMinerEnabled", DEFAULT_AUTOMATON_MINER_ENABLED);
        buggyDrillEnabled = readBool(obj, "buggyDrillEnabled", DEFAULT_BUGGY_DRILL_ENABLED);
        coreForgingTimePercent = readInt(obj, "coreForgingTimePercent", DEFAULT_CORE_FORGING_TIME_PERCENT, 25, 400);
        tinOreEnabled = readBool(obj, "tinOreEnabled", DEFAULT_TIN_ORE_ENABLED);
        leadOreEnabled = readBool(obj, "leadOreEnabled", DEFAULT_LEAD_ORE_ENABLED);
    }

    private static JsonObject toJsonObject() {
        JsonObject obj = new JsonObject();
        obj.addProperty("steamBoilerOutputPercent", steamBoilerOutputPercent);
        obj.addProperty("waterIntakeRateMbPerTick", waterIntakeRateMbPerTick);
        obj.addProperty("overpressureVentKnockback", overpressureVentKnockback);
        obj.addProperty("anchorCoreEnabled", anchorCoreEnabled);
        obj.addProperty("anchorCoreChunkRadius", anchorCoreChunkRadius);
        obj.addProperty("subterraneanBoreSteamCostPercent", subterraneanBoreSteamCostPercent);
        obj.addProperty("magmaCoreScramEnabled", magmaCoreScramEnabled);
        obj.addProperty("dwarvenOutpostAutomatonEnabled", dwarvenOutpostAutomatonEnabled);
        obj.addProperty("automatonWorkSpeedPercent", automatonWorkSpeedPercent);
        obj.addProperty("automatonMinerEnabled", automatonMinerEnabled);
        obj.addProperty("buggyDrillEnabled", buggyDrillEnabled);
        obj.addProperty("coreForgingTimePercent", coreForgingTimePercent);
        obj.addProperty("tinOreEnabled", tinOreEnabled);
        obj.addProperty("leadOreEnabled", leadOreEnabled);
        return obj;
    }

    private static int readInt(JsonObject obj, String key, int def, int min, int max) {
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
            return def;
        }
        int val = el.getAsInt();
        return Math.max(min, Math.min(max, val));
    }

    private static boolean readBool(JsonObject obj, String key, boolean def) {
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isBoolean()) {
            return def;
        }
        return el.getAsBoolean();
    }

    public static int steamBoilerOutputPercent() {
        return steamBoilerOutputPercent;
    }

    public static boolean anchorCoreEnabled() {
        return anchorCoreEnabled;
    }

    public static int anchorCoreChunkRadius() {
        return anchorCoreChunkRadius;
    }

    public static int subterraneanBoreSteamCostPercent() {
        return subterraneanBoreSteamCostPercent;
    }

    public static boolean magmaCoreScramEnabled() {
        return magmaCoreScramEnabled;
    }

    public static boolean dwarvenOutpostAutomatonEnabled() {
        return dwarvenOutpostAutomatonEnabled;
    }

    public static int waterIntakeRateMbPerTick() {
        return waterIntakeRateMbPerTick;
    }

    public static boolean overpressureVentKnockback() {
        return overpressureVentKnockback;
    }

    public static int automatonWorkSpeedPercent() {
        return automatonWorkSpeedPercent;
    }

    public static boolean automatonMinerEnabled() {
        return automatonMinerEnabled;
    }

    public static boolean buggyDrillEnabled() {
        return buggyDrillEnabled;
    }

    public static int coreForgingTimePercent() {
        return coreForgingTimePercent;
    }

    public static boolean tinOreEnabled() {
        return tinOreEnabled;
    }

    public static boolean leadOreEnabled() {
        return leadOreEnabled;
    }

    /** Scales a boiler output amount by a percent. 100 returns the amount unchanged. */
    public static int scaleBoilerOutput(int baseMb, int percent) {
        if (baseMb <= 0) {
            return 0;
        }
        if (percent == 100) {
            return baseMb;
        }
        long scaled = (long) baseMb * percent / 100L;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, scaled));
    }

    public static int scaleBoilerOutput(int baseMb) {
        return scaleBoilerOutput(baseMb, steamBoilerOutputPercent());
    }

    /** Scales a duration in ticks by a percent: 100 keeps it, 25 makes it a quarter, 400 four times. */
    public static int scaleDurationPercent(int baseTicks, int percent) {
        if (baseTicks <= 0) {
            return 0;
        }
        int clampedPercent = Math.max(1, percent);
        if (clampedPercent == 100) {
            return baseTicks;
        }
        long scaled = (long) baseTicks * clampedPercent / 100L;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, scaled));
    }

    /** Scales a work interval by a speed percent: 100 keeps it, 200 halves it, 50 doubles it. */
    public static int scaleWorkInterval(int baseTicks, int percent) {
        if (baseTicks <= 0) {
            return 0;
        }
        int clampedPercent = Math.max(1, percent);
        if (clampedPercent == 100) {
            return baseTicks;
        }
        long scaled = (long) baseTicks * 100L / clampedPercent;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, scaled));
    }
}
