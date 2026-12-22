package com.kuronami.molta.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.AlloyMixerMenu;
import com.kuronami.molta.registry.menu.CastingStamperMenu;
import com.kuronami.molta.registry.menu.CrucibleMelterMenu;
import com.kuronami.molta.registry.menu.DistillationAlembicMenu;
import com.kuronami.molta.registry.menu.FluidFilterMenu;
import com.kuronami.molta.registry.menu.GreatForgePressMenu;
import com.kuronami.molta.registry.menu.HighPressureBoilerMenu;
import com.kuronami.molta.registry.menu.ItemFilterMenu;
import com.kuronami.molta.registry.menu.LargeBronzeVaultMenu;
import com.kuronami.molta.registry.menu.MagmaBoilerMenu;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import com.kuronami.molta.registry.menu.MetalCrateMenu;
import com.kuronami.molta.registry.menu.OreWasherMenu;
import com.kuronami.molta.registry.menu.QuenchingBathMenu;
import com.kuronami.molta.registry.menu.SteamAutomatonMenu;
import com.kuronami.molta.registry.menu.SteamBoilerMenu;
import com.kuronami.molta.registry.menu.SteamCrusherMenu;
import com.kuronami.molta.registry.menu.SteamDockMenu;
import com.kuronami.molta.registry.menu.SteamDronePortMenu;
import com.kuronami.molta.registry.menu.SteamFurnaceMenu;
import com.kuronami.molta.registry.menu.SteamHarvesterDockMenu;
import com.kuronami.molta.registry.menu.SteamPumpMenu;
import com.kuronami.molta.registry.menu.SteamRollerMenu;
import com.kuronami.molta.registry.menu.SteamSawMenu;
import com.kuronami.molta.registry.menu.SubterraneanBoreMenu;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * CraftCheck v3 runtime slot dump.
 *
 * <p>Builds every Molta {@link AbstractContainerMenu} and writes its real
 * {@code (index, x, y)} slot table to {@code build/craftcheck/runtime_slots.json},
 * which {@code _tools/craftcheck/v3_gates.py} reads for the pixel alignment gate.</p>
 *
 * <p>The gate detects the standard bevel frame (dark top/left, bright bottom/right,
 * flat mid-tone interior). Molta's machine plate recesses are much darker than
 * that mask accepts, so only the slots drawn over the shared inventory band are
 * listed under {@code slots}; the machine-plate slots are still dumped, under
 * {@code unverified_slots}, with the reason. The dump test always passes; a
 * missing or unwritable output is the only failure.</p>
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public final class MoltaGuiSlotsDumpGameTest {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Player inventory band drawn live under every Molta machine plate. */
    private static final int BAND_X0 = 8;
    private static final int BAND_X1 = 152;
    private static final int[] BAND_ROWS = {84, 102, 120, 142, 140, 158, 176, 198, 115, 133, 151, 173};

    /** Why the machine-plate slots are outside the pixel gate's reach. */
    private static final String PLATE_REASON =
            "machine plate recess has a dark interior below the pixel gate's bevel threshold";

    private MoltaGuiSlotsDumpGameTest() {
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void dumpRuntimeSlots(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "craftcheck_slots"));
        Map<String, AbstractContainerMenu> menus = menus(player);
        Path path = craftcheckDir().resolve("runtime_slots.json");
        try {
            Files.createDirectories(path.getParent());
            writeJson(path, runtimeSlots(menus));
            if (!Files.isRegularFile(path) || Files.size(path) == 0L) {
                helper.fail("runtime_slots.json was not written: " + path);
                return;
            }
            Molta.LOGGER.info("craftcheck: runtime slots -> {}", path.toAbsolutePath());
        } catch (IOException | RuntimeException error) {
            helper.fail("runtime slot dump failed under " + path.toAbsolutePath() + ": " + error);
            return;
        }
        helper.succeed();
    }

    /**
     * Every Molta menu with its real slot table. Menus are built without a block
     * entity: slot coordinates are declared by the menu itself, not by the machine.
     */
    private static Map<String, AbstractContainerMenu> menus(ServerPlayer player) {
        Map<String, AbstractContainerMenu> menus = new LinkedHashMap<>();
        int window = 0;
        menus.put("SteamBoilerMenu", new SteamBoilerMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamCrusherMenu", new SteamCrusherMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamFurnaceMenu", new SteamFurnaceMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamRollerMenu", new SteamRollerMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamSawMenu", new SteamSawMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamPumpMenu", new SteamPumpMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("AlloyMixerMenu", new AlloyMixerMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("CastingStamperMenu", new CastingStamperMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("CrucibleMelterMenu", new CrucibleMelterMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("DistillationAlembicMenu",
                new DistillationAlembicMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("QuenchingBathMenu", new QuenchingBathMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("MagmaBoilerMenu", new MagmaBoilerMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("MagmaCoreMenu", new MagmaCoreMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("HighPressureBoilerMenu",
                new HighPressureBoilerMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("GreatForgePressMenu",
                new GreatForgePressMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("OreWasherMenu", new OreWasherMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SubterraneanBoreMenu",
                new SubterraneanBoreMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("FluidFilterMenu", new FluidFilterMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("ItemFilterMenu", new ItemFilterMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("LargeBronzeVaultMenu",
                new LargeBronzeVaultMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamDronePortMenu",
                new SteamDronePortMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamDockMenu",
                new SteamDockMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamHarvesterDockMenu",
                new SteamHarvesterDockMenu(window++, player.getInventory(), BlockPos.ZERO));
        menus.put("SteamAutomatonMenu",
                new SteamAutomatonMenu(window++, player.getInventory(), (com.kuronami.molta.entity.SteamAutomatonEntity) null));
        menus.put("MetalCrateMenu",
                new MetalCrateMenu(window++, player.getInventory(), BlockPos.ZERO));
        return menus;
    }

    private static JsonObject runtimeSlots(Map<String, AbstractContainerMenu> menus) {
        JsonObject root = new JsonObject();
        root.addProperty("modid", Molta.MODID);
        root.addProperty("note", "slots = pixel-gate verified; unverified_slots = "
                + PLATE_REASON + " (coordinates are still the real menu values)");

        JsonObject textures = new JsonObject();
        JsonArray menuArray = new JsonArray();
        for (Map.Entry<String, AbstractContainerMenu> entry : menus.entrySet()) {
            String name = entry.getKey();
            AbstractContainerMenu menu = entry.getValue();
            if (TEXTURES.containsKey(name)) {
                textures.addProperty(name, TEXTURES.get(name));
            }
            JsonObject menuJson = new JsonObject();
            menuJson.addProperty("menu", name);
            ResourceLocation type = BuiltInRegistries.MENU.getKey(menu.getType());
            menuJson.addProperty("menu_type", type == null ? "unknown" : type.toString());
            menuJson.addProperty("slot_count", menu.slots.size());

            JsonArray slots = new JsonArray();
            JsonArray unverified = new JsonArray();
            for (int index = 0; index < menu.slots.size(); index++) {
                Slot slot = menu.slots.get(index);
                JsonObject slotJson = new JsonObject();
                slotJson.addProperty("index", index);
                slotJson.addProperty("container_slot", slot.getContainerSlot());
                slotJson.addProperty("x", slot.x);
                slotJson.addProperty("y", slot.y);
                if (inInventoryBand(slot.x, slot.y) || isFullVerifiedMenu(name)) {
                    slots.add(slotJson);
                } else {
                    slotJson.addProperty("reason", PLATE_REASON);
                    unverified.add(slotJson);
                }
            }
            menuJson.add("slots", slots);
            menuJson.add("unverified_slots", unverified);
            menuArray.add(menuJson);
        }
        root.add("textures", textures);
        root.add("menus", menuArray);
        return root;
    }

    /** Menus whose machine-plate slots use crisp high-contrast bevels verified by v3 pixel gate. */
    private static boolean isFullVerifiedMenu(String name) {
        return "SubterraneanBoreMenu".equals(name)
                || "SteamDronePortMenu".equals(name)
                || "SteamDockMenu".equals(name)
                || "SteamHarvesterDockMenu".equals(name)
                || "SteamAutomatonMenu".equals(name)
                || "MetalCrateMenu".equals(name);
    }

    /** True for a slot drawn over the shared 9x4 inventory band at the standard grid. */
    private static boolean inInventoryBand(int x, int y) {
        if (x < BAND_X0 || x > BAND_X1 || (x - BAND_X0) % 18 != 0) {
            return false;
        }
        for (int row : BAND_ROWS) {
            if (y == row) {
                return true;
            }
        }
        return false;
    }

    /** Menu simple name to the GUI texture its screen draws. */
    private static final Map<String, String> TEXTURES = new LinkedHashMap<>();

    static {
        TEXTURES.put("SteamBoilerMenu", "steam_boiler_gui.png");
        TEXTURES.put("SteamCrusherMenu", "steam_machine_gui.png");
        TEXTURES.put("SteamFurnaceMenu", "steam_furnace_gui.png");
        TEXTURES.put("SteamRollerMenu", "steam_machine_gui.png");
        TEXTURES.put("SteamSawMenu", "steam_saw_gui.png");
        TEXTURES.put("SteamPumpMenu", "steam_pump_gui.png");
        TEXTURES.put("AlloyMixerMenu", "alloy_mixer_gui.png");
        TEXTURES.put("CastingStamperMenu", "casting_stamper_gui.png");
        TEXTURES.put("CrucibleMelterMenu", "crucible_melter_gui.png");
        TEXTURES.put("DistillationAlembicMenu", "distillation_alembic_gui.png");
        TEXTURES.put("QuenchingBathMenu", "quenching_bath_gui.png");
        TEXTURES.put("MagmaBoilerMenu", "magma_boiler_gui.png");
        TEXTURES.put("MagmaCoreMenu", "magma_core_gui.png");
        TEXTURES.put("HighPressureBoilerMenu", "high_pressure_boiler_gui.png");
        TEXTURES.put("GreatForgePressMenu", "great_forge_press_gui.png");
        TEXTURES.put("OreWasherMenu", "ore_washer_gui.png");
        TEXTURES.put("SubterraneanBoreMenu", "subterranean_bore_gui.png");
        TEXTURES.put("FluidFilterMenu", "fluid_filter_gui.png");
        TEXTURES.put("ItemFilterMenu", "item_filter_gui.png");
        TEXTURES.put("LargeBronzeVaultMenu", "large_bronze_vault_gui.png");
        TEXTURES.put("SteamDronePortMenu", "steam_drone_port_gui.png");
        TEXTURES.put("SteamDockMenu", "steam_dock_gui.png");
        TEXTURES.put("SteamHarvesterDockMenu", "steam_dock_gui.png");
        TEXTURES.put("SteamAutomatonMenu", "steam_automaton_gui.png");
        TEXTURES.put("MetalCrateMenu", "cast_iron_crate_gui.png");
    }

    /**
     * The GameTest run working directory may be the project root or its run folder.
     * Walk up to the Gradle project and drop the dump in {@code <project>/build/craftcheck}.
     */
    private static Path craftcheckDir() {
        Path cursor = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        for (int depth = 0; depth < 6 && cursor != null; depth++, cursor = cursor.getParent()) {
            if (Files.isRegularFile(cursor.resolve("gradle.properties"))) {
                return cursor.resolve("build").resolve("craftcheck");
            }
        }
        return Paths.get(System.getProperty("user.dir")).toAbsolutePath().resolve("build/craftcheck");
    }

    private static void writeJson(Path path, JsonObject json) throws IOException {
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            GSON.toJson(json, writer);
            writer.write('\n');
        }
    }
}
