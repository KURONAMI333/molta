package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AnchorCoreBlock;
import com.kuronami.molta.registry.block.GreatForgePressBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SubterraneanRelayBlock;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanRelayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.Map;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaEndgameGameTests {

    private static void placeParts(GameTestHelper helper, BlockPos pos, MachineFootprint footprint) {
        for (Vec3i offset : footprint.worldOffsets(Direction.EAST)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeAnchor(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.ANCHOR_CORE.get().defaultBlockState()
                .setValue(AnchorCoreBlock.FACING, Direction.EAST));
        placeParts(helper, pos, AnchorCoreBlock.FOOTPRINT);
    }

    private static void placeRelay(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.SUBTERRANEAN_RELAY.get().defaultBlockState()
                .setValue(SubterraneanRelayBlock.FACING, Direction.EAST));
        placeParts(helper, pos, SubterraneanRelayBlock.FOOTPRINT);
    }

    private static void placePress(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.GREAT_FORGE_PRESS.get().defaultBlockState()
                .setValue(GreatForgePressBlock.FACING, Direction.EAST));
        placeParts(helper, pos, GreatForgePressBlock.FOOTPRINT);
    }

    private static void placeCrusher(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.EAST));
        placeParts(helper, pos, SteamCrusherBlock.FOOTPRINT);
    }

    private static BlockState pipeRowState(Map<Direction, PipeConnection> connections) {
        BlockState state = ModBlocks.CAST_IRON_FLUID_PIPE.get().defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    /** Tops the feed segment up through its west pipe handler in rate-sized chunks. */
    private static void topUpFeedSegment(GameTestHelper helper, BlockPos pipePos, int wantMb) {
        FluidPipeBlockEntity pipe = helper.getBlockEntity(pipePos);
        if (pipe == null) {
            return;
        }
        MoltaFluidHandler handler = pipe.handler(null);
        int total = 0;
        int guard = 0;
        while (total < wantMb && guard++ < 200) {
            int want = Math.min(FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK, wantMb - total);
            int accepted = handler.fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), want),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) {
                break;
            }
            total += accepted;
        }
    }

    private static SteamBuggyEntity spawnBuggy(GameTestHelper helper, BlockPos relPos) {
        SteamBuggyEntity buggy = ModEntities.STEAM_BUGGY.get().create(helper.getLevel());
        BlockPos abs = helper.absolutePos(relPos);
        buggy.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        helper.getLevel().addFreshEntity(buggy);
        return buggy;
    }

    private static int countItem(com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity be,
            int fromSlot, int toSlot, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = fromSlot; slot <= toSlot; slot++) {
            ItemStack stack = be.getInventory().getStackInSlot(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void anchorCoreForcesChunksAndHonorsHysteresis(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeAnchor(helper, pos);
        AnchorCoreBlockEntity anchor = helper.getBlockEntity(pos);
        anchor.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 8000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(anchor.isForcingChunks(), "anchor core is not forcing chunks");
            helper.assertTrue(anchor.getForcedChunkCount() == 9,
                    "expected 9 forced chunks, got " + anchor.getForcedChunkCount());
            anchor.getSteamTank().drain(8000, MoltaFluidHandler.FluidAction.EXECUTE);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(anchor.isForcingChunks(),
                        "anchor core released chunks before the grace period expired");
                helper.runAfterDelay(200, () -> {
                    helper.assertTrue(!anchor.isForcingChunks(),
                            "anchor core still forcing chunks after the grace period");
                    helper.assertTrue(anchor.getForcedChunkCount() == 0,
                            "forced chunks not released: " + anchor.getForcedChunkCount());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void subterraneanRelayTransfersFluidAndItemsWhenLinked(GameTestHelper helper) {
        BlockPos posA = new BlockPos(1, 2, 2);
        BlockPos posB = new BlockPos(5, 2, 2);
        placeRelay(helper, posA);
        placeRelay(helper, posB);
        SubterraneanRelayBlockEntity relayA = helper.getBlockEntity(posA);
        SubterraneanRelayBlockEntity relayB = helper.getBlockEntity(posB);
        relayA.setLinkedPos(helper.absolutePos(posB));
        relayB.setLinkedPos(helper.absolutePos(posA));
        relayA.setRelayMode(com.kuronami.molta.logic.RelayMode.SEND);
        relayB.setRelayMode(com.kuronami.molta.logic.RelayMode.RECEIVE);
        // A chest under the receiving relay proves the eject covers DOWN.
        BlockPos chestPos = new BlockPos(5, 1, 2);
        helper.setBlock(chestPos, net.minecraft.world.level.block.Blocks.CHEST);
        relayA.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 8000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        relayB.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 8000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        relayA.getFluidBuffer().fill(new MoltaFluidStack(Fluids.WATER, 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        relayA.getItemBuffer().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 5));
        helper.succeedWhen(() -> {
            helper.assertTrue(relayB.getFluidBuffer().getFluidAmount() > 0,
                    "partner relay did not receive fluid");
            helper.assertTrue(relayA.getFluidBuffer().getFluidAmount() == 0,
                    "fluid ping-ponged back to the sender");
            int chestItems = countChestItems(helper, chestPos, Items.IRON_INGOT);
            helper.assertTrue(chestItems == 5,
                    "receiving relay did not eject the items downward into the chest: " + chestItems);
            int bounced = 0;
            for (int slot = 0; slot < relayA.getItemBuffer().getSlots(); slot++) {
                ItemStack stack = relayA.getItemBuffer().getStackInSlot(slot);
                if (stack.is(Items.IRON_INGOT)) {
                    bounced += stack.getCount();
                }
            }
            helper.assertTrue(bounced == 0, "items ping-ponged back to the sender: " + bounced);
        });
    }

    private static int countChestItems(GameTestHelper helper, BlockPos pos, net.minecraft.world.item.Item item) {
        if (!(helper.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) {
            return -1;
        }
        int total = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }


    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void greatForgePressBatchesEightAndParallelChamberRules(GameTestHelper helper) {
        BlockPos pressPos = new BlockPos(3, 2, 3);
        placePress(helper, pressPos);
        // The 8-slot strike draws 6,400 mB at once, more than the internal
        // 4,000 mB tank holds, so feed the press from a filled pipe segment
        // under its base (faces along the row only, no push into the press).
        BlockPos feedPipePos = new BlockPos(2, 1, 3);
        for (int x = 2; x <= 6; x++) {
            java.util.Map<Direction, PipeConnection> links = new java.util.EnumMap<>(Direction.class);
            if (x > 2) {
                links.put(Direction.WEST, PipeConnection.NORMAL);
            }
            if (x < 6) {
                links.put(Direction.EAST, PipeConnection.NORMAL);
            }
            helper.setBlock(new BlockPos(x, 1, 3), pipeRowState(links));
        }
        GreatForgePressBlockEntity press = helper.getBlockEntity(pressPos);
        for (int slot = 0; slot < GreatForgePressBlockEntity.INPUT_SLOTS; slot++) {
            press.getInventory().setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, 1));
        }
        ItemStack rejected = press.getInventory().insertItem(9,
                new ItemStack(ModItems.PARALLEL_CHAMBER.get(), 1), false);
        helper.assertTrue(rejected.getCount() == 1,
                "great forge press accepted a parallel chamber");

        BlockPos crusherPos = new BlockPos(6, 2, 1);
        placeCrusher(helper, crusherPos);
        SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
        crusher.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 4));
        ItemStack accepted = crusher.getInventory().insertItem(3,
                new ItemStack(ModItems.PARALLEL_CHAMBER.get(), 3), false);
        helper.assertTrue(accepted.isEmpty(), "steam crusher rejected a parallel chamber");

        helper.succeedWhen(() -> {
            SteamSegment feed = SteamNetworkManager.get((ServerLevel) helper.getLevel())
                    .getSegment((ServerLevel) helper.getLevel(), helper.absolutePos(feedPipePos));
            if (feed == null || feed.amountMb() < 6400) {
                topUpFeedSegment(helper, feedPipePos, 7500);
            }
            if (press.getSteamAmount() < 2000) {
                press.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                        MoltaFluidHandler.FluidAction.EXECUTE);
            }
            if (crusher.getSteamAmount() < 2000) {
                crusher.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                        MoltaFluidHandler.FluidAction.EXECUTE);
            }
            int plates = countItem(press, GreatForgePressBlockEntity.OUTPUT_SLOT,
                    GreatForgePressBlockEntity.OUTPUT_SLOT, ModItems.IRON_PLATE.get());
            helper.assertTrue(plates == 8,
                    "press did not batch eight slots in one cycle: plates=" + plates
                            + " steam=" + press.getSteamAmount()
                            + " progress=" + press.getProgress() + "/" + press.getEffectiveTicks()
                            + " active=" + press.isActive()
                            + " slot0=" + press.getInventory().getStackInSlot(0)
                            + " slot8=" + press.getInventory().getStackInSlot(8));
            int dust = countItem(crusher, 1, 2, ModItems.IRON_DUST.get());
            helper.assertTrue(dust == 4,
                    "parallel chamber did not batch four units in one cycle: dust=" + dust
                            + " input=" + crusher.getInventory().getStackInSlot(0));
            helper.assertTrue(crusher.getInventory().getStackInSlot(0).isEmpty(),
                    "crusher input was not fully consumed by the batch");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void buggySuperchargerUpgradesBuggy(GameTestHelper helper) {
        SteamBuggyEntity buggy = spawnBuggy(helper, new BlockPos(2, 1, 2));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.BUGGY_SUPERCHARGER.get(), 1));
        var result = buggy.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction(), "supercharger install did not consume the interaction");
        helper.assertTrue(buggy.isSupercharged(), "buggy was not supercharged");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(),
                "supercharger was not consumed from the hand");
        helper.assertTrue(buggy.fireImmune(), "supercharged buggy is not fire immune");
        helper.assertTrue(!buggy.hurt(helper.getLevel().damageSources().lava(), 4.0F),
                "supercharged buggy took lava damage");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 40)
    public static void serverConfigSpecDefaultsMatchConstants(GameTestHelper helper) {
        var spec = com.kuronami.molta.config.MoltaConfig.spec();
        helper.assertTrue(spec != null, "MoltaConfig.spec() was null");
        helper.assertTrue(spec.isLoaded(), "MoltaConfig SERVER spec did not load on server");
        java.util.Set<String> expectedKeys = java.util.Set.of(
                "steamBoilerOutputPercent", "waterIntakeRateMbPerTick", "overpressureVentKnockback",
                "anchorCoreEnabled", "anchorCoreChunkRadius",
                "subterraneanBoreSteamCostPercent",
                "magmaCoreScramEnabled", "dwarvenOutpostAutomatonEnabled",
                "automatonWorkSpeedPercent", "automatonMinerEnabled", "buggyDrillEnabled",
                "coreForgingTimePercent", "tinOreEnabled", "leadOreEnabled");
        var values = spec.getValues().valueMap();
        helper.assertTrue(values.keySet().equals(expectedKeys),
                "server config keys mismatch: " + values.keySet());
        for (var entry : values.entrySet()) {
            Object value = entry.getValue();
            helper.assertTrue(value instanceof net.neoforged.neoforge.common.ModConfigSpec.IntValue
                            || value instanceof net.neoforged.neoforge.common.ModConfigSpec.BooleanValue,
                    "server config " + entry.getKey() + " must be an IntValue or BooleanValue, got " + value);
            helper.assertTrue(!(value instanceof net.neoforged.neoforge.common.ModConfigSpec.DoubleValue),
                    "server config " + entry.getKey() + " must not be a DoubleValue");
        }
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.steamBoilerOutputPercent() == 100,
                "default boiler output percent mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.waterIntakeRateMbPerTick() == 16,
                "default water intake rate mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.overpressureVentKnockback(),
                "default overpressureVentKnockback mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.anchorCoreEnabled(),
                "default anchorCoreEnabled mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.anchorCoreChunkRadius() == 1,
                "default anchorCoreChunkRadius mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.subterraneanBoreSteamCostPercent() == 100,
                "default subterraneanBoreSteamCostPercent mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.magmaCoreScramEnabled(),
                "default magmaCoreScramEnabled mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.dwarvenOutpostAutomatonEnabled(),
                "default dwarvenOutpostAutomatonEnabled mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.automatonWorkSpeedPercent() == 100,
                "default automatonWorkSpeedPercent mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.automatonMinerEnabled(),
                "default automatonMinerEnabled mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.buggyDrillEnabled(),
                "default buggyDrillEnabled mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.coreForgingTimePercent() == 100,
                "default coreForgingTimePercent mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.tinOreEnabled(),
                "default tinOreEnabled mismatch");
        helper.assertTrue(com.kuronami.molta.config.MoltaConfig.leadOreEnabled(),
                "default leadOreEnabled mismatch");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 40)
    public static void configOreTogglePlacementModifierIsRegistered(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.PLACEMENT_MODIFIER_TYPE);
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Molta.MODID, "config_ore_toggle");
        helper.assertTrue(registry.containsKey(id),
                "placement modifier type " + id + " is not registered");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void greatForgePressHoldsProgressAndDrawsNothingWhileStarved(GameTestHelper helper) {
        BlockPos pressPos = new BlockPos(3, 2, 3);
        placePress(helper, pressPos);
        BlockPos feedPipePos = new BlockPos(2, 1, 3);
        for (int x = 2; x <= 6; x++) {
            java.util.Map<Direction, PipeConnection> links = new java.util.EnumMap<>(Direction.class);
            if (x > 2) {
                links.put(Direction.WEST, PipeConnection.NORMAL);
            }
            if (x < 6) {
                links.put(Direction.EAST, PipeConnection.NORMAL);
            }
            helper.setBlock(new BlockPos(x, 1, 3), pipeRowState(links));
        }
        GreatForgePressBlockEntity press = helper.getBlockEntity(pressPos);
        press.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));

        // One strike of a single ingot draws 3,200 mB; prime the feed
        // segment with only 1,000 mB and leave the internal tank empty.
        helper.runAfterDelay(5, () -> {
            topUpFeedSegment(helper, feedPipePos, 1000);
            SteamSegment feed = SteamNetworkManager.get((ServerLevel) helper.getLevel())
                    .getSegment((ServerLevel) helper.getLevel(), helper.absolutePos(feedPipePos));
            helper.assertTrue(feed != null, "feed segment missing after priming");
            helper.assertValueEqual(feed.amountMb(), 1000L, "feed segment primed amount");

            helper.runAfterDelay(150, () -> {
                // Pipes auto-connect to the press footprint and push pool
                // fluid into its tank, so while starved the primed 1,000 mB
                // sits split between segment and tank; the combined total
                // must be untouched (no partial strike draw).
                long combined = feed.amountMb() + press.getSteamAmount();
                helper.assertValueEqual(combined, 1000L,
                        "starved press drew steam: segment=" + feed.amountMb()
                                + " tank=" + press.getSteamAmount());
                helper.assertTrue(press.getInventory().getStackInSlot(0).getCount() == 1,
                        "starved press consumed its input: " + press.getInventory().getStackInSlot(0));
                int platesEarly = countItem(press, GreatForgePressBlockEntity.OUTPUT_SLOT,
                        GreatForgePressBlockEntity.OUTPUT_SLOT, ModItems.IRON_PLATE.get());
                helper.assertValueEqual(platesEarly, 0, "starved press produced a plate");
                helper.assertTrue(!press.isActive(), "starved press stayed active");
                helper.assertTrue(press.getProgress() < press.getEffectiveTicks(),
                        "press progress advanced while starved: " + press.getProgress()
                                + "/" + press.getEffectiveTicks());

                topUpFeedSegment(helper, feedPipePos, 3200);
                // The starved press no longer pre-spins to the strike frame,
                // so a full cycle runs after the steam arrives.
                helper.runAfterDelay(200, () -> {
                    int plates = countItem(press, GreatForgePressBlockEntity.OUTPUT_SLOT,
                            GreatForgePressBlockEntity.OUTPUT_SLOT, ModItems.IRON_PLATE.get());
                    helper.assertValueEqual(plates, 1,
                            "press did not strike once the full draw was available: progress="
                                    + press.getProgress() + "/" + press.getEffectiveTicks()
                                    + " steam=" + press.getSteamAmount()
                                    + " slot0=" + press.getInventory().getStackInSlot(0));
                    helper.assertTrue(press.getInventory().getStackInSlot(0).isEmpty(),
                            "press input not consumed after the strike: "
                                    + press.getInventory().getStackInSlot(0));
                    helper.succeed();
                });
            });
        });
    }
}
