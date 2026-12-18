package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamScavengerDockBlock;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaScavengerDockGameTests {

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= 5; x++) {
            for (int z = 0; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static void placeDock(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.STEAM_SCAVENGER_DOCK.get().defaultBlockState()
                .setValue(SteamScavengerDockBlock.FACING, Direction.NORTH));
    }

    private static BlockState itemPipeState(Block block, Map<Direction, PipeConnection> connections) {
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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void scavengerDockDispatchesBotAndAutoPushesToPipe(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(3, 2, 2);
        BlockPos chestPos = new BlockPos(4, 2, 2);
        placeDock(helper, dockPos);
        helper.setBlock(chestPos, Blocks.CHEST);
        helper.setBlock(pipePos, itemPipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 1000), IFluidHandler.FluidAction.EXECUTE);

        BlockPos dockAbs = helper.absolutePos(dockPos);
        ItemEntity loot = new ItemEntity(helper.getLevel(), dockAbs.getX() + 0.5D, dockAbs.getY() + 1.1D,
                dockAbs.getZ() + 0.5D, new ItemStack(Items.COBBLESTONE, 4));
        loot.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(loot);

        helper.succeedWhen(() -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "scavenger bot was not deployed by the dock");
            helper.assertBlockEntityData(dockPos,
                    (SteamScavengerDockBlockEntity be) -> be.getSteamAmount() == 990,
                    () -> "scavenger bot did not spend 10 mB of dock steam for one pickup");
            helper.assertBlockEntityData(chestPos,
                    (ChestBlockEntity be) -> chestHas(be, Items.COBBLESTONE),
                    () -> "scavenged cobblestone did not reach the chest through the item pipe");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void scavengerDockParksBotOnPedestal(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(2, 2, 2);
        placeDock(helper, dockPos);
        BlockPos dockAbs = helper.absolutePos(dockPos);

        helper.runAfterDelay(5, () -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "scavenger bot was not deployed by the dock");
            ScavengerBotEntity bot = bots.get(0);
            helper.assertTrue(bot.isDocked(), "idle scavenger bot should be docked");
            double expectedY = dockAbs.getY() + 0.1875D;
            helper.assertTrue(Math.abs(bot.getY() - expectedY) < 0.05D,
                    "scavenger bot is not parked on the dock pedestal: y=" + bot.getY()
                            + " expected=" + expectedY);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void scavengerDockRemovalCleansUpBotAndDropsLoot(GameTestHelper helper) {
        layFloor(helper);
        BlockPos dockPos = new BlockPos(3, 2, 2);
        placeDock(helper, dockPos);
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(dockPos);
        dock.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        dock.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2));
        BlockPos dockAbs = helper.absolutePos(dockPos);

        helper.runAfterDelay(5, () -> {
            List<ScavengerBotEntity> bots = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                    new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
            helper.assertTrue(!bots.isEmpty(), "scavenger bot was not deployed before dock removal");
            bots.get(0).getCargo().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 3));
            helper.setBlock(dockPos, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(10, () -> {
                List<ScavengerBotEntity> remaining = helper.getLevel().getEntitiesOfClass(ScavengerBotEntity.class,
                        new AABB(dockAbs).inflate(16.0D), bot -> dockAbs.equals(bot.getDockPos()));
                helper.assertTrue(remaining.isEmpty(), "scavenger bot survived dock removal");
                List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new AABB(dockAbs).inflate(3.0D));
                int iron = 0;
                int cobble = 0;
                for (ItemEntity drop : drops) {
                    if (drop.getItem().is(Items.IRON_INGOT)) {
                        iron += drop.getItem().getCount();
                    } else if (drop.getItem().is(Items.COBBLESTONE)) {
                        cobble += drop.getItem().getCount();
                    }
                }
                helper.assertTrue(iron == 2, "dock inventory loot was not dropped: iron=" + iron);
                helper.assertTrue(cobble == 3, "bot cargo was not dropped: cobblestone=" + cobble);
                helper.succeed();
            });
        });
    }
}
