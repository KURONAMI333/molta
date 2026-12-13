package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaOutpostGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void dwarvenSteamOutpostPieceBuildsAboveGroundWithChestAndAutomaton(GameTestHelper helper) {
        // Place high above the shared 9x9x9 GameTest grid so this 17x22x15 structure never overlaps neighbor tests.
        BlockPos origin = helper.absolutePos(new BlockPos(1, 60, 1));
        DwarvenSteamOutpostPiece piece = new DwarvenSteamOutpostPiece(
                helper.getLevel().getStructureManager(), origin, Rotation.NONE);
        var box = piece.getBoundingBox();
        piece.postProcess(helper.getLevel(), null, null, RandomSource.create(),
                box, new ChunkPos(origin), origin);

        boolean foundTiles = false;
        boolean foundPillar = false;
        boolean foundEmber = false;
        boolean foundSconce = false;
        boolean foundRoofCopper = false;
        boolean foundSignalCampfire = false;
        BlockPos chestPos = null;

        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    BlockPos abs = new BlockPos(x, y, z);
                    BlockState state = helper.getLevel().getBlockState(abs);
                    Block block = state.getBlock();
                    if (block == ModBlocks.GILDED_FORGE_TILES.get()) {
                        foundTiles = true;
                    } else if (block == ModBlocks.FORGED_PILLAR.get()) {
                        foundPillar = true;
                    } else if (block == ModBlocks.EMBER_GRATE.get()) {
                        foundEmber = true;
                    } else if (block == ModBlocks.BRASS_SCONCE.get()) {
                        foundSconce = true;
                    } else if (block == Blocks.WEATHERED_CUT_COPPER_STAIRS) {
                        foundRoofCopper = true;
                    } else if (block == Blocks.CAMPFIRE) {
                        foundSignalCampfire = state.getValue(BlockStateProperties.LIT)
                                && state.getValue(BlockStateProperties.SIGNAL_FIRE);
                    } else if (block == Blocks.CHEST) {
                        chestPos = abs;
                    }
                }
            }
        }

        helper.assertTrue(foundTiles, "gilded forge tiles rug was not built");
        helper.assertTrue(foundPillar, "forged pillars were not built");
        helper.assertTrue(foundEmber, "ember grates were not built");
        helper.assertTrue(foundSconce, "brass sconces were not built");
        helper.assertTrue(foundRoofCopper, "weathered copper gable roof trim was not built");
        helper.assertTrue(foundSignalCampfire, "signal campfire in the chimney crown was not built lit");
        helper.assertTrue(chestPos != null, "loot chest was not built");

        BlockEntity chestEntity = helper.getLevel().getBlockEntity(chestPos);
        helper.assertTrue(chestEntity instanceof ChestBlockEntity,
                "chest block entity missing: " + chestEntity);
        helper.assertTrue(DwarvenSteamOutpostPiece.OUTPOST_LOOT_TABLE.equals(
                        ((ChestBlockEntity) chestEntity).getLootTable()),
                "chest loot table mismatch: " + ((ChestBlockEntity) chestEntity).getLootTable());

        var automatons = helper.getLevel().getEntitiesOfClass(SteamAutomatonEntity.class,
                new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1));
        helper.assertTrue(automatons.size() >= 1,
                "patrol automaton was not spawned: " + automatons.size());
        SteamAutomatonEntity automaton = automatons.get(0);
        helper.assertTrue(!automaton.isPlayerCreated(), "automaton must not be player-created");
        helper.assertTrue(automaton.getHomePos().isPresent(), "automaton home position is not set");

        helper.succeed();
    }
}
