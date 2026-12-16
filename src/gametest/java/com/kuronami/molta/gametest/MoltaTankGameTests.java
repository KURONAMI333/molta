package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
        for (int dy = 0; dy < 4; dy++) {
            helper.setBlock(new BlockPos(1, 1 + dy, 1), ModBlocks.CAST_IRON_TANK.get());
        }
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(1, 1, 1));
            helper.assertTrue(controller.isController(), "bottom block is not the controller");
            helper.assertTrue(controller.getWidth() == 1 && controller.getHeight() == 4,
                    "merged tank is not 1x4");
            CastIronTankBlockEntity topPart = tank(helper, new BlockPos(1, 4, 1));
            helper.assertTrue(!topPart.isController(), "top part is unexpectedly a controller");
            IFluidHandler handler = topPart.getFluidHandler();
            helper.assertTrue(handler.getTankCapacity(0) == 32000,
                    "merged capacity is not 32000: " + handler.getTankCapacity(0));
            int filled = handler.fill(new FluidStack(Fluids.WATER, 20000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 20000, "fill through top part accepted " + filled);
            helper.assertTrue(controller.getFluidAmountMb() == 20000,
                    "controller amount is " + controller.getFluidAmountMb());
            FluidStack drained = tank(helper, new BlockPos(1, 3, 1)).getFluidHandler()
                    .drain(1000, IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(drained.getAmount() == 1000, "drain through part took " + drained.getAmount());
            helper.assertTrue(controller.getFluidAmountMb() == 19000,
                    "controller amount after drain is " + controller.getFluidAmountMb());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void lShapedFootprintStaysIndependent(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(1, 2, 2), ModBlocks.CAST_IRON_TANK.get());
        // The column merges first; the horizontal block arrives in a later tick,
        // so its L-shaped union is judged against a finished 1x2.
        helper.runAfterDelay(5, () -> helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get()));
        helper.runAfterDelay(15, () -> {
            CastIronTankBlockEntity left = tank(helper, new BlockPos(1, 1, 2));
            CastIronTankBlockEntity right = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(left.isController() && left.getWidth() == 1 && left.getHeight() == 2,
                    "left column did not stay independent 1x2");
            helper.assertTrue(right.isController() && right.getWidth() == 1 && right.getHeight() == 1,
                    "right block did not stay an independent 1x1");
            left.getFluidHandler().fill(new FluidStack(Fluids.WATER, 10000), IFluidHandler.FluidAction.EXECUTE);
            right.getFluidHandler().fill(new FluidStack(Fluids.LAVA, 6000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(left.getFluidAmountMb() == 10000 && right.getFluidAmountMb() == 6000,
                    "side-by-side tanks did not keep independent fluids");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void twoByTwoByTwoFormsHoldsAndRemerges(GameTestHelper helper) {
        BlockPos base = new BlockPos(1, 1, 1);
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    helper.setBlock(base.offset(dx, dy, dz), ModBlocks.CAST_IRON_TANK.get());
                }
            }
        }
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, base);
            helper.assertTrue(controller.isController(), "base is not the controller");
            helper.assertTrue(controller.getWidth() == 2 && controller.getHeight() == 2,
                    "2x2x2 did not form: " + controller.getWidth() + "x" + controller.getHeight());
            helper.assertTrue(controller.getCapacityMb() == 64000,
                    "2x2x2 capacity is " + controller.getCapacityMb());
            CastIronTankBlockEntity corner = tank(helper, base.offset(1, 1, 1));
            int filled = corner.getFluidHandler().fill(new FluidStack(Fluids.WATER, 64000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 64000, "2x2x2 fill accepted " + filled);
            helper.assertTrue(controller.getFluidAmountMb() == 64000,
                    "2x2x2 amount is " + controller.getFluidAmountMb());

            helper.destroyBlock(base.offset(1, 1, 1));
            int remaining = 0;
            for (int dy = 0; dy <= 1; dy++) {
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        if (dx == 1 && dy == 1 && dz == 1) {
                            continue;
                        }
                        remaining += tank(helper, base.offset(dx, dy, dz)).getFluidAmountMb();
                    }
                }
            }
            BlockPos abs = helper.absolutePos(base.offset(1, 1, 1));
            int dropped = 0;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(1.5))) {
                if (entity.getItem().is(ModItems.CAST_IRON_TANK.get())) {
                    SimpleFluidContent saved = entity.getItem().get(ModDataComponents.TANK_FLUID.get());
                    if (saved != null && !saved.isEmpty()) {
                        dropped += saved.copy().getAmount();
                    }
                }
            }
            helper.assertTrue(remaining + dropped == 64000,
                    "2x2x2 break did not conserve: " + remaining + " + " + dropped);

            int expectedAfterRemege = remaining;
            helper.setBlock(base.offset(1, 1, 1), ModBlocks.CAST_IRON_TANK.get());
            helper.runAfterDelay(10, () -> {
                CastIronTankBlockEntity remerged = tank(helper, base);
                helper.assertTrue(remerged.isController() && remerged.getWidth() == 2
                        && remerged.getHeight() == 2, "2x2x2 did not re-merge");
                helper.assertTrue(remerged.getFluidAmountMb() == expectedAfterRemege,
                        "re-merged amount is " + remerged.getFluidAmountMb() + ", expected " + expectedAfterRemege);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void threeByThreeByThreeFormsHoldsAndRemerges(GameTestHelper helper) {
        BlockPos base = new BlockPos(1, 1, 1);
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = 0; dx <= 2; dx++) {
                for (int dz = 0; dz <= 2; dz++) {
                    helper.setBlock(base.offset(dx, dy, dz), ModBlocks.CAST_IRON_TANK.get());
                }
            }
        }
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, base);
            helper.assertTrue(controller.isController(), "base is not the controller");
            helper.assertTrue(controller.getWidth() == 3 && controller.getHeight() == 3,
                    "3x3x3 did not form: " + controller.getWidth() + "x" + controller.getHeight());
            helper.assertTrue(controller.getCapacityMb() == 216000,
                    "3x3x3 capacity is " + controller.getCapacityMb());
            int filled = controller.getFluidHandler().fill(new FluidStack(Fluids.WATER, 216000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 216000, "3x3x3 fill accepted " + filled);
            helper.destroyBlock(base.offset(2, 2, 2));
            int remaining = 0;
            for (int dy = 0; dy <= 2; dy++) {
                for (int dx = 0; dx <= 2; dx++) {
                    for (int dz = 0; dz <= 2; dz++) {
                        if (dx == 2 && dy == 2 && dz == 2) {
                            continue;
                        }
                        remaining += tank(helper, base.offset(dx, dy, dz)).getFluidAmountMb();
                    }
                }
            }
            BlockPos abs = helper.absolutePos(base.offset(2, 2, 2));
            int dropped = 0;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(1.5))) {
                if (entity.getItem().is(ModItems.CAST_IRON_TANK.get())) {
                    SimpleFluidContent saved = entity.getItem().get(ModDataComponents.TANK_FLUID.get());
                    if (saved != null && !saved.isEmpty()) {
                        dropped += saved.copy().getAmount();
                    }
                }
            }
            helper.assertTrue(remaining + dropped == 216000,
                    "3x3x3 break did not conserve: " + remaining + " + " + dropped);
            int expectedAfterRemege = remaining;
            helper.setBlock(base.offset(2, 2, 2), ModBlocks.CAST_IRON_TANK.get());
            helper.runAfterDelay(10, () -> {
                CastIronTankBlockEntity remerged = tank(helper, base);
                helper.assertTrue(remerged.isController() && remerged.getWidth() == 3
                        && remerged.getHeight() == 3, "3x3x3 did not re-merge");
                helper.assertTrue(remerged.getFluidAmountMb() == expectedAfterRemege,
                        "re-merged amount is " + remerged.getFluidAmountMb() + ", expected " + expectedAfterRemege);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void breakingRemovesShareAndConserves(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 3, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(controller.getHeight() == 3, "1x3 column did not merge");
            helper.assertTrue(controller.getCapacityMb() == 24000,
                    "1x3 capacity is not 24000: " + controller.getCapacityMb());
            int filled = controller.getFluidHandler().fill(new FluidStack(Fluids.WATER, 20000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 20000, "fill accepted " + filled);
            helper.destroyBlock(new BlockPos(2, 3, 2));
            CastIronTankBlockEntity lower = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(lower.isController() && lower.getHeight() == 2,
                    "remaining column is not a 1x2 controller after break");
            helper.assertTrue(lower.getFluidAmountMb() == 16000,
                    "remaining amount is " + lower.getFluidAmountMb());
            BlockPos abs = helper.absolutePos(new BlockPos(2, 3, 2));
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
            helper.assertTrue(lower.getFluidAmountMb() + savedFluid.getAmount() == 20000,
                    "fluid was not conserved");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void breaking1x2CollapsesBothPreventing1x1Stub(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(controller.getHeight() == 2, "1x2 column did not merge");
            int filled = controller.getFluidHandler().fill(new FluidStack(Fluids.WATER, 12000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 12000, "fill accepted " + filled);
            helper.destroyBlock(new BlockPos(2, 2, 2));
            helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), new BlockPos(2, 2, 2));
            helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), new BlockPos(2, 1, 2));
            BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
            int savedTotal = 0;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(1.5))) {
                if (entity.getItem().is(ModItems.CAST_IRON_TANK.get())) {
                    SimpleFluidContent saved = entity.getItem().get(ModDataComponents.TANK_FLUID.get());
                    if (saved != null && !saved.isEmpty()) {
                        savedTotal += saved.copy().getAmount();
                    } else {
                        savedTotal += 0;
                    }
                }
            }
            helper.assertTrue(savedTotal == 12000,
                    "dropped tank items do not conserve 12000 mB: " + savedTotal);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void rightClickTankWithTankStacksOnTop(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(controller.getHeight() == 2, "1x2 column did not merge");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setShiftKeyDown(false);
            ItemStack stack = new ItemStack(ModItems.CAST_IRON_TANK.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos clicked = helper.absolutePos(new BlockPos(2, 1, 2));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
            var result = helper.getBlockState(new BlockPos(2, 1, 2)).useItemOn(stack, helper.getLevel(),
                    player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(result.consumesAction(), "tank-on-tank right-click did not consume");
            helper.assertTrue(stack.getCount() == 1,
                    "stacking did not consume exactly one tank item: " + stack.getCount());
            helper.assertBlockPresent(ModBlocks.CAST_IRON_TANK.get(), new BlockPos(2, 3, 2));
            CastIronTankBlockEntity merged = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(merged.isController() && merged.getHeight() == 3,
                    "stacked tank did not merge into 1x3: height=" + merged.getHeight());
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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void stackingTankWithDifferentFluidFailsWithoutConsuming(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.setBlock(new BlockPos(2, 2, 2), ModBlocks.CAST_IRON_TANK.get());
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(controller.isController() && controller.getHeight() == 2,
                    "1x2 column did not merge");
            int filled = controller.getFluidHandler().fill(new FluidStack(Fluids.WATER, 4000),
                    IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "fill accepted " + filled);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setShiftKeyDown(false);
            ItemStack stack = new ItemStack(ModItems.CAST_IRON_TANK.get(), 1);
            stack.set(ModDataComponents.TANK_FLUID.get(),
                    SimpleFluidContent.copyOf(new FluidStack(Fluids.LAVA, 1000)));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos clicked = helper.absolutePos(new BlockPos(2, 1, 2));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
            var result = helper.getBlockState(new BlockPos(2, 1, 2)).useItemOn(stack, helper.getLevel(),
                    player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(result == net.minecraft.world.ItemInteractionResult.FAIL,
                    "stacking a lava-saved tank onto a water tank did not FAIL: " + result);
            helper.assertTrue(stack.getCount() == 1,
                    "failed stacking consumed the tank item: " + stack.getCount());
            helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), new BlockPos(2, 3, 2));
            helper.assertTrue(controller.getFluidAmountMb() == 4000,
                    "failed stacking changed tank fluid: " + controller.getFluidAmountMb());
            helper.succeed();
        });
    }
}
