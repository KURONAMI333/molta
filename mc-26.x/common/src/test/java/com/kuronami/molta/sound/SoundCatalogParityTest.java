package com.kuronami.molta.sound;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps the registered {@code ModSounds} events, {@code sounds.json}, and the
 * subtitle translations in step. The unit-test classpath has no Minecraft
 * classes, so the registry is read from its source file rather than loaded.
 * Layer events ({@code *_layer*}) are intentionally subtitle-less because they
 * ride along with a primary cue.
 */
class SoundCatalogParityTest {

    private static final Pattern REGISTER_CALL =
            Pattern.compile("SOUND_EVENTS\\.register\\(\\s*\"([a-z0-9_]+)\"");

    @Test
    void everyRegisteredEventExistsInSoundsJson() throws IOException {
        JsonObject sounds = soundsJson();
        Set<String> registered = registeredEventIds();
        assertFalse(registered.isEmpty(), "No ModSounds registrations parsed from source");
        Set<String> missing = new TreeSet<>(registered);
        missing.removeAll(sounds.keySet());
        assertTrue(missing.isEmpty(), "ModSounds events missing from sounds.json: " + missing);
    }

    @Test
    void everyNonLayerEventHasTranslatedSubtitle() throws IOException {
        JsonObject sounds = soundsJson();
        JsonObject enUs = lang("en_us");
        JsonObject jaJp = lang("ja_jp");
        Set<String> missing = new TreeSet<>();
        for (String id : sounds.keySet()) {
            if (isLayerEvent(id)) {
                continue;
            }
            JsonObject definition = sounds.getAsJsonObject(id);
            String subtitleKey = definition.has("subtitle") && !definition.get("subtitle").isJsonNull()
                    ? definition.get("subtitle").getAsString() : null;
            if (subtitleKey == null || subtitleKey.isBlank()) {
                missing.add(id + " (no subtitle)");
                continue;
            }
            if (!hasText(enUs, subtitleKey)) {
                missing.add(id + " (en_us)");
            }
            if (!hasText(jaJp, subtitleKey)) {
                missing.add(id + " (ja_jp)");
            }
        }
        assertTrue(missing.isEmpty(), "Subtitle parity gaps: " + missing);
    }

    @Test
    void loopEventsAreNotStreamed() throws IOException {
        JsonObject sounds = soundsJson();
        for (String id : sounds.keySet()) {
            if (!id.endsWith("_loop")) {
                continue;
            }
            JsonObject definition = sounds.getAsJsonObject(id);
            boolean stream = definition.has("stream") && definition.get("stream").getAsBoolean();
            assertFalse(stream, "Loop event must not be streamed: " + id);
        }
    }

    private static boolean isLayerEvent(String id) {
        return id.contains("_layer");
    }

    private static boolean hasText(JsonObject lang, String key) {
        return lang.has(key) && !lang.get(key).getAsString().isBlank();
    }

    private static Set<String> registeredEventIds() throws IOException {
        String source = Files.readString(
                modRoot().resolve("src/main/java/com/kuronami/molta/registry/ModSounds.java"),
                StandardCharsets.UTF_8);
        Matcher matcher = REGISTER_CALL.matcher(source);
        Set<String> ids = new LinkedHashSet<>();
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
    }

    private static JsonObject soundsJson() throws IOException {
        Path generated = modRoot().resolve("src/generated/resources/assets/molta/sounds.json");
        Path main = modRoot().resolve("src/main/resources/assets/molta/sounds.json");
        Path file = Files.exists(generated) ? generated : main;
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static JsonObject lang(String locale) throws IOException {
        Path generated = modRoot().resolve("src/generated/resources/assets/molta/lang/" + locale + ".json");
        Path main = modRoot().resolve("src/main/resources/assets/molta/lang/" + locale + ".json");
        Path file = Files.exists(generated) ? generated : main;
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Path modRoot() {
        if (Files.isDirectory(Path.of("src", "main", "resources"))) {
            return Path.of(".");
        }
        return Path.of("mod-183-molta");
    }
}
