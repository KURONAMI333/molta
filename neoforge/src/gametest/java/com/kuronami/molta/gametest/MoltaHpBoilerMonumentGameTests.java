package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * High-pressure boiler monument: formation swaps casing/lead shell cells for
 * hp_boiler_part placeholders, and breaking any shell cell (part, controller,
 * or vent) restores every surviving cell to its original block.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaHpBoilerMonumentGameTests {

    /**
     * Builds a hollow 3xh x3 shell at {@code origin}: bronze casing everywhere
     * except the controller cell (bottom center), the vent cell (top center),
     * one lead block at the (0,0,0) corner, and the air interior column.
     * Returns the controller position.
     */
    private static BlockPos buildShell(GameTestHelper helper, BlockPos origin, int height) {
        BlockPos controllerPos = origin.offset(1, 0, 1);
        BlockPos ventPos = origin.offset(1, height - 1, 1);
        BlockPos leadPos = origin.offset(0, 0, 0);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                for (int y = 0; y < height; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    if (x == 1 && z == 1 && y >= 1 && y < height - 1) {
                        helper.setBlock(p, Blocks.AIR.defaultBlockState());
                    } else if (p.equals(leadPos)) {
                        helper.setBlock(p, ModBlocks.LEAD_BLOCK.get().defaultBlockState());
                    } else if (!p.equals(controllerPos) && !p.equals(ventPos)) {
                        helper.setBlock(p, ModBlocks.BRONZE_CASING.get().defaultBlockState());
                    }
                }
            }
        }
        helper.setBlock(controllerPos, ModBlocks.HIGH_PRESSURE_BOILER_CONTROLLER.get().defaultBlockState());
        helper.setBlock(ventPos, ModBlocks.HIGH_PRESSURE_BOILER_VENT.get().defaultBlockState());
        return controllerPos;
    }

    private static boolean isPart(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).is(ModBlocks.HP_BOILER_PART.get());
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void formingReplacesShellWithPartsAndBreakRestoresAll(GameTestHelper helper) {
        BlockPos origin = new BlockPos(2, 1, 2);
        BlockPos controllerPos = buildShell(helper, origin, 3);
        BlockPos leadPos = origin.offset(0, 0, 0);
        BlockPos samplePartPos = origin.offset(0, 0, 1);
        BlockPos otherPartPos = origin.offset(2, 0, 0);
        AtomicBoolean broken = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            if (!broken.get()) {
                HighPressureBoilerBlockEntity boiler = helper.getBlockEntity(controllerPos);
                boolean formed = boiler != null && boiler.getStructureHeight() == 3
                        && isPart(helper, samplePartPos)
                        && helper.getBlockState(controllerPos)
                                .getValue(HighPressureBoilerControllerBlock.FORMED);
                helper.assertTrue(formed,
                        "h3 shell must form (height=3, parts placed, FORMED=true)");
                HpBoilerPartBlockEntity samplePart = helper.getBlockEntity(samplePartPos);
                helper.assertTrue(samplePart != null
                                && samplePart.originalBlock() == ModBlocks.BRONZE_CASING.get(),
                        "bronze cell placeholder must record bronze_casing as its original");
                HpBoilerPartBlockEntity leadPart = helper.getBlockEntity(leadPos);
                helper.assertTrue(leadPart != null
                                && leadPart.originalBlock() == ModBlocks.LEAD_BLOCK.get(),
                        "lead cell placeholder must record lead_block as its original");
                broken.set(true);
                helper.setBlock(samplePartPos, Blocks.AIR.defaultBlockState());
            }
            helper.assertBlockPresent(ModBlocks.BRONZE_CASING.get(), otherPartPos);
            helper.assertBlockPresent(ModBlocks.LEAD_BLOCK.get(), leadPos);
            helper.assertBlockPresent(Blocks.AIR, samplePartPos);
            BlockPos sampleWorldPos = helper.absolutePos(samplePartPos);
            boolean dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                            new AABB(sampleWorldPos.getX(), sampleWorldPos.getY(),
                                    sampleWorldPos.getZ(), sampleWorldPos.getX() + 1,
                                    sampleWorldPos.getY() + 1, sampleWorldPos.getZ() + 1)
                                    .inflate(1.5))
                    .stream().anyMatch(e -> e.getItem().getItem() == ModBlocks.BRONZE_CASING.get().asItem());
            helper.assertTrue(dropped, "broken part cell must drop its original bronze casing");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void height4FormsAndControllerBreakRestoresAll(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1, 1, 1);
        BlockPos controllerPos = buildShell(helper, origin, 4);
        BlockPos leadPos = origin.offset(0, 0, 0);
        BlockPos samplePartPos = origin.offset(0, 3, 0);
        AtomicBoolean broken = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            HighPressureBoilerBlockEntity boiler = helper.getBlockEntity(controllerPos);
            boolean formed = boiler != null && boiler.getStructureHeight() == 4
                    && isPart(helper, samplePartPos) && isPart(helper, leadPos);
            helper.assertTrue(formed, "h4 shell must form (height=4, parts placed)");
            if (!broken.get()) {
                broken.set(true);
                helper.setBlock(controllerPos, Blocks.AIR.defaultBlockState());
            }
            helper.assertBlockPresent(ModBlocks.BRONZE_CASING.get(), samplePartPos);
            helper.assertBlockPresent(ModBlocks.LEAD_BLOCK.get(), leadPos);
            helper.assertBlockPresent(Blocks.AIR, controllerPos);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void height5FormsAndVentBreakRestoresAll(GameTestHelper helper) {
        BlockPos origin = new BlockPos(2, 1, 2);
        BlockPos controllerPos = buildShell(helper, origin, 5);
        BlockPos ventPos = origin.offset(1, 4, 1);
        BlockPos leadPos = origin.offset(0, 0, 0);
        BlockPos samplePartPos = origin.offset(2, 4, 2);
        AtomicBoolean broken = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            HighPressureBoilerBlockEntity boiler = helper.getBlockEntity(controllerPos);
            boolean formed = boiler != null && boiler.getStructureHeight() == 5
                    && isPart(helper, samplePartPos) && isPart(helper, leadPos);
            helper.assertTrue(formed, "h5 shell must form (height=5, parts placed)");
            if (!broken.get()) {
                broken.set(true);
                helper.setBlock(ventPos, Blocks.AIR.defaultBlockState());
            }
            helper.assertBlockPresent(ModBlocks.BRONZE_CASING.get(), samplePartPos);
            helper.assertBlockPresent(ModBlocks.LEAD_BLOCK.get(), leadPos);
            helper.assertBlockPresent(Blocks.AIR, ventPos);
        });
    }
}
