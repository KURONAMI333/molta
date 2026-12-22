package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.kuronami.molta.registry.menu.MetalCrateMenu;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.kuronami.molta.transfer.MoltaItemHandler;

import java.util.List;
import java.util.UUID;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Metal crates: single-block storage that exposes its inventory on every face,
 * signals its fill level, drops one contents-carrying item on break and
 * restores that inventory on placement. The bronze crate pages two 54-slot
 * windows and neither crate accepts a nested crate.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaMetalCrateGameTests {
    private static final BlockPos CORE = new BlockPos(3, 1, 3);

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void castIronCrateStores54SlotsAndKeepsContentsOnBreakAndReplace(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.CAST_IRON_CRATE.get());
        helper.assertTrue(helper.getBlockEntity(CORE) instanceof MetalCrateBlockEntity,
                "cast iron crate has no crate block entity");
        MetalCrateBlockEntity crate = helper.getBlockEntity(CORE);
        helper.assertValueEqual(54, crate.tier().totalSlots(), "cast iron crate slot total is wrong");
        helper.assertValueEqual(54, crate.getInventory().getSlots(), "cast iron crate inventory size is wrong");
        helper.assertTrue(crate.pageCount() == 1, "cast iron crate must have a single page");

        BlockPos abs = helper.absolutePos(CORE);
        for (Direction direction : Direction.values()) {
            MoltaItemHandler handler = MoltaTransfer.get().findBlockItem(helper.getLevel(), abs, direction);
            helper.assertTrue(handler != null, "cast iron crate exposes no item handler on " + direction);
            helper.assertValueEqual(54, handler.getSlots(),
                    "cast iron crate item handler on " + direction + " has wrong slot count");
        }

        MoltaItemHandler handler = crate.externalItemHandler();
        helper.assertTrue(handler.insertItem(0, new ItemStack(Items.IRON_INGOT, 16), false).isEmpty(),
                "cast iron crate rejected iron ingots in slot 0");
        helper.assertTrue(handler.insertItem(53, new ItemStack(Items.GOLD_INGOT, 8), false).isEmpty(),
                "cast iron crate rejected gold ingots in slot 53");
        helper.assertValueEqual(2, crate.getUsedSlots(), "cast iron crate used slot count is wrong");
        int signal = helper.getBlockState(CORE).getAnalogOutputSignal(helper.getLevel(), abs);
        helper.assertValueEqual(crate.comparatorOutput(), signal, "cast iron crate comparator output is wrong");
        helper.assertTrue(signal > 0, "cast iron crate comparator did not signal for stored items");

        helper.destroyBlock(CORE);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(abs).inflate(3.0));
        helper.assertValueEqual(1, drops.size(), "breaking the cast iron crate did not drop exactly one item");
        ItemStack dropped = drops.get(0).getItem().copy();
        drops.forEach(ItemEntity::discard);
        helper.assertTrue(dropped.is(ModItems.CAST_IRON_CRATE.get()),
                "breaking the cast iron crate dropped the wrong item: " + dropped);
        helper.assertTrue(dropped.has(DataComponents.BLOCK_ENTITY_DATA),
                "dropped crate item is missing its stored contents");

        helper.setBlock(CORE, ModBlocks.CAST_IRON_CRATE.get());
        BlockItem.updateCustomBlockEntityTag(helper.getLevel(), null, abs, dropped);
        BlockEntity restoredBe = helper.getBlockEntity(CORE);
        helper.assertTrue(restoredBe instanceof MetalCrateBlockEntity, "replaced crate has no block entity");
        restoredBe.applyComponentsFromItemStack(dropped);
        MetalCrateBlockEntity restored = (MetalCrateBlockEntity) restoredBe;
        helper.assertValueEqual(54, restored.getInventory().getSlots(), "restored crate size is wrong");
        helper.assertTrue(restored.getInventory().getStackInSlot(0).is(Items.IRON_INGOT)
                        && restored.getInventory().getStackInSlot(0).getCount() == 16,
                "restored crate lost slot 0 contents");
        helper.assertTrue(restored.getInventory().getStackInSlot(53).is(Items.GOLD_INGOT)
                        && restored.getInventory().getStackInSlot(53).getCount() == 8,
                "restored crate lost slot 53 contents");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void bronzeCrateHas108SlotsTwoPagesAndRejectsNestedCrate(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.BRONZE_CRATE.get());
        MetalCrateBlockEntity crate = helper.getBlockEntity(CORE);
        helper.assertTrue(crate.tier() == MetalCrateBlock.Tier.BRONZE, "bronze crate has the wrong tier");
        helper.assertValueEqual(2, crate.pageCount(), "bronze crate page count is wrong");
        helper.assertValueEqual(108, crate.getInventory().getSlots(), "bronze crate slot count is wrong");
        helper.assertValueEqual(108, crate.externalItemHandler().getSlots(),
                "bronze crate item handler size is wrong");

        helper.assertTrue(crate.externalItemHandler()
                        .insertItem(107, new ItemStack(Items.DIAMOND, 5), false).isEmpty(),
                "bronze crate rejected diamonds in slot 107");
        helper.assertValueEqual(1, crate.getUsedSlots(), "bronze crate used slot count is wrong");
        helper.assertTrue(crate.getInventory().getStackInSlot(107).is(Items.DIAMOND)
                        && crate.getInventory().getStackInSlot(107).getCount() == 5,
                "bronze crate slot 107 did not hold its stack");

        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "crate_pager"));
        MetalCrateMenu menu = new MetalCrateMenu(0, player.getInventory(), crate);
        helper.assertValueEqual(2, menu.pageCount(), "bronze crate menu page count is wrong");
        helper.assertValueEqual(0, menu.page(), "bronze crate menu did not open on page 0");
        helper.assertTrue(menu.getSlot(53).getItem().isEmpty(),
                "page 0 slot 53 should be empty while only slot 107 is stored");
        helper.assertTrue(menu.clickMenuButton(player, MetalCrateMenu.BUTTON_NEXT_PAGE),
                "next-page button was rejected");
        helper.assertValueEqual(1, menu.page(), "next-page button did not advance to page 1");
        helper.assertTrue(menu.getSlot(53).getItem().is(Items.DIAMOND)
                        && menu.getSlot(53).getItem().getCount() == 5,
                "page 1 slot 53 did not show stored slot 107");
        helper.assertTrue(menu.clickMenuButton(player, MetalCrateMenu.BUTTON_PREVIOUS_PAGE),
                "previous-page button was rejected");
        helper.assertValueEqual(0, menu.page(), "previous-page button did not return to page 0");

        MoltaItemHandler handler = crate.externalItemHandler();
        for (ItemStack nested : List.of(new ItemStack(ModItems.CAST_IRON_CRATE.get()),
                new ItemStack(ModItems.BRONZE_CRATE.get()))) {
            ItemStack remainder = handler.insertItem(0, nested.copy(), false);
            helper.assertValueEqual(nested.getCount(), remainder.getCount(),
                    "bronze crate accepted a nested crate: " + nested);
        }
        helper.assertTrue(crate.getInventory().getStackInSlot(0).isEmpty(),
                "a rejected nested crate still occupied slot 0");
        helper.assertValueEqual(1, crate.getUsedSlots(),
                "rejected nested crates changed the used slot count");
        helper.succeed();
    }

    private static Player sneakingPlayerWithHammer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        return player;
    }

    private static InteractionResult hammerUseOn(GameTestHelper helper, Player player, BlockPos relativePos) {
        BlockPos abs = helper.absolutePos(relativePos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        UseOnContext ctx = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                player.getItemInHand(InteractionHand.MAIN_HAND), hit);
        return player.getItemInHand(InteractionHand.MAIN_HAND).useOn(ctx);
    }

    private static ItemStack findInventoryItem(Player player, Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupKeepsCrateContentsWithoutDoubleDrop(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, ModBlocks.BRONZE_CRATE.get());
        MetalCrateBlockEntity crate = helper.getBlockEntity(pos);
        crate.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 16));
        crate.getInventory().setStackInSlot(107, new ItemStack(Items.DIAMOND, 5));

        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, pos);
        helper.assertTrue(result.consumesAction(), "sneak hammer pickup of the crate did not consume: " + result);
        helper.assertBlockNotPresent(ModBlocks.BRONZE_CRATE.get(), pos);
        BlockPos abs = helper.absolutePos(pos);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3.0));
        helper.assertValueEqual(0, drops.size(), "sneak hammer pickup dropped crate items");

        ItemStack picked = findInventoryItem(player, ModItems.BRONZE_CRATE.get());
        helper.assertTrue(!picked.isEmpty(), "picked bronze crate item missing from inventory");
        helper.assertTrue(picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked crate item lost its stored contents");
        helper.assertValueEqual(1, picked.getMaxStackSize(), "picked filled crate item must not stack to 64");

        helper.setBlock(pos, ModBlocks.BRONZE_CRATE.get());
        BlockItem.updateCustomBlockEntityTag(helper.getLevel(), player, abs, picked);
        BlockEntity restoredBe = helper.getBlockEntity(pos);
        helper.assertTrue(restoredBe instanceof MetalCrateBlockEntity, "re-placed crate has no block entity");
        restoredBe.applyComponentsFromItemStack(picked);
        MetalCrateBlockEntity restored = (MetalCrateBlockEntity) restoredBe;
        helper.assertTrue(restored.getInventory().getStackInSlot(0).is(Items.IRON_INGOT)
                        && restored.getInventory().getStackInSlot(0).getCount() == 16,
                "slot 0 contents lost during hammer pickup");
        helper.assertTrue(restored.getInventory().getStackInSlot(107).is(Items.DIAMOND)
                        && restored.getInventory().getStackInSlot(107).getCount() == 5,
                "slot 107 contents lost during hammer pickup");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupEmptyCrateReturnsStackableItem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, ModBlocks.CAST_IRON_CRATE.get());
        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, pos);
        helper.assertTrue(result.consumesAction(), "sneak hammer pickup of the empty crate did not consume: " + result);
        helper.assertBlockNotPresent(ModBlocks.CAST_IRON_CRATE.get(), pos);
        BlockPos abs = helper.absolutePos(pos);
        helper.assertValueEqual(0, helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3.0)).size(),
                "empty crate pickup dropped item entities");

        ItemStack picked = findInventoryItem(player, ModItems.CAST_IRON_CRATE.get());
        helper.assertTrue(!picked.isEmpty(), "picked empty crate item missing from inventory");
        helper.assertValueEqual(1, picked.getCount(), "picked empty crate stack count is wrong");
        helper.assertTrue(!picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "empty crate pickup should return a plain stackable crate item");
        helper.assertValueEqual(64, picked.getMaxStackSize(), "empty crate pickup must stack to 64");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void crateRejectsNestedShulkerAndBlockEntityItems(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.CAST_IRON_CRATE.get());
        MetalCrateBlockEntity crate = helper.getBlockEntity(CORE);
        MoltaItemHandler handler = crate.externalItemHandler();

        ItemStack filledShulker = new ItemStack(Items.SHULKER_BOX);
        filledShulker.set(DataComponents.CONTAINER,
                ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 2))));
        ItemStack chestWithBe = new ItemStack(Items.CHEST);
        CompoundTag beTag = new CompoundTag();
        beTag.putString("id", "minecraft:chest");
        chestWithBe.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(beTag));
        ItemStack containerItem = new ItemStack(Items.IRON_INGOT, 4);
        containerItem.set(DataComponents.CONTAINER,
                ItemContainerContents.fromItems(List.of(new ItemStack(Items.COAL, 2))));

        for (ItemStack rejected : List.of(new ItemStack(Items.SHULKER_BOX), filledShulker, chestWithBe,
                containerItem)) {
            ItemStack remainder = handler.insertItem(0, rejected.copy(), false);
            helper.assertValueEqual(rejected.getCount(), remainder.getCount(),
                    "crate accepted a nested container item: " + rejected);
        }
        helper.assertTrue(crate.getInventory().getStackInSlot(0).isEmpty(),
                "rejected nested items still occupied slot 0");
        helper.assertTrue(handler.insertItem(0, new ItemStack(Items.IRON_INGOT, 3), false).isEmpty(),
                "crate stopped accepting ordinary items after nested rejections");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void bronzeCrateQuickMoveFillsSecondPageAndPageButtonsWork(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.BRONZE_CRATE.get());
        MetalCrateBlockEntity crate = helper.getBlockEntity(CORE);
        for (int slot = 0; slot < MetalCrateBlockEntity.SLOTS_PER_PAGE; slot++) {
            crate.getInventory().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "crate_page_mover"));
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 16));
        MetalCrateMenu menu = new MetalCrateMenu(0, player.getInventory(), crate);
        helper.assertValueEqual(0, menu.page(), "bronze crate menu did not open on page 0");

        // Player hotbar slot 0 is menu slot 54 + 27.
        int hotbarMenuSlot = MetalCrateMenu.SLOTS_PER_PAGE + 27;
        helper.assertTrue(menu.getSlot(hotbarMenuSlot).getItem().is(Items.DIAMOND),
                "test setup did not place diamonds in the player hotbar");
        menu.quickMoveStack(player, hotbarMenuSlot);
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(),
                "quickMoveStack left diamonds in the player hotbar");
        helper.assertTrue(crate.getInventory().getStackInSlot(54).is(Items.DIAMOND)
                        && crate.getInventory().getStackInSlot(54).getCount() == 16,
                "quickMoveStack did not spill into page 2 slot 54 when page 1 was full");

        helper.assertTrue(menu.clickMenuButton(player, MetalCrateMenu.BUTTON_NEXT_PAGE),
                "next-page button was rejected");
        helper.assertValueEqual(1, menu.page(), "next-page button did not advance to page 1");
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.DIAMOND)
                        && menu.getSlot(0).getItem().getCount() == 16,
                "page 1 slot 0 did not show the diamonds moved into slot 54");
        helper.assertTrue(menu.clickMenuButton(player, MetalCrateMenu.BUTTON_PREVIOUS_PAGE),
                "previous-page button was rejected");
        helper.assertValueEqual(0, menu.page(), "previous-page button did not return to page 0");
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.COBBLESTONE)
                        && menu.getSlot(0).getItem().getCount() == 64,
                "page 0 slot 0 did not show the original cobblestone");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void hammerClickTurnsCrateFrontToClickedFaceInAllSixDirections(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, ModBlocks.CAST_IRON_CRATE.get().defaultBlockState()
                .setValue(MetalCrateBlock.FACING, Direction.NORTH));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        player.setShiftKeyDown(false);

        for (Direction face : new Direction[] { Direction.EAST, Direction.SOUTH, Direction.UP, Direction.DOWN, Direction.WEST, Direction.NORTH }) {
            BlockPos abs = helper.absolutePos(pos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), face, abs, false);
            ItemStack hammer = player.getItemInHand(InteractionHand.MAIN_HAND);
            UseOnContext ctx = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, hammer, hit);
            InteractionResult result = hammer.useOn(ctx);
            helper.assertTrue(result.consumesAction(), "hammer click on " + face + " did not consume: " + result);
            Direction actual = helper.getBlockState(pos).getValue(MetalCrateBlock.FACING);
            helper.assertValueEqual(face, actual, "crate did not face clicked side " + face);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void crateAutoDisplayShowsMostAbundantItemAndSyncsLightweightTag(GameTestHelper helper) {
        helper.setBlock(CORE, ModBlocks.BRONZE_CRATE.get());
        MetalCrateBlockEntity crate = helper.getBlockEntity(CORE);
        helper.assertTrue(crate.getDisplayItem().isEmpty(), "empty crate should display nothing");

        crate.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 8));
        helper.assertTrue(crate.getDisplayItem().is(Items.IRON_INGOT),
                "crate did not display sole stored item");

        // Split 20 copper ingots across two slots (12 + 8 > 8 iron) -> should switch to copper.
        crate.getInventory().setStackInSlot(1, new ItemStack(Items.COPPER_INGOT, 12));
        crate.getInventory().setStackInSlot(54, new ItemStack(Items.COPPER_INGOT, 8));
        helper.assertTrue(crate.getDisplayItem().is(Items.COPPER_INGOT),
                "crate did not sum across slots to pick most abundant item (copper)");

        // Client sync update tag carries only DisplayItem, never the full Inventory.
        CompoundTag updateTag = crate.getUpdateTag(helper.getLevel().registryAccess());
        helper.assertTrue(updateTag.contains("DisplayItem"), "update tag missing DisplayItem");
        helper.assertTrue(!updateTag.contains("Inventory"), "update tag leaked full Inventory");

        // Adding 16 more iron (total 24 > 20 copper) switches display back to iron.
        crate.getInventory().setStackInSlot(2, new ItemStack(Items.IRON_INGOT, 16));
        helper.assertTrue(crate.getDisplayItem().is(Items.IRON_INGOT),
                "crate did not switch display to iron once iron total exceeded copper");

        // Emptying crate clears the displayed item.
        crate.clearContents();
        helper.assertTrue(crate.getDisplayItem().isEmpty(),
                "emptied crate did not clear DisplayItem");
        helper.succeed();
    }
}
