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
 * (0,0,0) plus the proxy cell above it (0,1,0). The steam crusher spans right
 * in [0, 1] and up in [0, 1] (2x2x1); the steam furnace spans right in [0, 1]
 * (2x1x1). The steam roller adds the cell to its right (1,0,0); the heavy blast door spans
 * right in [-1, 1] and up in [0, 2] (nine cells including the controller).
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
        assertEquals(Set.of("0,0,0", "1,0,0", "0,1,0", "1,1,0"), socketCells("steam_crusher"));
    }

    @Test
    void furnaceSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0"), socketCells("steam_furnace"));
    }

    @Test
    void rollerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0"), socketCells("steam_roller"));
    }

    @Test
    void crucibleMelterSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("crucible_melter"));
    }

    @Test
    void alloyMixerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0", "0,1,0", "1,1,0"), socketCells("alloy_mixer"));
    }

    @Test
    void castingStamperSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("casting_stamper"));
    }

    @Test
    void magmaBoilerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0", "0,1,0", "1,1,0"), socketCells("magma_boiler"));
    }

    @Test
    void wasteHeatBoilerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("waste_heat_boiler"));
    }

    @Test
    void auxiliaryBurnerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("auxiliary_burner"));
    }

    @Test
    void sidePortSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("side_port"));
    }

    @Test
    void steamAssemblerSocketCellsMatchFootprint() throws IOException {
        Set<String> expected = new LinkedHashSet<>();
        for (int right = 0; right <= 1; right++) {
            for (int up = 0; up <= 1; up++) {
                for (int back = 0; back <= 1; back++) {
                    expected.add(right + "," + up + "," + back);
                }
            }
        }
        assertEquals(expected, socketCells("steam_assembler"));
    }

    @Test
    void oreWasherSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0"), socketCells("ore_washer"));
    }

    @Test
    void steamSawSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0"), socketCells("steam_saw"));
    }

    @Test
    void steamPumpSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("steam_pump"));
    }

    @Test
    void chargingStandSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("steam_charging_stand"));
    }

    @Test
    void steamLiftControllerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("steam_lift_controller"));
    }

    @Test
    void steamWhistleSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("steam_whistle"));
    }

    @Test
    void copperPipeNozzleSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("copper_pipe_nozzle"));
    }

    @Test
    void distillationAlembicSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0", "0,1,0", "1,1,0"), socketCells("distillation_alembic"));
    }

    @Test
    void quenchingBathSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0"), socketCells("quenching_bath"));
    }

    @Test
    void blastDoorSocketCellsMatchFootprint() throws IOException {
        Set<String> expected = new LinkedHashSet<>();
        for (int right = -1; right <= 1; right++) {
            for (int up = 0; up <= 2; up++) {
                expected.add(right + "," + up + ",0");
            }
        }
        assertEquals(expected, socketCells("heavy_blast_door"));
    }

    @Test
    void metalCrystalGrowerSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0"), socketCells("metal_crystal_grower"));
    }

    @Test
    void coolingJacketSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0"), socketCells("cooling_jacket"));
    }

    @Test
    void steamDynamoSocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "1,0,0"), socketCells("steam_dynamo"));
    }

    @Test
    void subterraneanBoreSocketCellsMatchFootprint() throws IOException {
        Set<String> expected = new LinkedHashSet<>();
        for (int right = -1; right <= 1; right++) {
            for (int up = 0; up <= 1; up++) {
                for (int back = -1; back <= 1; back++) {
                    expected.add(right + "," + up + "," + back);
                }
            }
        }
        assertEquals(expected, socketCells("subterranean_bore"));
    }

    @Test
    void anchorCoreSocketCellsMatchFootprint() throws IOException {
        Set<String> expected = new LinkedHashSet<>();
        for (int right = 0; right <= 1; right++) {
            for (int up = 0; up <= 1; up++) {
                for (int back = 0; back <= 1; back++) {
                    expected.add(right + "," + up + "," + back);
                }
            }
        }
        assertEquals(expected, socketCells("anchor_core"));
    }

    @Test
    void subterraneanRelaySocketCellsMatchFootprint() throws IOException {
        assertEquals(Set.of("0,0,0", "0,1,0", "1,0,0", "1,1,0"), socketCells("subterranean_relay"));
    }

    @Test
    void greatForgePressSocketCellsMatchFootprint() throws IOException {
        Set<String> expected = new LinkedHashSet<>();
        for (int right = -1; right <= 1; right++) {
            for (int up = 0; up <= 1; up++) {
                for (int back = -1; back <= 1; back++) {
                    expected.add(right + "," + up + "," + back);
                }
            }
        }
        assertEquals(expected, socketCells("great_forge_press"));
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
