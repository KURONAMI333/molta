package com.kuronami.molta;

import com.kuronami.molta.progression.MoltaProgression;
import com.kuronami.molta.progression.MoltaProgression.Category;
import com.kuronami.molta.progression.MoltaProgression.Entry;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards that the creative tab is driven only by the single progression source,
 * that its sections read machines and gear first, building second and the
 * material/bucket catalog last (each era run kept contiguous), and that the
 * compat-metal bucket loops stay gated at the very back.
 */
class CreativeTabOrderTest {

    private static String tabSource() throws Exception {
        Path path = Path.of("src/main/java/com/kuronami/molta/registry/ModCreativeTabs.java");
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/src/main/java/com/kuronami/molta/registry/ModCreativeTabs.java");
        }
        return Files.readString(path);
    }

    @Test
    void tabIsDrivenByTheSingleProgressionSource() throws Exception {
        String tab = tabSource();
        assertTrue(tab.contains("MoltaProgression.ENTRIES"),
                "creative tab must iterate MoltaProgression.ENTRIES");
        assertFalse(Pattern.compile("output\\.accept\\(ModItems\\.[A-Z_]+\\.get\\(\\)\\)").matcher(tab).find(),
                "direct item accepts belong in MoltaProgression, not ModCreativeTabs");
    }

    @Test
    void tabKeepsBucketLoopsAtTheBack() throws Exception {
        String source = tabSource();
        int progression = source.indexOf("MoltaProgression.ENTRIES");
        int distilled = source.indexOf("ModFluids.DISTILLED");
        int molten = source.indexOf("ModBlocks.METALS");
        assertTrue(progression >= 0 && progression < distilled,
                "progression items must precede the distilled bucket loop");
        assertTrue(distilled >= 0 && distilled < molten,
                "distilled bucket loop must precede the molten bucket loop");
    }

    @Test
    void sectionsReadMachinesThenBuildingThenMaterials() {
        List<Entry> entries = MoltaProgression.ENTRIES;
        assertFalse(entries.isEmpty(), "progression list is empty");
        int lastRank = -1;
        for (Entry entry : entries) {
            assertTrue(entry.category().rank() >= lastRank,
                    "creative sections are not in order at " + entry.id() + " (" + entry.category() + ")");
            lastRank = entry.category().rank();
        }
        assertEquals(Category.MACHINES_AND_GEAR, entries.get(0).category(),
                "the tab must open on machines and gear");
        assertEquals(Category.MATERIALS_AND_BUCKETS, entries.get(entries.size() - 1).category(),
                "the material/bucket catalog must sit at the back, before the compat bucket loops");
    }

    @Test
    void machinesAndMaterialsKeepTheirErasContiguous() {
        for (Category category : List.of(Category.MACHINES_AND_GEAR, Category.MATERIALS_AND_BUCKETS)) {
            int lastRank = -1;
            int firstRank = -1;
            for (Entry entry : MoltaProgression.ENTRIES) {
                if (entry.category() != category) {
                    continue;
                }
                int rank = entry.era().rank();
                if (firstRank < 0) {
                    firstRank = rank;
                }
                assertTrue(rank >= lastRank,
                        category + " is not a continuous era run at " + entry.id() + " (" + entry.era() + ")");
                lastRank = rank;
            }
            assertEquals(1, firstRank, category + " must start at era 1");
            assertEquals(4, lastRank, category + " must run through era 4");
        }
    }

    @Test
    void machineAndGearSectionOpensEveryEraInOrder() {
        int[] seen = new int[5];
        for (Entry entry : MoltaProgression.ENTRIES) {
            if (entry.category() == Category.MACHINES_AND_GEAR) {
                seen[entry.era().rank()]++;
            }
        }
        for (int era = 1; era <= 4; era++) {
            assertTrue(seen[era] > 0, "machines and gear section is missing era " + era);
        }
    }

    private static String blocksSource() throws Exception {
        Path path = Path.of("src/main/java/com/kuronami/molta/registry/ModBlocks.java");
        if (!Files.exists(path)) {
            path = Path.of("mod-183-molta/src/main/java/com/kuronami/molta/registry/ModBlocks.java");
        }
        return Files.readString(path);
    }

    @Test
    void compatMetalBucketsAreHiddenWhenAbsent() throws Exception {
        String tab = tabSource();
        // The molten bucket loop must be gated by metal presence, not added unconditionally.
        Matcher loop = Pattern.compile(
                "for \\(String metal : ModBlocks\\.METALS\\) \\{([^}]*)}", Pattern.DOTALL)
                .matcher(tab);
        assertTrue(loop.find(), "molten bucket loop must exist");
        assertTrue(loop.group(1).contains("ModBlocks.isMetalPresent(parameters.holders(), metal)"),
                "molten bucket loop must filter by isMetalPresent");

        String blocks = blocksSource();
        assertTrue(blocks.contains("NATIVE_METALS"), "native metal list must exist");
        assertTrue(blocks.contains("COMPAT_METALS"), "compat metal list must exist");
        assertTrue(blocks.contains("public static boolean isMetalPresent("),
                "isMetalPresent helper must exist");
        // The self-defined metals are always present, including the rare-metal line.
        for (String nativeMetal : List.of("iron", "copper", "gold", "tin", "lead",
                "cast_iron", "bronze", "cinder_gold", "tantalum", "palladium", "moltanium")) {
            assertTrue(blocks.contains("\"" + nativeMetal + "\""), nativeMetal + " must be listed");
        }
    }
}
