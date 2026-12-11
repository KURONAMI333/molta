package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The steam boiler socket cells must match its Java footprint: controller
 * (0,0,0) plus the proxy cell above it (0,1,0). Parsed as text so the test
 * stays free of Minecraft classes.
 */
class MachineSocketFootprintTest {

    private static final Pattern CELL = Pattern.compile(
            "\"right\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"up\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"back\"\\s*:\\s*(-?\\d+)");

    @Test
    void boilerSocketCellsMatchFootprint() throws IOException {
        Path socketFile = Path.of("src/main/resources/assets/molta/machine_sockets/steam_boiler.json");
        assertTrue(Files.exists(socketFile), socketFile + " missing");
        String json = Files.readString(socketFile);
        Set<String> cells = new LinkedHashSet<>();
        Matcher m = CELL.matcher(json);
        while (m.find()) {
            cells.add(m.group(1) + "," + m.group(2) + "," + m.group(3));
        }
        assertEquals(Set.of("0,0,0", "0,1,0"), cells);
    }
}
