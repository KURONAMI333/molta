package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamVacuumBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaBreakerVacuumGameTests {

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    private static boolean chestHas(ChestBlockEntity chest, net.minecraft.world.item.Item item) {
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (chest.getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void steamBreakerMinesFrontBlockAndFeedsChest(GameTestHelper helper) {
        BlockPos breakerPos = new BlockPos(2, 2, 2);
        BlockPos targetPos = new BlockPos(3, 2, 2);
        BlockPos pipePos = new BlockPos(1, 2, 2);
        BlockPos chestPos = new BlockPos(1, 1, 2);
        helper.setBlock(breakerPos, ModBlocks.STEAM_BREAKER.get().defaultBlockState()
                .setValue(SteamBreakerBlock.FACING, Direction.EAST));
        helper.setBlock(targetPos, Blocks.COBBLESTONE);
        helper.setBlock(pipePos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.EAST, PipeConnection.NORMAL,
                Direction.DOWN, PipeConnection.NORMAL)));
        helper.setBlock(chestPos, Blocks.CHEST);
        SteamBreakerBlockEntity breaker = helper.getBlockEntity(breakerPos);
        int accepted = breaker.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(accepted > 0, "steam breaker refused steam");

        // Downward-facing breaker must leave bedrock untouched.
        BlockPos downBreakerPos = new BlockPos(1, 4, 3);
        BlockPos bedrockPos = new BlockPos(1, 3, 3);
        helper.setBlock(downBreakerPos, ModBlocks.STEAM_BREAKER.get().defaultBlockState()
                .setValue(SteamBreakerBlock.FACING, Direction.DOWN));
        helper.setBlock(bedrockPos, Blocks.BEDROCK);
        SteamBreakerBlockEntity downBreaker = helper.getBlockEntity(downBreakerPos);
        downBreaker.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);

        helper.succeedWhen(() -> {
            helper.assertBlockEntityData(chestPos,
                    (ChestBlockEntity chest) -> chestHas(chest, Items.COBBLESTONE),
                    () -> "breaker chest received no cobblestone");
            helper.assertTrue(helper.getBlockState(bedrockPos).is(Blocks.BEDROCK),
                    "steam breaker destroyed bedrock");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void steamVacuumPullsItemsAndFeedsChest(GameTestHelper helper) {
        BlockPos vacuumPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(1, 2, 2);
        BlockPos chestPos = new BlockPos(1, 1, 2);
        helper.setBlock(vacuumPos, ModBlocks.STEAM_VACUUM.get());
        helper.setBlock(pipePos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.EAST, PipeConnection.NORMAL,
                Direction.DOWN, PipeConnection.NORMAL)));
        helper.setBlock(chestPos, Blocks.CHEST);
        SteamVacuumBlockEntity vacuum = helper.getBlockEntity(vacuumPos);
        int accepted = vacuum.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(accepted > 0, "steam vacuum refused steam");

        BlockPos spawnPos = helper.absolutePos(new BlockPos(4, 2, 2));
        ItemEntity item = new ItemEntity(helper.getLevel(),
                spawnPos.getX() + 0.5, spawnPos.getY() + 0.5, spawnPos.getZ() + 0.5,
                new ItemStack(Items.COBBLESTONE, 4));
        item.setPickUpDelay(0);
        item.setNoGravity(true);
        item.setDeltaMovement(Vec3.ZERO);
        // Another test's passenger can wander into this cell; forbid player pickup entirely.
        item.setTarget(UUID.randomUUID());
        helper.getLevel().addFreshEntity(item);

        helper.succeedWhen(() -> helper.assertBlockEntityData(chestPos,
                (ChestBlockEntity chest) -> chestHas(chest, Items.COBBLESTONE),
                () -> "vacuum chest received no cobblestone"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void breakerRefusesMachinePartBlock(GameTestHelper helper) {
        BlockPos breakerPos = new BlockPos(2, 2, 2);
        BlockPos targetPos = new BlockPos(3, 2, 2);
        helper.setBlock(breakerPos, ModBlocks.STEAM_BREAKER.get().defaultBlockState()
                .setValue(SteamBreakerBlock.FACING, Direction.EAST));
        helper.setBlock(targetPos, ModBlocks.MACHINE_PART.get());
        SteamBreakerBlockEntity breaker = helper.getBlockEntity(breakerPos);
        int accepted = breaker.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(accepted > 0, "steam breaker refused steam");

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(helper.getBlockState(targetPos).is(ModBlocks.MACHINE_PART.get()),
                    "steam breaker destroyed a machine part block");
            helper.assertTrue(breaker.getSteamTank().getFluidAmount() == 2000,
                    "steam breaker spent steam on a machine part block");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void breakerWaitsWithoutDestroyingWhenOutputFull(GameTestHelper helper) {
        BlockPos breakerPos = new BlockPos(2, 2, 2);
        BlockPos targetPos = new BlockPos(3, 2, 2);
        helper.setBlock(breakerPos, ModBlocks.STEAM_BREAKER.get().defaultBlockState()
                .setValue(SteamBreakerBlock.FACING, Direction.EAST));
        helper.setBlock(targetPos, Blocks.COBBLESTONE);
        SteamBreakerBlockEntity breaker = helper.getBlockEntity(breakerPos);
        for (int slot = 0; slot < breaker.getInventory().getSlots(); slot++) {
            breaker.getInventory().setStackInSlot(slot, new ItemStack(Items.STONE, 64));
        }
        breaker.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2000),
                IFluidHandler.FluidAction.EXECUTE);

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(helper.getBlockState(targetPos).is(Blocks.COBBLESTONE),
                    "steam breaker destroyed a block while its output buffer was full");
            for (int slot = 0; slot < breaker.getInventory().getSlots(); slot++) {
                ItemStack stack = breaker.getInventory().getStackInSlot(slot);
                helper.assertTrue(stack.is(Items.STONE) && stack.getCount() == 64,
                        "steam breaker changed a full buffer slot");
            }
            helper.assertTrue(breaker.getSteamTank().getFluidAmount() > 0,
                    "steam breaker drained all steam while blocked");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void vacuumDoesNotConsumeSteamWhenIdle(GameTestHelper helper) {
        BlockPos vacuumPos = new BlockPos(2, 2, 2);
        helper.setBlock(vacuumPos, ModBlocks.STEAM_VACUUM.get());
        SteamVacuumBlockEntity vacuum = helper.getBlockEntity(vacuumPos);
        int accepted = vacuum.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(accepted > 0, "steam vacuum refused steam");

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(vacuum.getSteamTank().getFluidAmount() == 1000,
                    "idle steam vacuum consumed steam");
            helper.assertTrue(!vacuum.isActive(), "idle steam vacuum reported active");
            helper.succeed();
        });
    }
}
