package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.kuronami.molta.transfer.MoltaItemInventory;

import java.util.List;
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
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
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
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);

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
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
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
        MoltaItemInventory synced = new MoltaItemInventory(SteamCrafterBlockEntity.GHOST_SLOTS);
        synced.deserializeNBT(registries, tag.getCompound("GhostPattern"));
        helper.assertTrue(synced.getStackInSlot(4).is(Items.OAK_PLANKS),
                "update tag did not carry the changed ghost pattern slot: " + synced.getStackInSlot(4));
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamCrafterDefaultsToUnlockedDirectGridAndShowsPreview(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);

        helper.assertTrue(!crafter.isPatternLocked(),
                "steam crafter must default to unlocked direct-grid mode");

        // Place 2x2 planks directly into the unlocked 3x3 crafting grid with 0 steam.
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 2));
        }
        ItemStack previewNoSteam = crafter.computePreviewResult();
        helper.assertTrue(previewNoSteam.is(Items.CRAFTING_TABLE),
                "preview must resolve immediately without steam, got " + previewNoSteam);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SteamCrafterMenu menu = new SteamCrafterMenu(1, player.getInventory(), crafter);
        helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                "menu result slot must resolve crafting table");

        // Supply steam -> crafts directly from craftingGrid.
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            ItemStack out = crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT);
            helper.assertTrue(out.is(Items.CRAFTING_TABLE) && out.getCount() >= 2,
                    "unlocked crafter did not craft 2 tables from 2x4 planks, got " + out);
            helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(0).isEmpty(),
                    "unlocked crafter did not consume planks from craftingGrid");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 120)
    public static void steamCrafterMenuSupportsQuickCraftRightClickShiftAndLockToggle(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SteamCrafterMenu menu = new SteamCrafterMenu(1, player.getInventory(), crafter);

        // 1) Right-click places exactly 1 item in unlocked 3x3 slot 0.
        int grid0 = SteamCrafterMenu.CRAFT_SLOT_START;
        menu.setCarried(new ItemStack(Items.OAK_PLANKS, 8));
        menu.clicked(grid0, 1, ClickType.PICKUP, player);
        helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(0).getCount() == 1
                        && menu.getCarried().getCount() == 7,
                "right-click in unlocked mode must place 1 item");

        // Clear slot 0 back to carried.
        menu.clicked(grid0, 0, ClickType.PICKUP, player); // swaps/merges into slot 0
        menu.clicked(grid0, 0, ClickType.PICKUP, player); // picks all 8 back up
        helper.assertTrue(menu.getCarried().getCount() == 8 && crafter.getCraftingGrid().getStackInSlot(0).isEmpty(),
                "left-click pickup must retrieve stack from unlocked 3x3");

        // 2) QUICK_CRAFT drag across slots 0, 1, 3, 4 places 2 planks per slot.
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, player);
        for (int s : new int[] {0, 1, 3, 4}) {
            menu.clicked(SteamCrafterMenu.CRAFT_SLOT_START + s,
                    AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, player);
        }
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, player);
        helper.assertTrue(menu.getCarried().isEmpty(), "QUICK_CRAFT must distribute all 8 planks");
        for (int s : new int[] {0, 1, 3, 4}) {
            helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(s).getCount() == 2,
                    "QUICK_CRAFT must distribute 2 planks to slot " + s);
        }
        helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                "result slot must update immediately after QUICK_CRAFT");

        // 3) Shift-click moves stack from player inventory into unlocked 3x3, and back out.
        player.getInventory().setItem(0, new ItemStack(Items.STICK, 4));
        int hotbarMenuSlot = SteamCrafterMenu.PLAYER_START + 27;
        menu.quickMoveStack(player, hotbarMenuSlot);
        helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(2).is(Items.STICK),
                "shift-click in unlocked mode must place into first free 3x3 slot");
        menu.quickMoveStack(player, SteamCrafterMenu.CRAFT_SLOT_START + 2);
        helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(2).isEmpty()
                        && player.getInventory().countItem(Items.STICK) == 4,
                "shift-click from unlocked 3x3 must return items to player inventory");

        // 4) Toggle Lock ON: remembers pattern in ghostPattern and moves physical planks to input buffer.
        helper.assertTrue(menu.clickMenuButton(player, SteamCrafterMenu.BUTTON_TOGGLE_LOCK),
                "lock toggle button click failed");
        helper.assertTrue(crafter.isPatternLocked(), "crafter must be locked after toggle");
        for (int s : new int[] {0, 1, 3, 4}) {
            helper.assertTrue(crafter.getGhostPattern().getStackInSlot(s).is(Items.OAK_PLANKS),
                    "ghost pattern missing slot " + s);
            helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(s).isEmpty(),
                    "craftingGrid must be emptied after moving items on lock");
        }
        int bufferedPlanks = 0;
        for (int i = 0; i < SteamCrafterBlockEntity.INPUT_SLOTS; i++) {
            ItemStack st = crafter.getInventory().getStackInSlot(i);
            if (st.is(Items.OAK_PLANKS)) {
                bufferedPlanks += st.getCount();
            }
        }
        helper.assertTrue(bufferedPlanks == 8,
                "locked transition must preserve all 8 planks in input buffer, got " + bufferedPlanks);

        // 5) Locked ghost QUICK_CRAFT drag edit does not consume carried item.
        menu.setCarried(new ItemStack(Items.COBBLESTONE, 1));
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, player);
        for (int s : new int[] {0, 1, 2, 3, 5, 6, 7, 8}) {
            menu.clicked(SteamCrafterMenu.CRAFT_SLOT_START + s,
                    AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, player);
        }
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, player);
        // Clear center slot 4 with right-click.
        menu.clicked(SteamCrafterMenu.CRAFT_SLOT_START + 4, 1, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().getCount() == 1 && menu.getCarried().is(Items.COBBLESTONE),
                "locked ghost drag edit must not consume carried stack");
        ItemStack lockedResult = menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem();
        helper.assertTrue(lockedResult.is(Items.FURNACE),
                "locked ghost pattern edit must update result slot to furnace, got " + lockedResult);

        // 6) Unlock restores direct mode, clears ghost pattern, and buffer planks remain recoverable.
        menu.clickMenuButton(player, SteamCrafterMenu.BUTTON_TOGGLE_LOCK);
        helper.assertTrue(!crafter.isPatternLocked(), "crafter must unlock on second toggle");
        helper.assertTrue(crafter.getGhostPattern().getStackInSlot(0).isEmpty(),
                "unlocking must clear ghost pattern");
        menu.quickMoveStack(player, SteamCrafterMenu.INPUT_MENU_START);
        helper.assertTrue(player.getInventory().countItem(Items.OAK_PLANKS) == 8,
                "input buffer planks must be recoverable after unlock");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 250)
    public static void steamCrafterUnlockedPreservesContainerRemainderInGrid(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        Item[] cakePattern = {
                Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET,
                Items.SUGAR, Items.EGG, Items.SUGAR,
                Items.WHEAT, Items.WHEAT, Items.WHEAT
        };
        for (int i = 0; i < cakePattern.length; i++) {
            crafter.getCraftingGrid().setStackInSlot(i, new ItemStack(cakePattern[i]));
        }

        helper.succeedWhen(() -> {
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).is(Items.CAKE),
                    "unlocked crafter did not produce a cake");
            int buckets = 0;
            for (int i = 0; i < SteamCrafterBlockEntity.GHOST_SLOTS; i++) {
                ItemStack stack = crafter.getCraftingGrid().getStackInSlot(i);
                if (stack.is(Items.BUCKET)) {
                    buckets += stack.getCount();
                }
            }
            helper.assertTrue(buckets == 3,
                    "unlocked crafter did not preserve 3 empty buckets in craftingGrid, got " + buckets);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 250)
    public static void steamCrafterPipedNetworkSteamShowsNonZeroInGuiAndConsumes(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        BlockPos pipePos = new BlockPos(1, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        BlockState pipeState = AbstractPipeBlock.withComputedShape(
                ModBlocks.BRONZE_FLUID_PIPE.get().defaultBlockState()
                        .setValue(AbstractPipeBlock.property(Direction.EAST), PipeConnection.NORMAL));
        helper.setBlock(pipePos, pipeState);

        ServerLevel serverLevel = (ServerLevel) helper.getLevel();
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        SteamSegment segment = SteamNetworkManager.get(serverLevel)
                .getOrCreateSegment(serverLevel, helper.absolutePos(pipePos));
        helper.assertTrue(segment != null, "steam pipe segment missing");
        int filled = segment.fill(new MoltaFluidStack(ModFluids.STEAM.get(), 2400),
                MoltaFluidHandler.FluidAction.EXECUTE, 4000);
        segment.reportSupplyPressure(4000);
        segment.recordSupplyFlow(filled);
        helper.assertTrue(filled > 0 && pipe != null, "failed to fill steam pipe segment");

        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        helper.assertTrue(crafter.getSteamAmount() == 0,
                "precondition failed: internal tank must start at 0 mB");
        helper.assertTrue(crafter.getDisplaySteamAmount() > 0,
                "display steam amount must reflect connected pipe segment, got " + crafter.getDisplaySteamAmount());
        helper.assertTrue(crafter.getDisplayPressureMbar() > 0,
                "display pressure must be non-zero when connected to steam segment");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SteamCrafterMenu menu = new SteamCrafterMenu(1, player.getInventory(), crafter);
        menu.broadcastChanges();
        helper.assertTrue(menu.data().value(0) > 0,
                "GUI synced steam must not be 0 when fed by steam pipe");
        helper.assertTrue(menu.data().value(4) > 0,
                "GUI synced steam capacity must be > 0");
        helper.assertTrue(menu.data().value(5) > 0,
                "GUI synced pressure mbar must be > 0 when fed by steam pipe");

        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 1));
        }

        long initialPoolMb = segment.amountMb();
        helper.succeedWhen(() -> {
            helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT)
                            .is(Items.CRAFTING_TABLE),
                    "crafter did not produce crafting table from piped network steam");
            helper.assertTrue(segment.amountMb() < initialPoolMb,
                    "crafter did not consume steam from connected network segment");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamCrafterUnlockedDropsCraftingGridOnBreak(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        BlockState state = ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH);
        helper.setBlock(crafterPos, state);
        ModBlocks.STEAM_CRAFTER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(crafterPos),
                state, null, ItemStack.EMPTY);
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getCraftingGrid().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 5));

        helper.setBlock(crafterPos, Blocks.AIR);

        BlockPos abs = helper.absolutePos(crafterPos);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(abs).inflate(2.0), e -> e.getItem().is(Items.IRON_INGOT));
        int totalDropped = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(totalDropped == 5,
                "breaking unlocked crafter must drop craftingGrid contents, got " + totalDropped);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void unlockedCrafterPausesWhileServerPlayerGuiOpenAndCraftsAfterClose(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);

        ServerPlayer fakePlayer = FakePlayerFactory.getMinecraft(helper.getLevel());
        SteamCrafterMenu menu = new SteamCrafterMenu(1, fakePlayer.getInventory(), crafter);
        fakePlayer.containerMenu = menu;
        try {
            // Two planks stacked vertically match Sticks (1x2), as happens mid-placement for a chest/table.
            crafter.getCraftingGrid().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 1));
            crafter.getCraftingGrid().setStackInSlot(3, new ItemStack(Items.OAK_PLANKS, 1));
            menu.broadcastChanges();
            helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.STICK),
                    "result slot must still show stick while GUI is open");

            helper.runAfterDelay(60, () -> {
                helper.assertTrue(crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).isEmpty(),
                        "unlocked crafter crafted sticks prematurely while GUI was open");
                helper.assertValueEqual(0, crafter.getProgress(),
                        "unlocked crafter advanced progress while GUI was open");
                helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(0).is(Items.OAK_PLANKS)
                                && crafter.getCraftingGrid().getStackInSlot(3).is(Items.OAK_PLANKS),
                        "unlocked crafter consumed planks while GUI was open");

                menu.removed(fakePlayer);
                fakePlayer.containerMenu = fakePlayer.inventoryMenu;

                helper.succeedWhen(() -> helper.assertTrue(
                        crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).is(Items.STICK),
                        "unlocked crafter did not resume crafting after GUI closed"));
            });
        } catch (Throwable t) {
            fakePlayer.containerMenu = fakePlayer.inventoryMenu;
            throw t;
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void crafterMenuResultSlotTracksGridChanges(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SteamCrafterMenu menu = new SteamCrafterMenu(1, player.getInventory(), crafter);
        crafter.getCraftingGrid().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 1));
        crafter.getCraftingGrid().setStackInSlot(3, new ItemStack(Items.OAK_PLANKS, 1));
        menu.broadcastChanges();
        helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.STICK),
                "result slot did not resolve stick");

        crafter.getCraftingGrid().setStackInSlot(1, new ItemStack(Items.OAK_PLANKS, 1));
        crafter.getCraftingGrid().setStackInSlot(4, new ItemStack(Items.OAK_PLANKS, 1));
        menu.broadcastChanges();
        helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                "result slot did not update to crafting table after grid change");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamCrafterResultSlotMatchesVanillaCraftingAndShiftCraft(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SteamCrafterMenu menu = new SteamCrafterMenu(1, player.getInventory(), crafter);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 1));
        }
        menu.broadcastChanges();
        helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                "unlocked crafting grid must show crafting table in result slot");

        ItemStack moved = menu.quickMoveStack(player, SteamCrafterMenu.RESULT_SLOT);
        helper.assertTrue(!moved.isEmpty() && moved.is(Items.CRAFTING_TABLE),
                "shift-click from result slot must craft and return the result");
        helper.assertTrue(player.getInventory().countItem(Items.CRAFTING_TABLE) == 1,
                "shift-crafted result must land in player inventory");
        for (int index : new int[] {0, 1, 3, 4}) {
            helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(index).isEmpty(),
                    "shift-crafting must consume grid slot " + index);
        }
        helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().isEmpty(),
                "result slot must be empty after shift-crafting");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void steamCrafterPreferredRecipeSelectionPersistsToAutoCraft(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 1));
        }

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer observer = helper.makeMockServerPlayerInLevel();
        try {
            SteamCrafterMenu menu = new SteamCrafterMenu(1, player.getInventory(), crafter);
            // Simulate explicit player recipe selection through the menu (like RecipeBook / Polymorph / grid edit).
            menu.slotsChanged(player.getInventory());
            helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                    "2x2 planks must resolve crafting table");
            ResourceLocation expected = ResourceLocation.fromNamespaceAndPath("minecraft", "crafting_table");
            helper.assertTrue(expected.equals(crafter.getPreferredRecipeId()),
                    "menu must record selected crafting table recipe, got " + crafter.getPreferredRecipeId());

            menu.clickMenuButton(player, SteamCrafterMenu.BUTTON_TOGGLE_LOCK);
            helper.assertTrue(crafter.isPatternLocked(), "lock toggle button must lock pattern");
            helper.assertTrue(expected.equals(crafter.getPreferredRecipeId()),
                    "preferred recipe must survive locking into automation mode");

            // Opening a second menu and running passive broadcastChanges must not wipe preferredRecipeId.
            SteamCrafterMenu observerMenu = new SteamCrafterMenu(2, observer.getInventory(), crafter);
            observerMenu.broadcastChanges();
            helper.assertTrue(expected.equals(crafter.getPreferredRecipeId()),
                    "passive menu open / broadcastChanges must not overwrite preferredRecipeId");

            CompoundTag saved = crafter.saveWithFullMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.contains("PreferredRecipe")
                            && expected.toString().equals(saved.getString("PreferredRecipe")),
                    "preferred recipe missing from saved NBT");
            SteamCrafterBlockEntity restored = new SteamCrafterBlockEntity(crafterPos, crafter.getBlockState());
            restored.loadWithComponents(saved, helper.getLevel().registryAccess());
            helper.assertTrue(expected.equals(restored.getPreferredRecipeId()),
                    "preferred recipe must restore from NBT, got " + restored.getPreferredRecipeId());
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
            helper.getLevel().getServer().getPlayerList().remove(observer);
        }

        helper.succeedWhen(() -> helper.assertTrue(
                crafter.getInventory().getStackInSlot(SteamCrafterBlockEntity.OUTPUT_SLOT).is(Items.CRAFTING_TABLE),
                "locked crafter did not auto-craft the preferred crafting table recipe"));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamCrafterTwoPlayersSharedGridCannotDuplicateFromStaleResultSlot(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        for (int index : new int[] {0, 1, 3, 4}) {
            crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 1));
        }

        ServerPlayer playerA = helper.makeMockServerPlayerInLevel();
        ServerPlayer playerB = helper.makeMockServerPlayerInLevel();
        try {
            SteamCrafterMenu menuA = new SteamCrafterMenu(1, playerA.getInventory(), crafter);
            SteamCrafterMenu menuB = new SteamCrafterMenu(2, playerB.getInventory(), crafter);
            helper.assertTrue(menuB.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                    "precondition: player B sees crafting table before A clears grid");

            // Player A removes one plank (breaking the recipe) on the same tick before B runs broadcastChanges.
            menuA.clicked(SteamCrafterMenu.CRAFT_SLOT_START, 0, ClickType.PICKUP, playerA);
            helper.assertTrue(menuA.getCarried().is(Items.OAK_PLANKS),
                    "player A must pick up the plank");

            // Without calling menuB.broadcastChanges(), player B tries to grab from the stale ResultSlot.
            menuB.clicked(SteamCrafterMenu.RESULT_SLOT, 0, ClickType.PICKUP, playerB);
            helper.assertTrue(menuB.getCarried().isEmpty(),
                    "player B must NOT duplicate a crafting table from a stale ResultSlot");
            helper.assertTrue(menuB.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().isEmpty(),
                    "player B's stale ResultSlot must refresh to empty");

            // Same check for shift-click after player A unlocks a locked ghost pattern.
            for (int index : new int[] {0, 1, 3, 4}) {
                crafter.getCraftingGrid().setStackInSlot(index, new ItemStack(Items.OAK_PLANKS, 1));
            }
            menuA.clickMenuButton(playerA, SteamCrafterMenu.BUTTON_TOGGLE_LOCK);
            menuB.broadcastChanges();
            helper.assertTrue(menuB.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                    "precondition: player B sees locked preview");
            menuA.clickMenuButton(playerA, SteamCrafterMenu.BUTTON_TOGGLE_LOCK); // unlocks & clears ghost pattern
            ItemStack shifted = menuB.quickMoveStack(playerB, SteamCrafterMenu.RESULT_SLOT);
            helper.assertTrue(shifted.isEmpty() && playerB.getInventory().countItem(Items.CRAFTING_TABLE) == 0,
                    "player B must NOT craft from stale locked preview after A unlocks");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(playerA);
            helper.getLevel().getServer().getPlayerList().remove(playerB);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void steamCrafterServerPlayerUsesVanillaCraftingGridBridgeAndSlotZero(GameTestHelper helper) {
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        helper.setBlock(crafterPos, ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.NORTH));
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);

        ServerPlayer serverPlayer = helper.makeMockServerPlayerInLevel();
        try {
            SteamCrafterMenu menu = new SteamCrafterMenu(1, serverPlayer.getInventory(), crafter);
            helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).container instanceof net.minecraft.world.inventory.ResultContainer,
                    "slot 0 must be backed by vanilla ResultContainer for Polymorph auto-detection");
            helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT) instanceof net.minecraft.world.inventory.ResultSlot,
                    "slot 0 must be vanilla ResultSlot");

            // Place 2x2 planks (2 each) via normal menu clicks as a real ServerPlayer.
            menu.setCarried(new ItemStack(Items.OAK_PLANKS, 8));
            menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, serverPlayer);
            for (int s : new int[] {0, 1, 3, 4}) {
                menu.clicked(SteamCrafterMenu.CRAFT_SLOT_START + s,
                        AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, serverPlayer);
            }
            menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, serverPlayer);

            helper.assertTrue(menu.getSlot(SteamCrafterMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE),
                    "ServerPlayer crafting grid must populate ResultSlot via vanilla CraftingGridBridge");

            // Single left-click crafts 1 crafting table and leaves 1 plank per slot.
            menu.clicked(SteamCrafterMenu.RESULT_SLOT, 0, ClickType.PICKUP, serverPlayer);
            helper.assertTrue(menu.getCarried().is(Items.CRAFTING_TABLE) && menu.getCarried().getCount() == 1,
                    "single click on ResultSlot must craft one table");
            helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(0).getCount() == 1,
                    "single click must consume exactly one plank per slot");

            // Drop carried into inventory, then shift-click remaining recipe.
            menu.setCarried(ItemStack.EMPTY);
            ItemStack shifted = menu.quickMoveStack(serverPlayer, SteamCrafterMenu.RESULT_SLOT);
            helper.assertTrue(shifted.is(Items.CRAFTING_TABLE)
                            && serverPlayer.getInventory().countItem(Items.CRAFTING_TABLE) == 1,
                    "shift-click on ResultSlot must craft remaining table into ServerPlayer inventory");
            helper.assertTrue(crafter.getCraftingGrid().getStackInSlot(0).isEmpty(),
                    "grid must be empty after crafting second table");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(serverPlayer);
        }
        helper.succeed();
    }
}
