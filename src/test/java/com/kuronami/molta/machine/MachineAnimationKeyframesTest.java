package com.kuronami.molta.machine;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the strike-synchronised sound and particle keyframes of the working
 * machines: every listed machine carries {@code sound_effects} on its work (or
 * working) / overclock clips, every {@code molta:} sound it references exists in
 * {@code sounds.json}, and the four press machines burst on the strike frame.
 * Resources are read from the classpath, so no Minecraft bootstrap is needed.
 */
class MachineAnimationKeyframesTest {

    /** Main working machines that must play a strike sound while running. */
    private static final List<String> WORKING_MACHINES = List.of(
            "casting_stamper",
            "great_forge_press",
            "steam_roller",
            "steam_crusher",
            "steam_boiler",
            "magma_boiler",
            "steam_furnace",
            "crucible_melter",
            "alloy_mixer",
            "steam_assembler",
            "ore_washer",
            "steam_saw",
            "distillation_alembic",
            "quenching_bath",
            "metal_crystal_grower",
            "steam_pump",
            "subterranean_bore");

    /** Press machines whose strike frame bursts sparks and steam. */
    private static final List<String> IMPACT_MACHINES = List.of(
            "casting_stamper",
            "great_forge_press",
            "steam_roller",
            "steam_crusher");

    private static JsonObject loadJson(String classpathPath) {
        try (InputStream in = MachineAnimationKeyframesTest.class.getResourceAsStream(classpathPath)) {
            assertNotNull(in, "resource not found on classpath: " + classpathPath);
            JsonElement parsed = JsonParser.parseReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            assertTrue(parsed.isJsonObject(), classpathPath + " is not a JSON object");
            return parsed.getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new AssertionError("failed to read " + classpathPath, e);
        }
    }

    private static JsonObject animationsOf(String machineId) {
        JsonObject root = loadJson("/assets/molta/animations/" + machineId + ".animation.json");
        assertTrue(root.has("animations") && root.get("animations").isJsonObject(),
                machineId + ": animation file has no animations object");
        return root.getAsJsonObject("animations");
    }

    /** Clip names that play while a machine runs: work, its working alias, overclock. */
    private static List<String> runningClipNames(String machineId) {
        return List.of(
                "animation." + machineId + ".work",
                "animation." + machineId + ".working",
                "animation." + machineId + ".overclock");
    }

    /** Effect names of every keyframe under {@code keyframesKey} in one clip. */
    private static List<String> effectsOf(JsonObject clip, String keyframesKey) {
        List<String> effects = new ArrayList<>();
        if (clip != null && clip.has(keyframesKey) && clip.get(keyframesKey).isJsonObject()) {
            JsonObject keyframes = clip.getAsJsonObject(keyframesKey);
            for (String time : keyframes.keySet()) {
                JsonElement frame = keyframes.get(time);
                if (frame.isJsonObject() && frame.getAsJsonObject().has("effect")) {
                    effects.add(frame.getAsJsonObject().get("effect").getAsString());
                }
            }
        }
        return effects;
    }

    private static JsonObject clipOf(JsonObject animations, String clipName) {
        return animations.has(clipName) && animations.get(clipName).isJsonObject()
                ? animations.getAsJsonObject(clipName)
                : null;
    }

    @Test
    void workingMachinesHaveSoundKeyframesWhileRunning() {
        assertTrue(WORKING_MACHINES.size() >= 17,
                "expected at least 17 working machines, got " + WORKING_MACHINES.size());
        for (String machineId : WORKING_MACHINES) {
            JsonObject animations = animationsOf(machineId);
            int soundCount = 0;
            for (String clipName : runningClipNames(machineId)) {
                soundCount += effectsOf(clipOf(animations, clipName), "sound_effects").size();
            }
            assertTrue(soundCount >= 1,
                    machineId + ": no sound_effects on work/working/overclock clips");
        }
    }

    @Test
    void referencedMachineSoundsExistInSoundsJson() {
        JsonObject sounds = loadJson("/assets/molta/sounds.json");
        Set<String> soundIds = new HashSet<>(sounds.keySet());
        assertFalse(soundIds.isEmpty(), "sounds.json has no entries");
        for (String machineId : WORKING_MACHINES) {
            JsonObject animations = animationsOf(machineId);
            for (String clipName : runningClipNames(machineId)) {
                for (String effect : effectsOf(clipOf(animations, clipName), "sound_effects")) {
                    assertTrue(effect.startsWith("molta:"),
                            machineId + " " + clipName + ": sound effect is not a molta sound: " + effect);
                    String soundId = effect.substring("molta:".length());
                    assertTrue(soundIds.contains(soundId),
                            machineId + " " + clipName + ": sound not in sounds.json: " + effect);
                }
            }
        }
    }

    @Test
    void impactMachinesBurstOnWorkAndOverclock() {
        for (String machineId : IMPACT_MACHINES) {
            JsonObject animations = animationsOf(machineId);
            for (String phase : List.of("work", "overclock")) {
                String clipName = "animation." + machineId + "." + phase;
                JsonObject clip = clipOf(animations, clipName);
                assertNotNull(clip, machineId + ": missing clip " + clipName);
                List<String> particles = effectsOf(clip, "particle_effects");
                assertTrue(particles.contains("forge_impact_burst"),
                        machineId + " " + clipName + ": no forge_impact_burst particle keyframe in " + particles);
            }
        }
    }

    @Test
    void workingClipMachinesResolveToWorkingAnimation() {
        // The animation files of these machines call the work clip "working";
        // MachineVisualState must resolve the WORK phase to that name, and the
        // resolved clip must exist in the file.
        assertEquals(8, MachineVisualState.WORKING_CLIP_MACHINES.size());
        for (String machineId : MachineVisualState.WORKING_CLIP_MACHINES) {
            String resolved = MachineVisualState.animationName(
                    machineId, MachineVisualState.Phase.WORK);
            assertEquals("animation." + machineId + ".working", resolved);
            assertTrue(animationsOf(machineId).has(resolved),
                    machineId + ": resolved clip missing from animation file: " + resolved);
        }
        assertEquals("animation.casting_stamper.work", MachineVisualState.animationName(
                "casting_stamper", MachineVisualState.Phase.WORK));
        assertEquals("animation.magma_boiler.overclock", MachineVisualState.animationName(
                "magma_boiler", MachineVisualState.Phase.OVERCLOCK));
    }
}
