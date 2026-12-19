package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.block.PressureDrumBlock;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamVacuumBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Sneak + right-click with the smithing hammer picks up an eligible machine or
 * storage monument together with its contents, without dropping items, and
 * re-placing the item restores the stored block-entity state.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaHammerPickupGameTests {

    private static void placeCrusher(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, facing));
        for (Vec3i offset : SteamCrusherBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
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

    private static int itemEntityCount(GameTestHelper helper, BlockPos relativeCenter, double inflate) {
        BlockPos abs = helper.absolutePos(relativeCenter);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(inflate)).size();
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

    private static void replacePickedBlock(GameTestHelper helper, Player player, BlockPos relativePos,
            BlockState state, ItemStack picked) {
        BlockPos abs = helper.absolutePos(relativePos);
        helper.setBlock(relativePos, state);
        BlockItem.updateCustomBlockEntityTag(helper.getLevel(), player, abs, picked);
        BlockEntity be = helper.getBlockEntity(relativePos);
        if (be != null) {
            be.applyComponentsFromItemStack(picked);
        }
        helper.getBlockState(relativePos).getBlock().setPlacedBy(helper.getLevel(), abs,
                helper.getBlockState(relativePos), player, picked);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupPreservesCrusherContents(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeCrusher(helper, pos);
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(pos);
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 5));
        crusher.getInventory().setStackInSlot(1, new ItemStack(ModItems.IRON_DUST.get(), 7));
        crusher.getInventory().setStackInSlot(3, new ItemStack(ModItems.AUTO_EJECT_GEAR.get(), 1));

        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, pos);
        helper.assertTrue(result.consumesAction(), "sneak hammer pickup did not consume: " + result);
        helper.assertBlockNotPresent(ModBlocks.STEAM_CRUSHER.get(), pos);
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), pos.above());
        helper.assertValueEqual(0, itemEntityCount(helper, pos, 3.0),
                "sneak hammer pickup dropped item entities");

        ItemStack picked = findInventoryItem(player, ModItems.STEAM_CRUSHER.get());
        helper.assertTrue(!picked.isEmpty(), "picked crusher item missing from inventory");
        helper.assertTrue(picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked crusher item has no block entity data");

        BlockState replaced = ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.EAST);
        replacePickedBlock(helper, player, pos, replaced, picked);
        SteamCrusherBlockEntity restored = helper.getBlockEntity(pos);
        helper.assertTrue(restored != null, "re-placed crusher has no block entity");
        helper.assertTrue(restored.getInventory().getStackInSlot(0).is(Items.RAW_IRON)
                && restored.getInventory().getStackInSlot(0).getCount() == 5,
                "input stack not restored: " + restored.getInventory().getStackInSlot(0));
        helper.assertTrue(restored.getInventory().getStackInSlot(1).is(ModItems.IRON_DUST.get())
                && restored.getInventory().getStackInSlot(1).getCount() == 7,
                "output stack not restored: " + restored.getInventory().getStackInSlot(1));
        helper.assertTrue(restored.getInventory().getStackInSlot(3).is(ModItems.AUTO_EJECT_GEAR.get())
                && restored.getInventory().getStackInSlot(3).getCount() == 1,
                "module stack not restored: " + restored.getInventory().getStackInSlot(3));
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupFromProxyPreservesLargeTankFluid(GameTestHelper helper) {
        BlockPos core = new BlockPos(3, 1, 3);
        helper.setBlock(core, ModBlocks.LARGE_BRONZE_TANK.get());
        BlockPos absCore = helper.absolutePos(core);
        ModBlocks.LARGE_BRONZE_TANK.get().setPlacedBy(helper.getLevel(), absCore,
                helper.getBlockState(core), null, ItemStack.EMPTY);
        LargeBronzeTankBlockEntity tank = helper.getBlockEntity(core);
        int filled = tank.externalFluidHandler().fill(new FluidStack(Fluids.WATER, 10_000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(10_000, filled, "tank did not accept 10000 mB water");

        BlockPos proxy = core.offset(1, 1, 0);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), proxy);
        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, proxy);
        helper.assertTrue(result.consumesAction(), "sneak hammer pickup from proxy did not consume: " + result);
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos cell = core.offset(dx, dy, dz);
                    helper.assertBlockNotPresent(ModBlocks.LARGE_BRONZE_TANK.get(), cell);
                    helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), cell);
                }
            }
        }
        helper.assertValueEqual(0, itemEntityCount(helper, core, 4.0),
                "sneak hammer pickup of the tank dropped item entities");

        ItemStack picked = findInventoryItem(player, ModItems.LARGE_BRONZE_TANK.get());
        helper.assertTrue(!picked.isEmpty(), "picked tank item missing from inventory");
        helper.assertTrue(picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked tank item has no block entity data");

        replacePickedBlock(helper, player, core, ModBlocks.LARGE_BRONZE_TANK.get().defaultBlockState(), picked);
        LargeBronzeTankBlockEntity restored = helper.getBlockEntity(core);
        helper.assertTrue(restored != null, "re-placed tank has no block entity");
        helper.assertValueEqual(10_000, restored.getFluidAmount(), "tank fluid amount not restored");
        helper.assertTrue(restored.getFluid().getFluid() == Fluids.WATER, "tank fluid is not water");
        int proxies = 0;
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (!(dx == 0 && dy == 0 && dz == 0)
                            && helper.getBlockState(core.offset(dx, dy, dz)).is(ModBlocks.MACHINE_PART.get())) {
                        proxies++;
                    }
                }
            }
        }
        helper.assertValueEqual(26, proxies, "re-placed tank proxy count");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void nonSneakHammerRightClickStillRotatesCrusher(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeCrusher(helper, pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        BlockState before = helper.getBlockState(pos);
        InteractionResult result = hammerUseOn(helper, player, pos);
        helper.assertTrue(result.consumesAction(), "non-sneak hammer rotation did not consume: " + result);
        BlockState after = helper.getBlockState(pos);
        helper.assertTrue(after.is(ModBlocks.STEAM_CRUSHER.get()), "crusher block disappeared on rotation");
        helper.assertTrue(after.getValue(SteamCrusherBlock.FACING)
                        == before.getValue(SteamCrusherBlock.FACING).getClockWise(),
                "crusher facing did not rotate clockwise: " + after.getValue(SteamCrusherBlock.FACING));
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), pos.above());
        helper.succeed();
    }

    private static ItemStack pickUpWithSneakHammer(GameTestHelper helper, BlockPos pos, Block expectedBlock,
            Item expectedItem, double inflate) {
        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, pos);
        helper.assertTrue(result.consumesAction(), "sneak hammer pickup at " + pos + " did not consume: " + result);
        helper.assertBlockNotPresent(expectedBlock, pos);
        helper.assertValueEqual(0, itemEntityCount(helper, pos, inflate),
                "sneak hammer pickup at " + pos + " dropped item entities");
        ItemStack picked = findInventoryItem(player, expectedItem);
        helper.assertTrue(!picked.isEmpty(), "picked item at " + pos + " missing from inventory");
        helper.assertTrue(picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked item at " + pos + " has no block entity data");
        return picked;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupPreservesPressureDrumSteam(GameTestHelper helper) {
        BlockPos drumPos = new BlockPos(2, 1, 2);
        BlockState drumState = ModBlocks.PRESSURE_DRUM.get().defaultBlockState()
                .setValue(PressureDrumBlock.FACING, Direction.EAST);
        helper.setBlock(drumPos, drumState);
        ((PressureDrumBlock) ModBlocks.PRESSURE_DRUM.get()).setPlacedBy(helper.getLevel(),
                helper.absolutePos(drumPos), drumState, null, ItemStack.EMPTY);
        PressureDrumBlockEntity drum = helper.getBlockEntity(drumPos);
        int first = drum.externalFluidHandler().fill(new FluidStack(ModFluids.STEAM.get(), 2400),
                IFluidHandler.FluidAction.EXECUTE);
        int second = drum.externalFluidHandler().fill(new FluidStack(ModFluids.STEAM.get(), 2400),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(2400, first, "first pressure drum steam fill");
        helper.assertValueEqual(2400, second, "second pressure drum steam fill");
        helper.assertValueEqual(4800, drum.externalFluidHandler().getFluidInTank(0).getAmount(),
                "pressure drum steam before pickup");

        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, drumPos);
        helper.assertTrue(result.consumesAction(),
                "sneak hammer pickup of pressure drum did not consume: " + result);
        helper.assertBlockNotPresent(ModBlocks.PRESSURE_DRUM.get(), drumPos);
        for (Vec3i offset : PressureDrumBlock.FOOTPRINT.worldOffsets(Direction.EAST)) {
            BlockPos cell = drumPos.offset(offset);
            helper.assertBlockNotPresent(ModBlocks.PRESSURE_DRUM.get(), cell);
            helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), cell);
        }
        helper.assertValueEqual(0, itemEntityCount(helper, drumPos, 4.0),
                "sneak hammer pickup of the pressure drum dropped item entities");

        ItemStack picked = findInventoryItem(player, ModItems.PRESSURE_DRUM.get());
        helper.assertTrue(!picked.isEmpty(), "picked pressure drum item missing from inventory");
        helper.assertTrue(picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked pressure drum has no block entity data");

        replacePickedBlock(helper, player, drumPos, drumState, picked);
        PressureDrumBlockEntity restored = helper.getBlockEntity(drumPos);
        helper.assertTrue(restored != null, "re-placed pressure drum has no block entity");
        FluidStack savedShare = restored.getSavedPoolShare();
        helper.assertTrue(savedShare.getFluid() == ModFluids.STEAM.get() && savedShare.getAmount() == 4800,
                "pressure drum saved steam share not restored: " + savedShare);
        helper.runAfterDelay(10, () -> {
            PressureDrumBlockEntity live = helper.getBlockEntity(drumPos);
            helper.assertTrue(live != null, "re-placed pressure drum block entity vanished");
            FluidStack held = live.externalFluidHandler().getFluidInTank(0);
            helper.assertTrue(held.getFluid() == ModFluids.STEAM.get() && held.getAmount() == 4800,
                    "pressure drum steam not restored into its pool: " + held);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupPreservesStandaloneCastIronTankAndProtectsStacking(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(2, 1, 2);
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());
        CastIronTankBlockEntity tank = helper.getBlockEntity(tankPos);
        int filled = tank.getFluidHandler().fill(new FluidStack(Fluids.WATER, 5000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(5000, filled, "standalone tank did not accept water");
        helper.assertValueEqual(5000, tank.getFluidAmountMb(), "standalone tank fluid before pickup");

        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, tankPos);
        helper.assertTrue(result.consumesAction(),
                "sneak hammer pickup of cast iron tank did not consume: " + result);
        helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), tankPos);
        helper.assertValueEqual(0, itemEntityCount(helper, tankPos, 3.0),
                "sneak hammer pickup of the cast iron tank dropped item entities");

        ItemStack picked = findInventoryItem(player, ModItems.CAST_IRON_TANK.get());
        helper.assertTrue(!picked.isEmpty(), "picked cast iron tank item missing from inventory");
        helper.assertTrue(picked.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked cast iron tank missing block entity data");

        replacePickedBlock(helper, player, tankPos, ModBlocks.CAST_IRON_TANK.get().defaultBlockState(), picked);
        CastIronTankBlockEntity restored = helper.getBlockEntity(tankPos);
        helper.assertTrue(restored != null, "re-placed cast iron tank has no block entity");
        helper.assertValueEqual(5000, restored.getFluidAmountMb(), "cast iron tank water not restored");
        helper.assertTrue(restored.getCombinedFluid().getFluid() == Fluids.WATER,
                "restored cast iron tank fluid is not water: " + restored.getCombinedFluid());

        // A tank item carrying oil must be rejected without consuming it or changing the tank.
        BlockPos oilSourcePos = new BlockPos(4, 1, 2);
        helper.setBlock(oilSourcePos, ModBlocks.CAST_IRON_TANK.get());
        CastIronTankBlockEntity oilSource = helper.getBlockEntity(oilSourcePos);
        int oilFilled = oilSource.getFluidHandler().fill(new FluidStack(ModFluids.CATALYST_OIL.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(1000, oilFilled, "oil source tank did not accept catalyst oil");
        Player oilPlayer = sneakingPlayerWithHammer(helper);
        InteractionResult oilPickup = hammerUseOn(helper, oilPlayer, oilSourcePos);
        helper.assertTrue(oilPickup.consumesAction(),
                "sneak hammer pickup of oil tank did not consume: " + oilPickup);
        ItemStack oilCarried = findInventoryItem(oilPlayer, ModItems.CAST_IRON_TANK.get());
        helper.assertTrue(!oilCarried.isEmpty() && oilCarried.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked oil tank item missing block entity data");
        oilCarried.setCount(1);
        oilPlayer.setShiftKeyDown(false);
        BlockPos clicked = helper.absolutePos(tankPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        ItemInteractionResult mismatch = helper.getBlockState(tankPos).useItemOn(oilCarried,
                helper.getLevel(), oilPlayer, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(mismatch == ItemInteractionResult.FAIL,
                "stacking an oil-carrying tank onto a water tank did not FAIL: " + mismatch);
        helper.assertValueEqual(1, oilCarried.getCount(), "failed stacking consumed the carried tank item");
        helper.assertBlockNotPresent(ModBlocks.CAST_IRON_TANK.get(), tankPos.above());
        helper.assertValueEqual(5000, restored.getFluidAmountMb(), "failed stacking changed the tank fluid");

        // A matching water-carrying tank item merges its fluid into the column.
        BlockPos waterSourcePos = new BlockPos(2, 1, 4);
        helper.setBlock(waterSourcePos, ModBlocks.CAST_IRON_TANK.get());
        CastIronTankBlockEntity waterSource = helper.getBlockEntity(waterSourcePos);
        int waterFilled = waterSource.getFluidHandler().fill(new FluidStack(Fluids.WATER, 2000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(2000, waterFilled, "water source tank did not accept water");
        Player waterPlayer = sneakingPlayerWithHammer(helper);
        InteractionResult waterPickup = hammerUseOn(helper, waterPlayer, waterSourcePos);
        helper.assertTrue(waterPickup.consumesAction(),
                "sneak hammer pickup of water tank did not consume: " + waterPickup);
        ItemStack waterCarried = findInventoryItem(waterPlayer, ModItems.CAST_IRON_TANK.get());
        helper.assertTrue(!waterCarried.isEmpty() && waterCarried.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked water tank item missing block entity data");
        waterCarried.setCount(1);
        waterPlayer.setShiftKeyDown(false);
        ItemInteractionResult match = helper.getBlockState(tankPos).useItemOn(waterCarried,
                helper.getLevel(), waterPlayer, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(match.consumesAction(),
                "stacking a water-carrying tank onto a water tank failed: " + match);
        helper.assertValueEqual(0, waterCarried.getCount(),
                "successful stacking did not consume the carried tank item");
        helper.assertBlockPresent(ModBlocks.CAST_IRON_TANK.get(), tankPos.above());
        helper.assertValueEqual(7000, restored.getFluidAmountMb(),
                "merged tank column fluid after stacking a water-carrying tank");
        helper.assertTrue(restored.getCombinedFluid().getFluid() == Fluids.WATER,
                "merged tank column fluid is not water: " + restored.getCombinedFluid());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void vaultRejectsNestedPackedMachineItem(GameTestHelper helper) {
        BlockPos core = new BlockPos(3, 1, 3);
        helper.setBlock(core, ModBlocks.LARGE_BRONZE_VAULT.get());
        ModBlocks.LARGE_BRONZE_VAULT.get().setPlacedBy(helper.getLevel(), helper.absolutePos(core),
                helper.getBlockState(core), null, ItemStack.EMPTY);
        LargeBronzeVaultBlockEntity vault = helper.getBlockEntity(core);
        helper.assertTrue(vault != null, "placed vault has no block entity");

        ItemStack packedMachine = new ItemStack(ModItems.STEAM_CRUSHER.get());
        packedMachine.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(new CompoundTag()));
        helper.assertTrue(!vault.getInventory().isItemValid(0, packedMachine),
                "vault accepted a packed machine item carrying block entity data");
        ItemStack remainder = vault.getInventory().insertItem(0, packedMachine, false);
        helper.assertValueEqual(1, remainder.getCount(), "vault swallowed a packed machine item on insertion");
        helper.assertTrue(vault.getInventory().getStackInSlot(0).isEmpty(),
                "vault slot is not empty after rejecting a packed machine item");
        helper.assertValueEqual(1, packedMachine.getCount(), "vault insertion mutated the rejected packed item");
        helper.assertValueEqual(0, vault.getUsedSlots(), "vault counted a rejected packed machine item");

        BlockPos crusherPos = new BlockPos(2, 2, 6);
        placeCrusher(helper, crusherPos);
        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, crusherPos);
        helper.assertTrue(result.consumesAction(),
                "sneak hammer pickup of crusher did not consume: " + result);
        ItemStack pickedCrusher = findInventoryItem(player, ModItems.STEAM_CRUSHER.get());
        helper.assertTrue(pickedCrusher.has(DataComponents.BLOCK_ENTITY_DATA),
                "picked crusher has no block entity data");
        int pickedCount = pickedCrusher.getCount();
        ItemStack pickedRemainder = vault.externalItemHandler().insertItem(0, pickedCrusher, false);
        helper.assertValueEqual(pickedCount, pickedRemainder.getCount(),
                "vault swallowed a hammer-picked machine item");
        helper.assertValueEqual(0, vault.getUsedSlots(), "vault counted a rejected hammer-picked machine item");

        helper.assertTrue(vault.getInventory().isItemValid(1, new ItemStack(Items.IRON_INGOT)),
                "vault rejected a normal item");
        ItemStack accepted = vault.getInventory().insertItem(1, new ItemStack(Items.IRON_INGOT, 4), false);
        helper.assertTrue(accepted.isEmpty(), "vault did not accept a normal item");
        helper.assertTrue(!vault.getInventory().isItemValid(2, new ItemStack(Items.SHULKER_BOX)),
                "vault accepted a shulker box that cannot fit inside containers");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupPreservesAutomationMachines(GameTestHelper helper) {
        Player restorer = helper.makeMockPlayer(GameType.SURVIVAL);

        // Steam Crafter: ghost pattern, input stack and steam tank.
        BlockPos crafterPos = new BlockPos(2, 2, 2);
        BlockState crafterState = ModBlocks.STEAM_CRAFTER.get().defaultBlockState()
                .setValue(SteamCrafterBlock.FACING, Direction.EAST);
        helper.setBlock(crafterPos, crafterState);
        ModBlocks.STEAM_CRAFTER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(crafterPos),
                crafterState, restorer, ItemStack.EMPTY);
        SteamCrafterBlockEntity crafter = helper.getBlockEntity(crafterPos);
        crafter.getGhostPattern().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS));
        crafter.getGhostPattern().setStackInSlot(4, new ItemStack(Items.STICK));
        crafter.getInventory().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 3));
        crafter.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 3200),
                IFluidHandler.FluidAction.EXECUTE);
        ItemStack pickedCrafter = pickUpWithSneakHammer(helper, crafterPos, ModBlocks.STEAM_CRAFTER.get(),
                ModItems.STEAM_CRAFTER.get(), 3.0);
        helper.assertTrue(crafter.getInventory().getStackInSlot(0).isEmpty(),
                "picked steam crafter block entity still held its input stack");
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), crafterPos.offset(0, 0, 1));
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), crafterPos.offset(-1, 0, 0));
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), crafterPos.offset(-1, 0, 1));
        replacePickedBlock(helper, restorer, crafterPos, crafterState, pickedCrafter);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), crafterPos.offset(0, 0, 1));
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), crafterPos.offset(-1, 0, 0));
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), crafterPos.offset(-1, 0, 1));
        SteamCrafterBlockEntity restoredCrafter = helper.getBlockEntity(crafterPos);
        helper.assertTrue(restoredCrafter != null, "re-placed steam crafter has no block entity");
        helper.assertTrue(restoredCrafter.getGhostPattern().getStackInSlot(0).is(Items.OAK_PLANKS)
                        && restoredCrafter.getGhostPattern().getStackInSlot(4).is(Items.STICK),
                "steam crafter ghost pattern not restored");
        helper.assertTrue(restoredCrafter.getInventory().getStackInSlot(0).is(Items.OAK_PLANKS)
                        && restoredCrafter.getInventory().getStackInSlot(0).getCount() == 3,
                "steam crafter input stack not restored: " + restoredCrafter.getInventory().getStackInSlot(0));
        helper.assertValueEqual(3200, restoredCrafter.getSteamTank().getFluidAmount(),
                "steam crafter steam not restored");

        // Steam Breaker: buffer inventory and steam tank.
        BlockPos breakerPos = new BlockPos(4, 2, 2);
        BlockState breakerState = ModBlocks.STEAM_BREAKER.get().defaultBlockState()
                .setValue(SteamBreakerBlock.FACING, Direction.DOWN);
        helper.setBlock(breakerPos, breakerState);
        SteamBreakerBlockEntity breaker = helper.getBlockEntity(breakerPos);
        breaker.getInventory().setStackInSlot(2, new ItemStack(Items.COBBLESTONE, 12));
        breaker.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 3500),
                IFluidHandler.FluidAction.EXECUTE);
        ItemStack pickedBreaker = pickUpWithSneakHammer(helper, breakerPos, ModBlocks.STEAM_BREAKER.get(),
                ModItems.STEAM_BREAKER.get(), 3.0);
        helper.assertTrue(breaker.getInventory().getStackInSlot(2).isEmpty(),
                "picked steam breaker block entity still held its buffer stack");
        replacePickedBlock(helper, restorer, breakerPos, breakerState, pickedBreaker);
        SteamBreakerBlockEntity restoredBreaker = helper.getBlockEntity(breakerPos);
        helper.assertTrue(restoredBreaker != null, "re-placed steam breaker has no block entity");
        helper.assertTrue(restoredBreaker.getInventory().getStackInSlot(2).is(Items.COBBLESTONE)
                        && restoredBreaker.getInventory().getStackInSlot(2).getCount() == 12,
                "steam breaker buffer not restored: " + restoredBreaker.getInventory().getStackInSlot(2));
        helper.assertValueEqual(3500, restoredBreaker.getSteamTank().getFluidAmount(),
                "steam breaker steam not restored");

        // Steam Vacuum: buffer inventory and steam tank.
        BlockPos vacuumPos = new BlockPos(2, 2, 4);
        BlockState vacuumState = ModBlocks.STEAM_VACUUM.get().defaultBlockState();
        helper.setBlock(vacuumPos, vacuumState);
        SteamVacuumBlockEntity vacuum = helper.getBlockEntity(vacuumPos);
        vacuum.getInventory().setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 6));
        vacuum.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 1800),
                IFluidHandler.FluidAction.EXECUTE);
        ItemStack pickedVacuum = pickUpWithSneakHammer(helper, vacuumPos, ModBlocks.STEAM_VACUUM.get(),
                ModItems.STEAM_VACUUM.get(), 3.0);
        helper.assertTrue(vacuum.getInventory().getStackInSlot(1).isEmpty(),
                "picked steam vacuum block entity still held its buffer stack");
        replacePickedBlock(helper, restorer, vacuumPos, vacuumState, pickedVacuum);
        SteamVacuumBlockEntity restoredVacuum = helper.getBlockEntity(vacuumPos);
        helper.assertTrue(restoredVacuum != null, "re-placed steam vacuum has no block entity");
        helper.assertTrue(restoredVacuum.getInventory().getStackInSlot(1).is(Items.IRON_INGOT)
                        && restoredVacuum.getInventory().getStackInSlot(1).getCount() == 6,
                "steam vacuum buffer not restored: " + restoredVacuum.getInventory().getStackInSlot(1));
        helper.assertValueEqual(1800, restoredVacuum.getSteamTank().getFluidAmount(),
                "steam vacuum steam not restored");

        // Fluid Bottler: drain mode, process fluid, steam tank and input stack.
        BlockPos bottlerPos = new BlockPos(4, 2, 4);
        BlockState bottlerState = ModBlocks.FLUID_BOTTLER.get().defaultBlockState()
                .setValue(FluidBottlerBlock.FACING, Direction.WEST);
        helper.setBlock(bottlerPos, bottlerState);
        FluidBottlerBlockEntity bottler = helper.getBlockEntity(bottlerPos);
        bottler.toggleDrainMode();
        bottler.getFluidTank().fill(new FluidStack(Fluids.WATER, 1500), IFluidHandler.FluidAction.EXECUTE);
        bottler.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 2600),
                IFluidHandler.FluidAction.EXECUTE);
        bottler.getInventory().setStackInSlot(0, new ItemStack(Items.GLASS_BOTTLE, 2));
        helper.assertTrue(bottler.isDrainMode(), "fluid bottler did not enter drain mode");
        ItemStack pickedBottler = pickUpWithSneakHammer(helper, bottlerPos, ModBlocks.FLUID_BOTTLER.get(),
                ModItems.FLUID_BOTTLER.get(), 3.0);
        helper.assertTrue(bottler.getInventory().getStackInSlot(0).isEmpty(),
                "picked fluid bottler block entity still held its input stack");
        replacePickedBlock(helper, restorer, bottlerPos, bottlerState, pickedBottler);
        FluidBottlerBlockEntity restoredBottler = helper.getBlockEntity(bottlerPos);
        helper.assertTrue(restoredBottler != null, "re-placed fluid bottler has no block entity");
        helper.assertTrue(restoredBottler.isDrainMode(), "fluid bottler drain mode not restored");
        helper.assertValueEqual(1500, restoredBottler.getFluidAmount(), "fluid bottler water not restored");
        helper.assertTrue(restoredBottler.getFluidTank().getFluid().getFluid() == Fluids.WATER
                        && restoredBottler.getFluidTank().getFluid().getAmount() == 1500,
                "fluid bottler process fluid not restored: " + restoredBottler.getFluidTank().getFluid());
        helper.assertValueEqual(2600, restoredBottler.getSteamTank().getFluidAmount(),
                "fluid bottler steam not restored");
        helper.assertTrue(restoredBottler.getInventory().getStackInSlot(0).is(Items.GLASS_BOTTLE)
                        && restoredBottler.getInventory().getStackInSlot(0).getCount() == 2,
                "fluid bottler input stack not restored: " + restoredBottler.getInventory().getStackInSlot(0));
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void sneakingHammerPickupRecallsDockBotCargo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.STEAM_SCAVENGER_DOCK.get());
        SteamScavengerDockBlockEntity dock = helper.getBlockEntity(pos);
        helper.assertTrue(dock != null, "scavenger dock has no block entity");
        BlockPos abs = helper.absolutePos(pos);

        ScavengerBotEntity bot = ModEntities.SCAVENGER_BOT.get().create(helper.getLevel());
        helper.assertTrue(bot != null, "failed to create scavenger bot");
        if (bot == null) {
            return;
        }
        bot.moveTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        bot.setDockPos(abs);
        bot.getCargo().setStackInSlot(0, new ItemStack(Items.DIAMOND, 5));
        helper.getLevel().addFreshEntity(bot);

        Player player = sneakingPlayerWithHammer(helper);
        InteractionResult result = hammerUseOn(helper, player, pos);
        helper.assertTrue(result.consumesAction(),
                "sneak hammer pickup of scavenger dock did not consume: " + result);
        helper.assertBlockNotPresent(ModBlocks.STEAM_SCAVENGER_DOCK.get(), pos);
        helper.assertValueEqual(0, itemEntityCount(helper, pos, 4.0),
                "pickup dropped the bot's cargo on the ground");

        ItemStack picked = findInventoryItem(player, ModItems.STEAM_SCAVENGER_DOCK.get());
        helper.assertTrue(!picked.isEmpty(), "picked scavenger dock item missing from inventory");
        var blockEntityData = picked.get(DataComponents.BLOCK_ENTITY_DATA);
        helper.assertTrue(blockEntityData != null, "picked scavenger dock has no block entity data");
        ItemStackHandler saved = new ItemStackHandler(SteamScavengerDockBlockEntity.BUFFER_SLOTS);
        saved.deserializeNBT(helper.getLevel().registryAccess(),
                blockEntityData.copyTag().getCompound("Inventory"));
        int savedDiamonds = 0;
        for (int slot = 0; slot < saved.getSlots(); slot++) {
            if (saved.getStackInSlot(slot).is(Items.DIAMOND)) {
                savedDiamonds += saved.getStackInSlot(slot).getCount();
            }
        }
        helper.assertValueEqual(5, savedDiamonds, "the bot's cargo was not saved into the picked-up dock");
        helper.succeed();
    }
}
