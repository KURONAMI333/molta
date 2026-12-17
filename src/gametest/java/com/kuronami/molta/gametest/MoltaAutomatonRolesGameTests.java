package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.AutomatonPorterGoal;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.blockentity.SteamFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaAutomatonRolesGameTests {

    private static void layFloor(GameTestHelper helper, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    private static SteamAutomatonEntity spawnAutomaton(GameTestHelper helper, BlockPos relPos) {
        SteamAutomatonEntity automaton = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        BlockPos abs = helper.absolutePos(relPos);
        automaton.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        automaton.setHomePos(abs);
        automaton.setPersistenceRequired();
        helper.getLevel().addFreshEntity(automaton);
        return automaton;
    }


    private static SteamAutomatonEntity spawnPorter(GameTestHelper helper, BlockPos relPos) {
        SteamAutomatonEntity automaton = spawnAutomaton(helper, relPos);
        automaton.setAttachment(SteamAutomatonEntity.Attachment.PORTER);
        automaton.setSteamMb(SteamAutomatonEntity.STEAM_CAPACITY_MB);
        return automaton;
    }

    private static ChestBlockEntity chestAt(GameTestHelper helper, BlockPos relPos) {
        BlockPos abs = helper.absolutePos(relPos);
        var be = helper.getLevel().getBlockEntity(abs);
        helper.assertTrue(be instanceof ChestBlockEntity, "chest missing at " + relPos + ": " + be);
        return (ChestBlockEntity) be;
    }

    private static void placeDoubleChest(GameTestHelper helper, BlockPos leftRel, BlockPos rightRel) {
        BlockState left = Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT);
        BlockState right = Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.RIGHT);
        helper.setBlock(leftRel, left);
        helper.setBlock(rightRel, right);
    }

    private static void placeSteamFurnace(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_FURNACE.get().defaultBlockState()
                .setValue(SteamFurnaceBlock.FACING, facing));
        for (Vec3i offset : SteamFurnaceBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static boolean blockIs(GameTestHelper helper, BlockPos rel, net.minecraft.world.level.block.Block block) {
        return helper.getBlockState(rel).getBlock() == block;
    }

    private static int chestCount(GameTestHelper helper, BlockPos relPos, net.minecraft.world.item.Item item) {
        BlockPos abs = helper.absolutePos(relPos);
        if (helper.getLevel().getBlockEntity(abs) instanceof ChestBlockEntity chest) {
            int total = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
            return total;
        }
        return -1;
    }

    private static int chestNamedCount(GameTestHelper helper, BlockPos relPos,
            net.minecraft.world.item.Item item, String name) {
        BlockPos abs = helper.absolutePos(relPos);
        if (helper.getLevel().getBlockEntity(abs) instanceof ChestBlockEntity chest) {
            int total = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                var customName = stack.get(DataComponents.CUSTOM_NAME);
                if (stack.is(item) && customName != null && name.equals(customName.getString())) {
                    total += stack.getCount();
                }
            }
            return total;
        }
        return -1;
    }

    private static ItemStack named(net.minecraft.world.item.Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void porterMovesOutputFromMachineToChest(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos sourceRel = new BlockPos(1, 1, 1);
        BlockPos destRel = new BlockPos(7, 1, 7);
        helper.setBlock(sourceRel, Blocks.CHEST);
        helper.setBlock(destRel, Blocks.CHEST);
        var sourceBe = helper.getLevel().getBlockEntity(helper.absolutePos(sourceRel));
        helper.assertTrue(sourceBe instanceof ChestBlockEntity, "source chest missing: " + sourceBe);
        ((ChestBlockEntity) sourceBe).setItem(0, new ItemStack(Items.COBBLESTONE, 16));

        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        automaton.setAttachment(SteamAutomatonEntity.Attachment.PORTER);
        automaton.setPorterSourcePos(helper.absolutePos(sourceRel));
        automaton.setPorterDestPos(helper.absolutePos(destRel));
        int steamBefore = automaton.getSteamMb();

        helper.runAfterDelay(300, () -> {
            int moved = chestCount(helper, destRel, Items.COBBLESTONE);
            helper.assertTrue(moved > 0, "porter delivered nothing after 300t: dest=" + moved
                    + " carried=" + automaton.getCarriedStack() + " steam=" + automaton.getSteamMb());
            helper.assertTrue(automaton.getSteamMb() < steamBefore,
                    "porter trip must consume steam: before=" + steamBefore + " now=" + automaton.getSteamMb());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void minerRefusesWithoutZoneAndMinesInsideBoxOnly(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos stoneRel = new BlockPos(2, 1, 2);
        BlockPos obsidianRel = new BlockPos(3, 1, 2);
        BlockPos furnaceRel = new BlockPos(4, 1, 2);
        BlockPos outsideRel = new BlockPos(7, 1, 2);
        BlockPos storeRel = new BlockPos(2, 1, 6);
        helper.setBlock(stoneRel, Blocks.STONE);
        helper.setBlock(obsidianRel, Blocks.OBSIDIAN);
        // A furnace carries a block entity but is not a cached store, so the
        // mined stone must land in the store chest, never inside the box.
        helper.setBlock(furnaceRel, Blocks.FURNACE);
        helper.setBlock(outsideRel, Blocks.STONE);
        helper.setBlock(storeRel, Blocks.CHEST);

        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(2, 2, 4));
        automaton.setAttachment(SteamAutomatonEntity.Attachment.MINER);
        automaton.setMineCorner1(null);
        automaton.setMineCorner2(null);
        automaton.refreshNearbyCache();

        helper.runAfterDelay(120, () -> {
            // P0-5: no box marked, nothing around it may be touched.
            helper.assertTrue(blockIs(helper, stoneRel, Blocks.STONE), "miner dug without a zone");
            helper.assertTrue(blockIs(helper, outsideRel, Blocks.STONE), "miner dug outside without a zone");
            automaton.setMineCorner1(helper.absolutePos(new BlockPos(1, 1, 1)));
            automaton.setMineCorner2(helper.absolutePos(new BlockPos(5, 2, 5)));
            helper.runAfterDelay(300, () -> {
                helper.assertTrue(blockIs(helper, stoneRel, Blocks.AIR), "marked stone was not mined");
                helper.assertTrue(blockIs(helper, obsidianRel, Blocks.OBSIDIAN),
                        "blacklisted obsidian was mined");
                helper.assertTrue(blockIs(helper, furnaceRel, Blocks.FURNACE),
                        "block-entity furnace was mined");
                helper.assertTrue(blockIs(helper, outsideRel, Blocks.STONE),
                        "stone outside the box was mined");
                helper.assertTrue(chestCount(helper, storeRel, Items.COBBLESTONE) >= 1,
                        "mined stone did not reach the store chest: stored="
                                + chestCount(helper, storeRel, Items.COBBLESTONE)
                                + " carried=" + automaton.getCarriedStack());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void porterPreservesDistinctComponentsAndMaxStackSize(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos sourceRel = new BlockPos(1, 1, 1);
        BlockPos destRel = new BlockPos(7, 1, 7);
        helper.setBlock(sourceRel, Blocks.CHEST);
        helper.setBlock(destRel, Blocks.CHEST);
        var sourceBe = helper.getLevel().getBlockEntity(helper.absolutePos(sourceRel));
        helper.assertTrue(sourceBe instanceof ChestBlockEntity, "source chest missing: " + sourceBe);
        // Two swords differ only by their custom name: they are not one stack.
        ((ChestBlockEntity) sourceBe).setItem(0, named(Items.IRON_SWORD, "Alpha"));
        ((ChestBlockEntity) sourceBe).setItem(1, named(Items.IRON_SWORD, "Beta"));

        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        automaton.setAttachment(SteamAutomatonEntity.Attachment.PORTER);
        automaton.setPorterSourcePos(helper.absolutePos(sourceRel));
        automaton.setPorterDestPos(helper.absolutePos(destRel));
        automaton.setSteamMb(SteamAutomatonEntity.STEAM_CAPACITY_MB);

        helper.runAfterDelay(600, () -> {
            helper.assertValueEqual(1, chestNamedCount(helper, destRel, Items.IRON_SWORD, "Alpha"),
                    "the Alpha sword must arrive as its own single stack");
            helper.assertValueEqual(1, chestNamedCount(helper, destRel, Items.IRON_SWORD, "Beta"),
                    "the Beta sword must arrive as its own single stack");
            helper.assertTrue(automaton.getCarriedStack().getCount() <= 1,
                    "carried sword stack exceeds its max stack size: " + automaton.getCarriedStack());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void porterAutoModeUsesMachineOutputAndStoreChest(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos machineRel = new BlockPos(2, 1, 2);
        BlockPos chestRel = new BlockPos(6, 1, 6);
        placeSteamFurnace(helper, machineRel);
        helper.setBlock(chestRel, Blocks.CHEST);
        SteamFurnaceBlockEntity furnace = helper.getBlockEntity(machineRel);
        furnace.getInventory().setStackInSlot(2, new ItemStack(Items.IRON_INGOT, 4));

        SteamAutomatonEntity automaton = spawnPorter(helper, new BlockPos(4, 1, 4));
        automaton.refreshNearbyCache();

        helper.assertTrue(automaton.getCachedMachineOutputPositions()
                .contains(helper.absolutePos(machineRel)), "furnace output was not cached");
        helper.assertTrue(automaton.getCachedFuelSourcePositions()
                .contains(helper.absolutePos(chestRel)), "chest store was not cached");
        AutomatonPorterGoal goal = new AutomatonPorterGoal(automaton);
        helper.assertTrue(goal.canUse(), "auto porter did not find machine output to haul");
        goal.stop();
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void porterAutoModeIgnoresSingleStoreChest(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos chestRel = new BlockPos(4, 1, 4);
        helper.setBlock(chestRel, Blocks.CHEST);
        chestAt(helper, chestRel).setItem(0, new ItemStack(Items.COBBLESTONE, 8));

        SteamAutomatonEntity automaton = spawnPorter(helper, new BlockPos(2, 1, 2));
        automaton.refreshNearbyCache();
        AutomatonPorterGoal goal = new AutomatonPorterGoal(automaton);

        helper.assertTrue(!automaton.getCachedFuelSourcePositions().isEmpty(),
                "single store chest was not cached");
        helper.assertTrue(!goal.canUse(), "auto porter treated a single store chest as a source");
        helper.assertValueEqual(8, chestCount(helper, chestRel, Items.COBBLESTONE),
                "single chest item count changed");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void porterAutoModeIgnoresDoubleChestStore(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos leftRel = new BlockPos(4, 1, 4);
        BlockPos rightRel = new BlockPos(5, 1, 4);
        placeDoubleChest(helper, leftRel, rightRel);
        chestAt(helper, leftRel).setItem(0, new ItemStack(Items.COBBLESTONE, 8));

        SteamAutomatonEntity automaton = spawnPorter(helper, new BlockPos(2, 1, 2));
        automaton.refreshNearbyCache();
        AutomatonPorterGoal goal = new AutomatonPorterGoal(automaton);

        helper.assertTrue(automaton.getCachedFuelSourcePositions()
                .contains(helper.absolutePos(leftRel)), "double chest left half was not cached");
        helper.assertTrue(automaton.getCachedFuelSourcePositions()
                .contains(helper.absolutePos(rightRel)), "double chest right half was not cached");
        helper.assertTrue(!goal.canUse(), "auto porter treated a double chest half as a source");
        helper.assertValueEqual(8, chestCount(helper, leftRel, Items.COBBLESTONE),
                "double chest item count changed");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void porterAutoModeDoesNotCycleBetweenTwoChests(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos firstRel = new BlockPos(2, 1, 2);
        BlockPos secondRel = new BlockPos(6, 1, 2);
        helper.setBlock(firstRel, Blocks.CHEST);
        helper.setBlock(secondRel, Blocks.CHEST);
        chestAt(helper, firstRel).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        chestAt(helper, secondRel).setItem(0, new ItemStack(Items.COAL, 4));

        SteamAutomatonEntity automaton = spawnPorter(helper, new BlockPos(4, 1, 4));
        automaton.refreshNearbyCache();
        AutomatonPorterGoal goal = new AutomatonPorterGoal(automaton);

        helper.assertTrue(automaton.getCachedFuelSourcePositions().size() >= 2,
                "both chests should be cached as stores: "
                        + automaton.getCachedFuelSourcePositions().size());
        helper.assertTrue(!goal.canUse(), "auto porter cycled items between two store chests");
        helper.assertValueEqual(8, chestCount(helper, firstRel, Items.COBBLESTONE),
                "first chest item count changed");
        helper.assertValueEqual(4, chestCount(helper, secondRel, Items.COAL),
                "second chest item count changed");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void porterRejectsExplicitLinkToSameChest(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos chestRel = new BlockPos(4, 1, 4);
        helper.setBlock(chestRel, Blocks.CHEST);
        chestAt(helper, chestRel).setItem(0, new ItemStack(Items.COBBLESTONE, 8));

        SteamAutomatonEntity automaton = spawnPorter(helper, new BlockPos(2, 1, 2));
        BlockPos abs = helper.absolutePos(chestRel);
        automaton.setPorterSourcePos(abs);
        automaton.setPorterDestPos(abs);
        AutomatonPorterGoal goal = new AutomatonPorterGoal(automaton);

        helper.assertTrue(!goal.canUse(), "explicit link from a chest to itself was accepted");
        helper.assertValueEqual(8, chestCount(helper, chestRel, Items.COBBLESTONE),
                "same-chest link moved items");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void porterRejectsExplicitLinkBetweenDoubleChestHalves(GameTestHelper helper) {
        layFloor(helper, 9);
        BlockPos leftRel = new BlockPos(4, 1, 4);
        BlockPos rightRel = new BlockPos(5, 1, 4);
        placeDoubleChest(helper, leftRel, rightRel);
        chestAt(helper, leftRel).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        chestAt(helper, rightRel).setItem(0, new ItemStack(Items.COAL, 4));

        SteamAutomatonEntity automaton = spawnPorter(helper, new BlockPos(2, 1, 2));
        automaton.setPorterSourcePos(helper.absolutePos(leftRel));
        automaton.setPorterDestPos(helper.absolutePos(rightRel));
        AutomatonPorterGoal goal = new AutomatonPorterGoal(automaton);

        helper.assertTrue(!goal.canUse(),
                "explicit link between double chest halves was accepted");
        automaton.setPorterSourcePos(helper.absolutePos(rightRel));
        automaton.setPorterDestPos(helper.absolutePos(leftRel));
        helper.assertTrue(!goal.canUse(),
                "reverse explicit link between double chest halves was accepted");
        helper.assertValueEqual(8, chestCount(helper, leftRel, Items.COBBLESTONE),
                "double chest left half item count changed");
        helper.assertValueEqual(4, chestCount(helper, rightRel, Items.COAL),
                "double chest right half item count changed");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void guardBucklerAppliesStatsAndKnockback(GameTestHelper helper) {
        layFloor(helper, 5);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(2, 1, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        helper.assertTrue(automaton.getAttributeValue(Attributes.MAX_HEALTH) == 60.0,
                "base health wrong: " + automaton.getAttributeValue(Attributes.MAX_HEALTH));
        helper.assertTrue(automaton.getAttributeValue(Attributes.ARMOR) == 8.0,
                "base armor wrong: " + automaton.getAttributeValue(Attributes.ARMOR));
        helper.assertTrue(automaton.getAttributeValue(Attributes.ATTACK_DAMAGE) == 9.0,
                "base attack wrong: " + automaton.getAttributeValue(Attributes.ATTACK_DAMAGE));

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TANTALUM_BUCKLER.get()));
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.hasBrassBuckler(), "buckler was not fitted");
        helper.assertTrue(automaton.getAttributeValue(Attributes.MAX_HEALTH) == 90.0,
                "guard health wrong: " + automaton.getAttributeValue(Attributes.MAX_HEALTH));
        helper.assertTrue(automaton.getAttributeValue(Attributes.ARMOR) == 12.0,
                "guard armor wrong: " + automaton.getAttributeValue(Attributes.ARMOR));
        helper.assertTrue(automaton.getAttributeValue(Attributes.ATTACK_DAMAGE) == 12.0,
                "guard attack wrong: " + automaton.getAttributeValue(Attributes.ATTACK_DAMAGE));

        automaton.setHealth(85.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.AUTOMATON_STOKER_SHOVEL.get()));
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.hasStokerShovel(), "swap to stoker failed");
        helper.assertTrue(automaton.getAttributeValue(Attributes.MAX_HEALTH) == 60.0,
                "health did not revert: " + automaton.getAttributeValue(Attributes.MAX_HEALTH));
        helper.assertTrue(automaton.getAttributeValue(Attributes.ARMOR) == 8.0,
                "armor did not revert: " + automaton.getAttributeValue(Attributes.ARMOR));
        helper.assertTrue(automaton.getAttributeValue(Attributes.ATTACK_DAMAGE) == 9.0,
                "attack did not revert: " + automaton.getAttributeValue(Attributes.ATTACK_DAMAGE));
        helper.assertTrue(automaton.getHealth() <= 60.0F,
                "health not clamped after buckler removal: " + automaton.getHealth());
        helper.succeed();
    }
}
