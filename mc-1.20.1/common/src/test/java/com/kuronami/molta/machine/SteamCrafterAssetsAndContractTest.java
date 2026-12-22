package com.kuronami.molta.machine;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the Steam Crafter deploy four-beat SFX contract and loop sound wiring
 * without requiring a full Minecraft bootstrap.
 */
class SteamCrafterAssetsAndContractTest {

    private static JsonObject loadJson(String classpathPath) throws IOException {
        try (InputStream in = SteamCrafterAssetsAndContractTest.class.getResourceAsStream(classpathPath)) {
            assertNotNull(in, "resource not found on classpath: " + classpathPath);
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            assertTrue(parsed.isJsonObject(), classpathPath + " is not a JSON object");
            return parsed.getAsJsonObject();
        }
    }

    private static Path modRoot() {
        if (Files.isDirectory(Path.of("src", "main", "java"))) {
            return Path.of(".");
        }
        return Path.of("mod-183-molta");
    }

    @Test
    void deployClipHasFourBeatSoundKeyframesMatchingSoundsJson() throws IOException {
        JsonObject animRoot = loadJson("/assets/molta/animations/steam_crafter.animation.json");
        JsonObject animations = animRoot.getAsJsonObject("animations");
        assertNotNull(animations, "missing animations object");
        JsonObject deploy = animations.getAsJsonObject("animation.steam_crafter.deploy");
        assertNotNull(deploy, "missing animation.steam_crafter.deploy clip");
        assertEquals(1.35, deploy.get("animation_length").getAsDouble(), 1e-6);

        JsonObject sfx = deploy.getAsJsonObject("sound_effects");
        assertNotNull(sfx, "deploy clip missing sound_effects");

        Map<String, String> byTime = new HashMap<>();
        for (String key : sfx.keySet()) {
            JsonObject entry = sfx.getAsJsonObject(key);
            byTime.put(key, entry.get("effect").getAsString());
        }
        assertEquals("molta:deploy_anchor", byTime.get("0.04"));
        assertEquals("molta:deploy_extend", byTime.get("0.32"));
        assertEquals("molta:deploy_lock", byTime.get("0.82"));
        assertEquals("molta:steam_puff", byTime.get("1.12"));

        JsonObject sounds = loadJson("/assets/molta/sounds.json");
        for (String effect : byTime.values()) {
            assertTrue(effect.startsWith("molta:"), "non-molta sound: " + effect);
            String soundId = effect.substring("molta:".length());
            assertTrue(sounds.has(soundId), "sound missing from sounds.json: " + soundId);
        }
    }

    @Test
    void rendererWiresMachineLoopSounds() throws IOException {
        String source = Files.readString(
                modRoot().resolve("src/main/java/com/kuronami/molta/machine/client/render/SteamCrafterRenderer.java"),
                StandardCharsets.UTF_8);
        assertTrue(source.contains("MachineLoopSounds.updateMachine("),
                "SteamCrafterRenderer must invoke MachineLoopSounds.updateMachine");
        assertTrue(source.contains("ModSounds.STEAM_MACHINE_LOOP.get()"),
                "SteamCrafterRenderer must play STEAM_MACHINE_LOOP");
    }

    @Test
    void crafterEntityAndMenuRetainUnsafeRecipeGuardAndLockButton() throws IOException {
        String beSource = Files.readString(
                modRoot().resolve("src/main/java/com/kuronami/molta/registry/blockentity/SteamCrafterBlockEntity.java"),
                StandardCharsets.UTF_8);
        assertTrue(beSource.contains("isUnsafeCustomRecipe"),
                "SteamCrafterBlockEntity must keep isUnsafeCustomRecipe guard");
        assertTrue(beSource.contains("instanceof CustomRecipe"),
                "isUnsafeCustomRecipe must reject CustomRecipe");

        String menuSource = Files.readString(
                modRoot().resolve("src/main/java/com/kuronami/molta/registry/menu/SteamCrafterMenu.java"),
                StandardCharsets.UTF_8);
        assertTrue(menuSource.contains("BUTTON_TOGGLE_LOCK"),
                "SteamCrafterMenu must expose BUTTON_TOGGLE_LOCK");
        assertTrue(menuSource.contains("getDisplaySteamAmount"),
                "SteamCrafterMenu must sync network-aware steam amount");
    }

    @Test
    void crafterMenuUsesVanillaCraftingMachineryContract() throws IOException {
        Path root = modRoot().resolve("src/main/java/com/kuronami/molta");
        String menuSource = Files.readString(
                root.resolve("registry/menu/SteamCrafterMenu.java"), StandardCharsets.UTF_8);
        assertTrue(menuSource.contains("extends RecipeBookMenu<CraftingContainer>"),
                "SteamCrafterMenu must extend RecipeBookMenu<CraftingContainer>");
        assertTrue(menuSource.contains("ResultContainer"),
                "SteamCrafterMenu must back the result slot with ResultContainer");
        assertTrue(menuSource.contains("ResultSlot"),
                "SteamCrafterMenu must use a ResultSlot");
        assertTrue(menuSource.contains("CraftingGridBridge.updateCraftingResult("),
                "SteamCrafterMenu must route crafting result updates through CraftingGridBridge");

        String bridgeSource = Files.readString(
                root.resolve("registry/menu/CraftingGridBridge.java"), StandardCharsets.UTF_8);
        assertTrue(bridgeSource.contains("extends CraftingMenu"),
                "CraftingGridBridge must extend CraftingMenu");
        assertTrue(bridgeSource.contains("getRecipeFor(RecipeType.CRAFTING, craftSlots, level, preferredRecipeId)"),
                "CraftingGridBridge must resolve results through the vanilla recipe manager");
        assertTrue(bridgeSource.contains("ClientboundContainerSetSlotPacket"),
                "CraftingGridBridge must sync the result slot to the client");

        String beSource = Files.readString(
                root.resolve("registry/blockentity/SteamCrafterBlockEntity.java"), StandardCharsets.UTF_8);
        assertTrue(beSource.contains("PreferredRecipe"),
                "SteamCrafterBlockEntity must persist PreferredRecipe");
        assertTrue(beSource.contains("preferredRecipeId"),
                "SteamCrafterBlockEntity must track preferredRecipeId");
    }
}
