package com.kuronami.molta;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvancementIconUniquenessTest {

    private static final Pattern ICON_ID = Pattern.compile("\"icon\"\\s*:\\s*\\{[^}]*\"(?:id|item)\"\\s*:\\s*\"([^\"]+)\"");

    @Test
    void advancementIconsAreUniqueMoltaItems() throws IOException {
        Path dir = generatedDir();
        assertTrue(Files.isDirectory(dir), "advancement directory missing: " + dir);
        List<Path> files;
        try (Stream<Path> stream = Files.list(dir)) {
            files = stream.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
        }
        assertTrue(files.size() >= 10,
                "expected at least 10 advancement files, got " + files.size());

        Map<String, String> iconByFile = new HashMap<>();
        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            String text = Files.readString(file);
            var matcher = ICON_ID.matcher(text);
            if (!matcher.find()) {
                problems.add(file.getFileName() + ": no display icon id found");
                continue;
            }
            String icon = matcher.group(1);
            iconByFile.put(file.getFileName().toString(), icon);
            if (!icon.startsWith("molta:")) {
                problems.add(file.getFileName() + ": icon is not a molta item: " + icon);
            }
        }
        assertTrue(problems.isEmpty(), String.join("; ", problems));

        Map<String, Integer> counts = new HashMap<>();
        for (String icon : iconByFile.values()) {
            counts.merge(icon, 1, Integer::sum);
        }
        List<String> duplicates = counts.entrySet().stream()
                .filter(e -> e.getValue() > 1)
                .map(Map.Entry::toString)
                .toList();
        assertEquals(List.of(), duplicates, "duplicate advancement icons");
        assertEquals(files.size(), iconByFile.size(),
                "every advancement file must contribute exactly one icon");
    }

    private static Path generatedDir() {
        Path direct = Path.of("src", "generated", "resources", "data", "molta", "advancements", "molta");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return Path.of("mod-183-molta", "src", "generated", "resources", "data", "molta",
                "advancements", "molta");
    }
}
