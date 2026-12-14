package com.kuronami.molta.gametest;

import com.kuronami.guide.server.ProgressData;
import com.kuronami.molta.Molta;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.stream.Collectors;

/**
 * Verifies that Kuronami's Guide is loaded as Molta's required dependency and
 * that Molta's guide data validates cleanly (chapters present, no errors or
 * warnings).
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaKuronamiGuideGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void kuronamiGuideDataIsValid(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded("kuronami_guide"),
                "Kuronami's Guide (kuronami_guide) must be loaded");
        ProgressData.refreshAchievability(helper.getLevel().getServer());
        String problems = ProgressData.problems().stream()
                .map(p -> p.format())
                .collect(Collectors.joining("\n"));
        helper.assertTrue(ProgressData.chapterCount() >= 4,
                "expected at least the 4 Molta chapters, got " + ProgressData.chapterCount()
                        + "; problems: " + problems);
        helper.assertTrue(ProgressData.errorCount() == 0,
                "Kuronami's Guide reported errors: " + problems);
        helper.assertTrue(ProgressData.warningCount() == 0,
                "Kuronami's Guide reported warnings: " + problems);
        helper.succeed();
    }
}
