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
 * The steam boiler, crusher and furnace socket cells must match their Java
 * footprint: controller (0,0,0) plus the proxy cell above it (0,1,0).
 * Parsed as text so the test stays free of Minecraft classes.
 */
class MachineSocketFootprintTest {

    private static final Pattern CELL = Pattern.compile(
            "\"right\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"up\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"back\"\\s*:\\s*(-?\\d+)");

    @Test
    void boilerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("steam_boiler"));
    }

    @Test
    void crusherSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("steam_crusher"));
    }

    @Test
    void furnaceSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("steam_furnace"));
    }

    private static Set<String> socketCells(String machine) throws IOException {
        Path socketFile = Path.of("src/main/resources/assets/molta/machine_sockets/" + machine + ".json");
        assertTrue(Files.exists(socketFile), socketFile + " missing");
        String json = Files.readString(socketFile);
        Set<String> cells = new LinkedHashSet<>();
        Matcher m = CELL.matcher(json);
        while (m.find()) {
            cells.add(m.group(1) + "," + m.group(2) + "," + m.group(3));
        }
        return cells;
    }
}
