package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModFluids;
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
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import com.kuronami.molta.transfer.MoltaFluidHandler;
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
            MoltaFluidHandler handler = topPart.getFluidHandler();
            helper.assertTrue(handler.getTankCapacity(0) == 32000,
                    "merged capacity is not 32000: " + handler.getTankCapacity(0));
            int filled = handler.fill(new MoltaFluidStack(Fluids.WATER, 20000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 20000, "fill through top part accepted " + filled);
            helper.assertTrue(controller.getFluidAmountMb() == 20000,
                    "controller amount is " + controller.getFluidAmountMb());
            MoltaFluidStack drained = tank(helper, new BlockPos(1, 3, 1)).getFluidHandler()
                    .drain(1000, MoltaFluidHandler.FluidAction.EXECUTE);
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
            left.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 10000), MoltaFluidHandler.FluidAction.EXECUTE);
            right.getFluidHandler().fill(new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 6000), MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(left.getFluidAmountMb() == 10000 && right.getFluidAmountMb() == 6000,
                    "side-by-side tanks did not keep independent fluids");
            int refusedLava = right.getFluidHandler().fill(new MoltaFluidStack(Fluids.LAVA, 1000), MoltaFluidHandler.FluidAction.EXECUTE);
            int refusedMolten = right.getFluidHandler().fill(new MoltaFluidStack(ModFluids.MOLTEN_IRON.get(), 1000), MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(refusedLava == 0 && refusedMolten == 0,
                    "cast iron tank must reject hot fluids (>=1000K), accepted lava=" + refusedLava + " molten=" + refusedMolten);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void tallColumnHoldsAndRemergesAfterBreak(GameTestHelper helper) {
        BlockPos base = new BlockPos(1, 1, 1);
        for (int dy = 0; dy < 8; dy++) {
            helper.setBlock(base.above(dy), ModBlocks.CAST_IRON_TANK.get());
        }
        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, base);
            helper.assertTrue(controller.isController(), "base is not the controller");
            helper.assertTrue(controller.getWidth() == 1 && controller.getHeight() == 8,
                    "1x8 did not form: " + controller.getWidth() + "x" + controller.getHeight());
            helper.assertTrue(controller.getCapacityMb() == 64000,
                    "1x8 capacity is " + controller.getCapacityMb());
            CastIronTankBlockEntity top = tank(helper, base.above(7));
            int filled = top.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 64000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 64000, "1x8 fill accepted " + filled);
            helper.destroyBlock(base.above(7));
            // Every block of a merged tank reports the controller total.
            int remaining = tank(helper, base).getFluidAmountMb();
            BlockPos abs = helper.absolutePos(base.above(7));
            int dropped = 0;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(1.5))) {
                if (entity.getItem().is(ModItems.CAST_IRON_TANK.get())) {
                    MoltaSimpleFluidContent saved = entity.getItem().get(ModDataComponents.TANK_FLUID.get());
                    if (saved != null && !saved.isEmpty()) {
                        dropped += saved.copy().getAmount();
                    }
                }
            }
            helper.assertTrue(remaining + dropped == 64000,
                    "1x8 break did not conserve: " + remaining + " + " + dropped);
            int expectedAfterRemege = remaining;
            helper.setBlock(base.above(7), ModBlocks.CAST_IRON_TANK.get());
            helper.runAfterDelay(10, () -> {
                CastIronTankBlockEntity remerged = tank(helper, base);
                helper.assertTrue(remerged.isController() && remerged.getWidth() == 1
                        && remerged.getHeight() == 8, "1x8 did not re-merge");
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
            int filled = controller.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 20000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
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
            MoltaSimpleFluidContent saved = dropped.get(ModDataComponents.TANK_FLUID.get());
            helper.assertTrue(saved != null && !saved.isEmpty(), "dropped item has no saved fluid");
            MoltaFluidStack savedFluid = saved.copy();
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
    public static void playerPlacementPlacesExactlyOneBlockAndExtendsVertically(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.CAST_IRON_TANK.get(), 4);
        BlockPos base = new BlockPos(2, 1, 2);
        BlockPos absBase = helper.absolutePos(base);
        helper.setBlock(base, ModBlocks.CAST_IRON_TANK.get());
        ModBlocks.CAST_IRON_TANK.get().setPlacedBy(helper.getLevel(), absBase,
                helper.getBlockState(base), player, stack);
        stack.shrink(1);
        helper.assertTrue(stack.getCount() == 3,
                "placement should consume exactly 1 item, remaining=" + stack.getCount());
        helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), base.above());

        // Stacking one more on top extends the column to 1x2.
        BlockPos second = base.above();
        BlockPos absSecond = helper.absolutePos(second);
        helper.setBlock(second, ModBlocks.CAST_IRON_TANK.get());
        ModBlocks.CAST_IRON_TANK.get().setPlacedBy(helper.getLevel(), absSecond,
                helper.getBlockState(second), player, stack);
        stack.shrink(1);
        helper.assertTrue(stack.getCount() == 2,
                "extending to 1x2 should consume 1 item, remaining=" + stack.getCount());

        helper.runAfterDelay(10, () -> {
            CastIronTankBlockEntity controller = tank(helper, base);
            helper.assertTrue(controller.isController(), "base is not controller");
            helper.assertTrue(controller.getWidth() == 1 && controller.getHeight() == 2,
                    "expected 1x2 tank, got " + controller.getWidth() + "x" + controller.getHeight());
            helper.assertTrue(controller.getCapacityMb() == 16000,
                    "expected 16000 mB, got " + controller.getCapacityMb());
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
            int filled = controller.getFluidHandler().fill(new MoltaFluidStack(Fluids.WATER, 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 4000, "fill accepted " + filled);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setShiftKeyDown(false);
            ItemStack stack = new ItemStack(ModItems.CAST_IRON_TANK.get(), 1);
            stack.set(ModDataComponents.TANK_FLUID.get(),
                    MoltaSimpleFluidContent.copyOf(new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 1000)));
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
