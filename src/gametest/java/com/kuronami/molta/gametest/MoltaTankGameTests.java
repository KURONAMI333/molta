package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaTankGameTests {

    private static CastIronTankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void mergedTankSharesOneCapacity(GameTestHelper helper) {
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                for (int dz = 0; dz < 2; dz++) {
                    helper.setBlock(new BlockPos(1 + dx, 1 + dy, 1 + dz),
                            ModBlocks.CAST_IRON_TANK.get());
                }
            }
        }
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(1, 1, 1));
            helper.assertTrue(controller.isController(), "min corner is not the controller");
            helper.assertTrue(controller.getWidth() == 2 && controller.getHeight() == 2,
                    "merged tank is not 2x2");
            CastIronTankBlockEntity part = tank(helper, new BlockPos(2, 2, 2));
            helper.assertTrue(!part.isController(), "far part is unexpectedly a controller");
            IFluidHandler handler = part.getFluidHandler();
            helper.assertTrue(handler.getTankCapacity(0) == 64000,
                    "merged capacity is not 64000: " + handler.getTankCapacity(0));
            int filled = handler.fill(new FluidStack(Fluids.WATER, 20000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 20000, "fill through part accepted " + filled);
            helper.assertTrue(controller.getFluidAmountMb() == 20000,
                    "controller amount is " + controller.getFluidAmountMb());
            FluidStack drained = tank(helper, new BlockPos(1, 2, 2)).getFluidHandler()
                    .drain(1000, IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(drained.getAmount() == 1000, "drain through part took " + drained.getAmount());
            helper.assertTrue(controller.getFluidAmountMb() == 19000,
                    "controller amount after drain is " + controller.getFluidAmountMb());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void nonPrismPlacementKeepsExistingTank(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(1, 1, 3), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 1, 3), ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(1, 1, 2));
            helper.assertTrue(controller.getWidth() == 2 && controller.getHeight() == 1,
                    "2x2x1 base did not merge");
            int filled = controller.getFluidHandler().fill(new FluidStack(Fluids.WATER, 32000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 32000, "base fill accepted " + filled);
            helper.setBlock(new BlockPos(3, 1, 2), ModBlocks.CAST_IRON_TANK.get());
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(controller.getWidth() == 2 && controller.getHeight() == 1,
                        "existing tank changed after non-prism placement");
                helper.assertTrue(controller.getFluidAmountMb() == 32000,
                        "existing fluid changed to " + controller.getFluidAmountMb());
                CastIronTankBlockEntity part = tank(helper, new BlockPos(2, 1, 3));
                helper.assertTrue(part.getCapacityMb() == 32000,
                        "existing capacity changed to " + part.getCapacityMb());
                CastIronTankBlockEntity extra = tank(helper, new BlockPos(3, 1, 2));
                helper.assertTrue(extra.isController(), "extra block is not independent");
                helper.assertTrue(extra.getCapacityMb() == 8000,
                        "extra capacity is " + extra.getCapacityMb());
                helper.assertTrue(extra.getFluidAmountMb() == 0,
                        "extra block holds fluid: " + extra.getFluidAmountMb());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void breakingRemovesShareAndConserves(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(controller.getHeight() == 2, "1x2 column did not merge");
            int filled = controller.getFluidHandler().fill(new FluidStack(Fluids.WATER, 12000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 12000, "fill accepted " + filled);
            helper.destroyBlock(new BlockPos(2, 2, 2));
            CastIronTankBlockEntity lower = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(lower.isController() && lower.getHeight() == 1,
                    "lower block is not a 1x1x1 controller after break");
            helper.assertTrue(lower.getFluidAmountMb() == 8000,
                    "lower amount is " + lower.getFluidAmountMb());
            BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
            ItemStack dropped = null;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(1.5))) {
                if (entity.getItem().is(ModItems.CAST_IRON_TANK.get())) {
                    dropped = entity.getItem();
                }
            }
            helper.assertTrue(dropped != null, "no tank item dropped");
            SimpleFluidContent saved = dropped.get(ModDataComponents.TANK_FLUID.get());
            helper.assertTrue(saved != null && !saved.isEmpty(), "dropped item has no saved fluid");
            FluidStack savedFluid = saved.copy();
            helper.assertTrue(savedFluid.getFluid() == Fluids.WATER,
                    "saved fluid is not water");
            helper.assertTrue(savedFluid.getAmount() == 4000,
                    "saved amount is " + savedFluid.getAmount());
            helper.assertTrue(lower.getFluidAmountMb() + savedFluid.getAmount() == 12000,
                    "fluid was not conserved");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void playerPlacementDefaultsTo1x2AndExtendsTo1x3(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.CAST_IRON_TANK.get(), 4);
        BlockPos base = new BlockPos(2, 1, 2);
        BlockPos absBase = helper.absolutePos(base);
        // Simulate BlockItem placing base block then calling setPlacedBy (shrinks 1 for upper + 1 by caller)
        helper.setBlock(base, ModBlocks.CAST_IRON_TANK.get());
        ModBlocks.CAST_IRON_TANK.get().setPlacedBy(helper.getLevel(), absBase,
                helper.getBlockState(base), player, stack);
        stack.shrink(1);
        helper.assertTrue(stack.getCount() == 2,
                "default 1x2 placement should consume 2 items, remaining=" + stack.getCount());
        helper.assertBlockPresent(ModBlocks.CAST_IRON_TANK.get(), base.above());

        // Extending on top of the 1x2 tank adds exactly 1 block -> 1x3
        BlockPos third = base.above(2);
        BlockPos absThird = helper.absolutePos(third);
        helper.setBlock(third, ModBlocks.CAST_IRON_TANK.get());
        ModBlocks.CAST_IRON_TANK.get().setPlacedBy(helper.getLevel(), absThird,
                helper.getBlockState(third), player, stack);
        stack.shrink(1);
        helper.assertTrue(stack.getCount() == 1,
                "extending to 1x3 should consume 1 item, remaining=" + stack.getCount());
        helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), base.above(3));

        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, base);
            helper.assertTrue(controller.isController(), "base is not controller");
            helper.assertTrue(controller.getWidth() == 1 && controller.getHeight() == 3,
                    "expected 1x3 tank, got " + controller.getWidth() + "x" + controller.getHeight());
            helper.assertTrue(controller.getCapacityMb() == 24000,
                    "expected 24000 mB, got " + controller.getCapacityMb());
            helper.succeed();
        });
    }
}
