package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The bore learns only real ores: the common ore tag decides, not a loot table. */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaOreWorldgenGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void oreTagAloneDecidesWhatIsAnOre(GameTestHelper helper) {
        helper.assertTrue(OreWorldgenScanner.isOreBlock(Blocks.IRON_ORE.defaultBlockState()),
                "iron ore is not an ore");
        helper.assertTrue(OreWorldgenScanner.isOreBlock(Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()),
                "deepslate diamond ore is not an ore");
        helper.assertFalse(OreWorldgenScanner.isOreBlock(Blocks.STONE.defaultBlockState()),
                "stone counted as an ore");
        helper.assertFalse(OreWorldgenScanner.isOreBlock(Blocks.CLAY.defaultBlockState()),
                "clay counted as an ore");
        helper.assertFalse(OreWorldgenScanner.isOreBlock(Blocks.GRAVEL.defaultBlockState()),
                "gravel counted as an ore");
        helper.succeed();
    }
}
