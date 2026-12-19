package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Map;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaSteamCrafterGameTests {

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
    public static void steamCrafterCraftsFromPatternAndPushesToChest(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        BlockPos pipe1 = new BlockPos(3, 2, 2);
        BlockPos pipe2 = new BlockPos(4, 2, 2);
        BlockPos chestPos = new BlockPos(5, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.EAST));
        helper.setBlock(chestPos, Blocks.CHEST);
        helper.setBlock(pipe2, itemPipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(pipe1, itemPipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));

        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getGhostPattern().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 1));
        }
        var registries = helper.getLevel().registryAccess();
        helper.assertTrue(crafter.saveWithFullMetadata(registries).contains("GhostPattern"),
                "ghost pattern missing from saved NBT");
        helper.assertTrue(crafter.getUpdateTag(registries).contains("GhostPattern"),
                "ghost pattern missing from block entity update tag");
        crafter.getInventory().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 4));

        helper.succeedWhen(() -> {
            helper.assertBlockEntityData(chestPos,
                    (ChestBlockEntity be) -> chestHas(be, Items.CRAFTING_TABLE),
                    () -> "steam crafter output did not reach chest through NORMAL item pipes");
            helper.assertTrue(crafter.getInventory().getStackInSlot(0).isEmpty(),
                    "steam crafter did not consume the four oak planks from the input slot");
            helper.assertTrue(crafter.getGhostPattern().getStackInSlot(0).is(Items.OAK_PLANKS),
                    "steam crafter consumed the ghost pattern sample");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void crafterRejectsSpecialCustomRecipes(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);

        // 1) Firework rocket pattern with EMPTY inputs: must never craft for free via FireworkRocketRecipe.
        crafter.getGhostPattern().setStackInSlot(0, new ItemStack(Items.PAPER));
        crafter.getGhostPattern().setStackInSlot(4, new ItemStack(Items.GUNPOWDER));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).isEmpty(),
                    "steam crafter crafted a firework rocket for free with empty inputs");

            // 2) Firework star (pure CustomRecipe, no normal recipe): rejected even when inputs are present.
            for (int i = 0; i < SteamCrafterBlockEntity.GHOST_SLOTS; i++) {
                crafter.getGhostPattern().setStackInSlot(i, ItemStack.EMPTY);
                crafter.getInventory().setStackInSlot(i, ItemStack.EMPTY);
            }
            crafter.getGhostPattern().setStackInSlot(0, new ItemStack(Items.GUNPOWDER));
            crafter.getGhostPattern().setStackInSlot(1, new ItemStack(Items.RED_DYE));
            crafter.getInventory().setStackInSlot(0, new ItemStack(Items.GUNPOWDER, 1));
            crafter.getInventory().setStackInSlot(1, new ItemStack(Items.RED_DYE, 1));
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).isEmpty(),
                        "steam crafter crafted a firework star from a custom recipe");
                helper.assertTrue(crafter.getInventory().getStackInSlot(0).is(Items.GUNPOWDER),
                        "steam crafter consumed firework star gunpowder");
                helper.assertTrue(crafter.getInventory().getStackInSlot(1).is(Items.RED_DYE),
                        "steam crafter consumed firework star dye");

                // 3) Decorated pot with pottery sherd: pure CustomRecipe (no normal recipe).
                for (int i = 0; i < SteamCrafterBlockEntity.GHOST_SLOTS; i++) {
                    crafter.getGhostPattern().setStackInSlot(i, ItemStack.EMPTY);
                    crafter.getInventory().setStackInSlot(i, ItemStack.EMPTY);
                }
                crafter.getGhostPattern().setStackInSlot(1, new ItemStack(Items.ANGLER_POTTERY_SHERD));
                crafter.getInventory().setStackInSlot(1, new ItemStack(Items.ANGLER_POTTERY_SHERD));
                for (int index : new int[] {3, 5, 7}) {
                    crafter.getGhostPattern().setStackInSlot(index, new ItemStack(Items.BRICK));
                    crafter.getInventory().setStackInSlot(index, new ItemStack(Items.BRICK));
                }
                helper.runAfterDelay(60, () -> {
                    helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).isEmpty(),
                            "steam crafter crafted a decorated pot from a custom recipe");
                    helper.assertTrue(crafter.getInventory().getStackInSlot(1).is(Items.ANGLER_POTTERY_SHERD),
                            "steam crafter consumed decorated pot sherd");
                    for (int index : new int[] {3, 5, 7}) {
                        helper.assertTrue(crafter.getInventory().getStackInSlot(index).is(Items.BRICK),
                                "steam crafter consumed decorated pot brick");
                    }
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void crafterPreservesContainerRemainder(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        Item[] cakePattern = {
                Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET,
                Items.SUGAR, Items.EGG, Items.SUGAR,
                Items.WHEAT, Items.WHEAT, Items.WHEAT
        };
        for (int i = 0; i < cakePattern.length; i++) {
            crafter.getGhostPattern().setStackInSlot(i, new ItemStack(cakePattern[i]));
            crafter.getInventory().setStackInSlot(i, new ItemStack(cakePattern[i]));
        }

        helper.succeedWhen(() -> {
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).is(Items.CAKE),
                    "steam crafter did not produce a cake");
            int buckets = 0;
            for (int i = 0; i < SteamCrafterBlockEntity.INPUT_SLOTS; i++) {
                ItemStack stack = crafter.getInventory().getStackInSlot(i);
                helper.assertTrue(!stack.is(Items.MILK_BUCKET),
                        "steam crafter lost the milk bucket remainder");
                if (stack.is(Items.BUCKET)) {
                    buckets += stack.getCount();
                }
            }
            helper.assertTrue(buckets == 3,
                    "steam crafter did not return three empty buckets, got " + buckets);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void crafterExternalHandlerRejectsNonPatternItems(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        var handler = crafter.externalItemHandler();

        ItemStack planks = new ItemStack(Items.OAK_PLANKS, 4);
        ItemStack withoutPattern = handler.insertItem(0, planks.copy(), false);
        helper.assertTrue(withoutPattern.getCount() == 4,
                "steam crafter accepted external items without a ghost pattern");

        crafter.getGhostPattern().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS));
        ItemStack cobblestone = new ItemStack(Items.COBBLESTONE, 8);
        ItemStack rejected = handler.insertItem(0, cobblestone.copy(), false);
        helper.assertTrue(rejected.getCount() == 8,
                "steam crafter accepted external non-pattern item");
        helper.assertTrue(!handler.isItemValid(0, cobblestone),
                "steam crafter reports non-pattern item valid");

        ItemStack accepted = handler.insertItem(0, planks.copy(), false);
        helper.assertTrue(accepted.isEmpty(),
                "steam crafter rejected external pattern-matched item");
        helper.assertTrue(crafter.getInventory().getStackInSlot(0).is(Items.OAK_PLANKS)
                        && crafter.getInventory().getStackInSlot(0).getCount() == 4,
                "steam crafter did not store the accepted pattern item");
        helper.assertTrue(handler.isItemValid(0, planks),
                "steam crafter reports pattern item invalid");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamCrafterPlacesAndRemovesTwoByTwoFootprint(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        BlockState state = ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH);
        helper.setBlock(crafterPos, state);
        BlockPos absPos = helper.absolutePos(crafterPos);
        ModBlocks.STEAM_CRAFTER.get().setPlacedBy(helper.getLevel(), absPos,
                helper.getBlockState(crafterPos), null, ItemStack.EMPTY);

        BlockPos right = crafterPos.offset(1, 0, 0);
        BlockPos back = crafterPos.offset(0, 0, 1);
        BlockPos corner = crafterPos.offset(1, 0, 1);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), right);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), back);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), corner);
        helper.assertBlockPresent(ModBlocks.STEAM_CRAFTER.get(), crafterPos);
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), crafterPos.above());

        helper.setBlock(crafterPos, Blocks.AIR);
        helper.assertBlockNotPresent(ModBlocks.STEAM_CRAFTER.get(), crafterPos);
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), right);
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), back);
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), corner);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamCrafterGhostPatternUpdateTagCarriesChanges(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getGhostPattern().setStackInSlot(4, new ItemStack(Items.OAK_PLANKS));

        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = crafter.getUpdateTag(registries);
        helper.assertTrue(tag.contains("GhostPattern"), "ghost pattern missing from update tag");
        ItemStackHandler synced = new ItemStackHandler(SteamCrafterBlockEntity.GHOST_SLOTS);
        synced.deserializeNBT(registries, tag.getCompound("GhostPattern"));
        helper.assertTrue(synced.getStackInSlot(4).is(Items.OAK_PLANKS),
                "update tag did not carry the changed ghost pattern slot: " + synced.getStackInSlot(4));
        helper.succeed();
    }
}
