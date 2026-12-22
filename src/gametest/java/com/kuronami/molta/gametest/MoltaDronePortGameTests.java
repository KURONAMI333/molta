package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamDroneEntity;
import com.kuronami.molta.item.DroneRouteCardItem;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
public class MoltaDronePortGameTests {

    private static final int SENDER_STEAM_MB = 4000;
    private static final int CARGO_IRON_COUNT = 16;
    private static final int CARGO_WATER_MB = 2000;

    /**
     * Chunk-aligned high-altitude origin inside the test's loaded chunk so
     * the 20-block route and its pipe sinks stay ticking above the shared
     * 9x9x9 GameTest grid.
     */
    private static BlockPos highChunkOrigin(GameTestHelper helper, int yOffset) {
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        return new BlockPos(corner.getX() & ~15, corner.getY() + yOffset, corner.getZ() & ~15);
    }

    private static BlockState pipeState(Block block, Map<Direction, PipeConnection> connections) {
        BlockState state = block.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return state;
    }

    private static void useRouteCardOn(ServerLevel level, Player player, DroneRouteCardItem item,
            ItemStack stack, BlockPos absolutePos, boolean sneak) {
        player.setShiftKeyDown(sneak);
        try {
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolutePos), Direction.UP, absolutePos, false);
            UseOnContext context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
            item.useOn(context);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    /** Saves {@code receiverAbs} on the card, then sneak-links it as the target of {@code senderAbs}. */
    private static void linkWithRouteCard(GameTestHelper helper, BlockPos receiverAbs, BlockPos senderAbs) {
        ServerLevel level = helper.getLevel();
        Player player = FakePlayerFactory.getMinecraft(level);
        ItemStack card = new ItemStack(ModItems.DRONE_ROUTE_CARD.get());
        if (!(card.getItem() instanceof DroneRouteCardItem routeCard)) {
            helper.fail("drone_route_card is not a DroneRouteCardItem");
            return;
        }
        useRouteCardOn(level, player, routeCard, card, receiverAbs, false);
        if (!receiverAbs.equals(DroneRouteCardItem.getSavedPos(card))) {
            helper.fail("route card did not save the receiver port position");
            return;
        }
        useRouteCardOn(level, player, routeCard, card, senderAbs, true);
    }

    private static int countItem(SteamDronePortBlockEntity port, Item item) {
        int total = 0;
        for (int slot = 0; slot < port.getInventory().getSlots(); slot++) {
            ItemStack stack = port.getInventory().getStackInSlot(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static int countItem(ChestBlockEntity chest, Item item) {
        int total = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void loadCargo(SteamDronePortBlockEntity port) {
        port.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), SENDER_STEAM_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        port.getCargoFluidTank().fill(new MoltaFluidStack(Fluids.WATER, CARGO_WATER_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        port.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, CARGO_IRON_COUNT));
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void dronePortTransportsItemsAndFluidOverDistance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 40);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(15, 0, 15);
        BlockPos itemPipePos = receiverPos.west(1);
        BlockPos chestPos = receiverPos.west(2);
        BlockPos fluidPipePos = receiverPos.north(1);
        BlockPos tankPos = receiverPos.north(2);

        double routeDistance = Math.sqrt(senderPos.distSqr(receiverPos));
        helper.assertTrue(routeDistance >= 20.0,
                "drone route is shorter than 20 blocks: " + routeDistance);

        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(itemPipePos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(),
                Map.of(Direction.EAST, PipeConnection.NORMAL, Direction.WEST, PipeConnection.NORMAL)));
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(fluidPipePos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(),
                Map.of(Direction.SOUTH, PipeConnection.NORMAL, Direction.NORTH, PipeConnection.NORMAL)));
        level.setBlockAndUpdate(tankPos, ModBlocks.CAST_IRON_TANK.get().defaultBlockState());

        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        if (!(level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest)
                || !(level.getBlockEntity(tankPos) instanceof CastIronTankBlockEntity tank)
                || !(level.getBlockEntity(fluidPipePos) instanceof FluidPipeBlockEntity fluidPipe)) {
            helper.fail("receiver sinks (chest/tank/fluid pipe) did not create block entities");
            return;
        }

        linkWithRouteCard(helper, receiverPos, senderPos);
        helper.assertTrue(receiverPos.equals(sender.getTargetPos()),
                "route card did not link the sender to the receiver: " + sender.getTargetPos());
        helper.assertTrue(receiver.getTargetPos() == null,
                "receiver should stay unlinked, target=" + receiver.getTargetPos());

        loadCargo(sender);

        helper.succeedWhen(() -> {
            int chestIron = countItem(chest, Items.IRON_INGOT);
            int tankWater = tank.getFluidAmountMb();
            int pipeWater = fluidPipe.getFluidAmount();
            int receiverWater = receiver.getCargoFluidAmount();
            int totalWater = tankWater + pipeWater + receiverWater;
            boolean noDroneEntity = level.getEntitiesOfClass(SteamDroneEntity.class,
                    new AABB(senderPos).inflate(64.0)).isEmpty();
            boolean arrived = chestIron == CARGO_IRON_COUNT
                    && tankWater + pipeWater == CARGO_WATER_MB
                    && totalWater == CARGO_WATER_MB
                    && tank.getCombinedFluid().getFluid() == Fluids.WATER
                    && countItem(receiver, Items.IRON_INGOT) == 0
                    && receiver.getIncomingTransfers().isEmpty()
                    && sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED
                    && noDroneEntity;
            helper.assertTrue(arrived, "drone cargo did not arrive in full: chestIron=" + chestIron
                    + ", tankWater=" + tankWater + ", pipeWater=" + pipeWater
                    + ", receiverWater=" + receiverWater + ", state=" + sender.getFlightState()
                    + ", noDroneEntity=" + noDroneEntity);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void droneRouteCardRejectsTooCloseLink(GameTestHelper helper) {
        BlockPos savedPos = new BlockPos(2, 2, 2);
        BlockPos linkPos = new BlockPos(6, 2, 2);
        helper.setBlock(savedPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        helper.setBlock(linkPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        BlockPos savedAbs = helper.absolutePos(savedPos);
        BlockPos linkAbs = helper.absolutePos(linkPos);

        ServerLevel level = helper.getLevel();
        Player player = FakePlayerFactory.getMinecraft(level);
        ItemStack card = new ItemStack(ModItems.DRONE_ROUTE_CARD.get());
        if (!(card.getItem() instanceof DroneRouteCardItem routeCard)) {
            helper.fail("drone_route_card is not a DroneRouteCardItem");
            return;
        }
        useRouteCardOn(level, player, routeCard, card, savedAbs, false);
        helper.assertTrue(savedAbs.equals(DroneRouteCardItem.getSavedPos(card)),
                "route card did not save the first port position");
        useRouteCardOn(level, player, routeCard, card, linkAbs, true);

        SteamDronePortBlockEntity port = helper.getBlockEntity(linkPos);
        helper.assertTrue(port.getTargetPos() == null,
                "too-close link was accepted as target " + port.getTargetPos());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void droneReturnsCargoWhenTargetDestroyed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 56);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos targetPos = base.offset(15, 0, 15);

        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(targetPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(targetPos) instanceof SteamDronePortBlockEntity)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }

        linkWithRouteCard(helper, targetPos, senderPos);
        helper.assertTrue(targetPos.equals(sender.getTargetPos()),
                "route card did not link the sender to the target: " + sender.getTargetPos());
        loadCargo(sender);

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(sender.hasActiveDrone(),
                    "sender did not launch the drone before the target was destroyed");
            // Clear the route so the returned cargo stays in the origin port.
            sender.setTargetPos(null);
            level.setBlockAndUpdate(targetPos, Blocks.AIR.defaultBlockState());
            helper.assertTrue(level.getBlockEntity(targetPos) == null,
                    "target port block entity still exists after destruction");
        });

        helper.succeedWhen(() -> {
            int iron = countItem(sender, Items.IRON_INGOT);
            MoltaFluidStack fluid = sender.getCargoFluidTank().getFluid();
            boolean returned = sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED
                    && iron == CARGO_IRON_COUNT
                    && fluid.getFluid() == Fluids.WATER
                    && fluid.getAmount() == CARGO_WATER_MB;
            helper.assertTrue(returned, "drone lost cargo on destroyed target: iron=" + iron
                    + ", fluid=" + fluid.getAmount() + "/" + fluid.getFluid()
                    + ", state=" + sender.getFlightState());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void emptyFluidDroneSavesAndLoadsWithoutError(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SteamDroneEntity drone = ModEntities.STEAM_DRONE.get().create(level);
        helper.assertTrue(drone != null, "failed to create steam drone");
        if (drone == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        drone.saveWithoutId(tag);
        helper.assertTrue(tag.contains("CargoFluid"), "drone NBT is missing CargoFluid");
        SteamDroneEntity loaded = ModEntities.STEAM_DRONE.get().create(level);
        helper.assertTrue(loaded != null, "failed to create a second steam drone");
        if (loaded == null) {
            return;
        }
        loaded.load(tag);
        helper.assertTrue(loaded.getCargoFluid().isEmpty(), "empty cargo fluid did not survive the round trip");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void routeCardOnPortBypassesGuiAndSavesPosition(GameTestHelper helper) {
        BlockPos portRel = new BlockPos(2, 2, 2);
        helper.setBlock(portRel, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        BlockPos abs = helper.absolutePos(portRel);
        ServerLevel level = helper.getLevel();
        Player player = FakePlayerFactory.getMinecraft(level);
        ItemStack card = new ItemStack(ModItems.DRONE_ROUTE_CARD.get());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        BlockState state = level.getBlockState(abs);

        ItemInteractionResult result = state.useItemOn(card, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(result == ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION,
                "route card was not routed past the port GUI: " + result);
        if (card.getItem() instanceof DroneRouteCardItem routeCard) {
            routeCard.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, card, hit));
        }
        helper.assertTrue(abs.equals(DroneRouteCardItem.getSavedPos(card)),
                "route card did not save the port position after useItemOn: "
                        + DroneRouteCardItem.getSavedPos(card));
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void dronePortPlacesTwoByTwoFootprintAndExportsThroughPartCells(GameTestHelper helper) {
        BlockPos portPos = new BlockPos(2, 2, 2);
        BlockState portState = ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState()
                .setValue(SteamDronePortBlock.FACING, Direction.NORTH);
        helper.setBlock(portPos, portState);
        BlockPos absPort = helper.absolutePos(portPos);
        ModBlocks.STEAM_DRONE_PORT.get().setPlacedBy(helper.getLevel(), absPort,
                helper.getBlockState(portPos), null, ItemStack.EMPTY);

        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), portPos.offset(1, 0, 0));
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), portPos.offset(0, 0, 1));
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), portPos.offset(1, 0, 1));
        helper.assertBlockNotPresent(ModBlocks.MACHINE_PART.get(), portPos.above());

        // Both pipes touch footprint part cells, not the controller cell.
        BlockPos itemPipePos = new BlockPos(4, 2, 2);
        BlockPos chestPos = new BlockPos(5, 2, 2);
        helper.setBlock(itemPipePos, pipeState(ModBlocks.CAST_IRON_ITEM_PIPE.get(), Map.of(
                Direction.WEST, PipeConnection.NORMAL,
                Direction.EAST, PipeConnection.NORMAL)));
        helper.setBlock(chestPos, Blocks.CHEST);

        BlockPos fluidPipePos = new BlockPos(2, 2, 4);
        BlockPos tankPos = new BlockPos(2, 2, 5);
        helper.setBlock(fluidPipePos, pipeState(ModBlocks.CAST_IRON_FLUID_PIPE.get(), Map.of(
                Direction.NORTH, PipeConnection.NORMAL,
                Direction.SOUTH, PipeConnection.NORMAL)));
        helper.setBlock(tankPos, ModBlocks.CAST_IRON_TANK.get());

        SteamDronePortBlockEntity port = helper.getBlockEntity(portPos);
        port.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 4));
        port.getCargoFluidTank().fill(new MoltaFluidStack(Fluids.WATER, 500), MoltaFluidHandler.FluidAction.EXECUTE);

        helper.succeedWhen(() -> {
            helper.assertBlockEntityData(chestPos,
                    (ChestBlockEntity chest) -> countItem(chest, Items.IRON_INGOT) == 4,
                    () -> "drone port did not export items through a footprint part cell");
            helper.assertBlockEntityData(tankPos,
                    (CastIronTankBlockEntity tank) -> tank.getCombinedFluid().getFluid() == Fluids.WATER
                            && tank.getFluidAmountMb() == 500,
                    () -> "drone port did not export fluid through a footprint part cell");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 500)
    public static void dronePortCyclesFlightStatesWithoutSpawningEntity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 88);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(9, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        loadCargo(sender);
        boolean[] seenPacking = new boolean[SteamDronePortBlockEntity.DroneFlightState.values().length];
        helper.succeedWhen(() -> {
            SteamDronePortBlockEntity.DroneFlightState state = sender.getFlightState();
            seenPacking[state.ordinal()] = true;
            boolean noDroneEntity = level.getEntitiesOfClass(SteamDroneEntity.class,
                    new AABB(senderPos).inflate(64.0)).isEmpty();
            helper.assertTrue(noDroneEntity, "drone port spawned a SteamDroneEntity");
            boolean cycled = state == SteamDronePortBlockEntity.DroneFlightState.PARKED
                    && seenPacking[SteamDronePortBlockEntity.DroneFlightState.TAKING_OFF.ordinal()]
                    && seenPacking[SteamDronePortBlockEntity.DroneFlightState.AWAY.ordinal()]
                    && seenPacking[SteamDronePortBlockEntity.DroneFlightState.LANDING.ordinal()];
            helper.assertTrue(cycled, "flight state cycle incomplete: state=" + state
                    + ", seen=" + java.util.Arrays.toString(seenPacking));
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 700)
    public static void receiverHoldsOverdueTransferWhenFullAndDeliversWhenSpaceOpens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 104);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(9, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        loadCargo(sender);

        helper.runAfterDelay(70, () -> {
            // Fill the receiver after launch so the in-flight transfer cannot fit on arrival.
            for (int slot = 0; slot < SteamDronePortBlockEntity.INVENTORY_SLOTS; slot++) {
                receiver.getInventory().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            receiver.getCargoFluidTank().fill(new MoltaFluidStack(Fluids.WATER, SteamDronePortBlockEntity.CARGO_CAPACITY_MB),
                    MoltaFluidHandler.FluidAction.EXECUTE);
        });

        helper.runAfterDelay(260, () -> {
            helper.assertValueEqual(1, receiver.getIncomingTransfers().size(),
                    "full receiver must hold the overdue transfer instead of losing it");
            SteamDronePortBlockEntity.IncomingTransfer held = receiver.getIncomingTransfers().get(0);
            int heldIron = 0;
            for (ItemStack stack : held.getItems()) {
                if (stack.is(Items.IRON_INGOT)) {
                    heldIron += stack.getCount();
                }
            }
            helper.assertValueEqual(CARGO_IRON_COUNT, heldIron, "held transfer lost items");
            helper.assertValueEqual(CARGO_WATER_MB, held.getFluid().getAmount(), "held transfer lost fluid");
            helper.assertTrue(held.getFluid().getFluid() == Fluids.WATER, "held transfer fluid type changed");
            helper.assertTrue(countItem(receiver, Items.IRON_INGOT) == 0,
                    "full receiver took items before space opened");
            // Open space: the held transfer must be inserted on subsequent ticks.
            for (int slot = 0; slot < SteamDronePortBlockEntity.INVENTORY_SLOTS; slot++) {
                receiver.getInventory().setStackInSlot(slot, ItemStack.EMPTY);
            }
            receiver.getCargoFluidTank().drain(SteamDronePortBlockEntity.CARGO_CAPACITY_MB,
                    MoltaFluidHandler.FluidAction.EXECUTE);
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(receiver.getIncomingTransfers().isEmpty(),
                    "held transfer was not consumed after space opened");
            helper.assertTrue(countItem(receiver, Items.IRON_INGOT) == CARGO_IRON_COUNT,
                    "held iron was not delivered: " + countItem(receiver, Items.IRON_INGOT));
            MoltaFluidStack fluid = receiver.getCargoFluidTank().getFluid();
            helper.assertTrue(fluid.getFluid() == Fluids.WATER && fluid.getAmount() == CARGO_WATER_MB,
                    "held fluid was not delivered: " + fluid.getAmount() + "/" + fluid.getFluid());
            helper.assertTrue(level.getEntitiesOfClass(SteamDroneEntity.class,
                    new AABB(senderPos).inflate(64.0)).isEmpty(),
                    "drone port spawned a SteamDroneEntity");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void senderDoesNotLaunchIntoFullReceiver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 72);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(9, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        for (int slot = 0; slot < SteamDronePortBlockEntity.INVENTORY_SLOTS; slot++) {
            receiver.getInventory().setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, 64));
        }
        sender.setTargetPos(receiverPos);
        loadCargo(sender);
        int steamBefore = sender.getSteamTank().getFluidAmount();

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "sender left PARKED for a full receiver: " + sender.getFlightState());
            helper.assertTrue(!sender.hasActiveDrone(),
                    "sender launched a drone into a full receiver");
            helper.assertValueEqual(steamBefore, sender.getSteamTank().getFluidAmount(),
                    "sender burned steam on a flight that cannot deliver");
            helper.assertValueEqual(CARGO_IRON_COUNT, countItem(sender, Items.IRON_INGOT),
                    "sender cargo left the port for a full receiver");
            helper.assertValueEqual(CARGO_WATER_MB, sender.getCargoFluidAmount(),
                    "sender fluid left the port for a full receiver");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void senderRefusesLaunchWhenReceiverOnlyHasOtherItemPartialSlot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 120);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(9, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        // Fill 8 slots with 64 cobblestone and slot 8 with 63 cobblestone: 1 space remains,
        // but a diamond cannot fit anywhere!
        for (int slot = 0; slot < SteamDronePortBlockEntity.INVENTORY_SLOTS - 1; slot++) {
            receiver.getInventory().setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        receiver.getInventory().setStackInSlot(SteamDronePortBlockEntity.INVENTORY_SLOTS - 1,
                new ItemStack(Items.COBBLESTONE, 63));

        sender.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), SENDER_STEAM_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        sender.getInventory().setStackInSlot(0, new ItemStack(Items.DIAMOND, 1));
        sender.setTargetPos(receiverPos);

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "sender launched despite receiver lacking space for diamond: " + sender.getFlightState());
            helper.assertTrue(receiver.getIncomingTransfers().isEmpty(),
                    "undeliverable diamond transfer accumulated in receiver incomingTransfers");
            helper.assertValueEqual(1, countItem(sender, Items.DIAMOND),
                    "sender consumed diamond for undeliverable cargo");
            helper.assertValueEqual(SENDER_STEAM_MB, sender.getSteamTank().getFluidAmount(),
                    "sender burned steam on undeliverable cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void dronePortUsesShortRangeDirectFlightWhenWithinThreshold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 136);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(11, 0, 0);
        double distance = Math.sqrt(senderPos.distSqr(receiverPos));
        helper.assertTrue(distance <= SteamDronePortBlockEntity.SHORT_RANGE_MAX_DISTANCE,
                "test route should sit inside the short-range threshold: " + distance);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        loadCargo(sender);
        boolean[] sawShortRangeFlight = new boolean[1];
        boolean[] sawReceiverPadReserved = new boolean[1];
        helper.succeedWhen(() -> {
            SteamDronePortBlockEntity.DroneFlightState state = sender.getFlightState();
            if (state != SteamDronePortBlockEntity.DroneFlightState.PARKED && sender.isShortRangeFlight()) {
                sawShortRangeFlight[0] = true;
                helper.assertValueEqual(SteamDronePortBlockEntity.computeShortRangeLegTicks(distance),
                        sender.getShortRangeLegTicks(), "short-range leg tick count mismatch");
                if (receiver.isShortRangePadReserved(level.getGameTime())) {
                    sawReceiverPadReserved[0] = true;
                }
            }
            boolean delivered = countItem(receiver, Items.IRON_INGOT) == CARGO_IRON_COUNT
                    && receiver.getCargoFluidAmount() == CARGO_WATER_MB;
            boolean done = sawShortRangeFlight[0]
                    && sawReceiverPadReserved[0]
                    && state == SteamDronePortBlockEntity.DroneFlightState.PARKED
                    && delivered
                    && receiver.getIncomingTransfers().isEmpty()
                    && !sender.isShortRangeFlight();
            helper.assertTrue(done, "short-range flight did not deliver and park in time: state=" + state
                    + ", shortRange=" + sender.isShortRangeFlight()
                    + ", sawShortRange=" + sawShortRangeFlight[0]
                    + ", sawReceiverReserved=" + sawReceiverPadReserved[0]
                    + ", iron=" + countItem(receiver, Items.IRON_INGOT)
                    + ", water=" + receiver.getCargoFluidAmount()
                    + ", transfers=" + receiver.getIncomingTransfers().size());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void dronePortUsesHighAltitudeFlightWhenFarApart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 152);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(45, 0, 0);
        double distance = Math.sqrt(senderPos.distSqr(receiverPos));
        helper.assertTrue(distance > SteamDronePortBlockEntity.SHORT_RANGE_MAX_DISTANCE,
                "test route should exceed the short-range threshold: " + distance);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        loadCargo(sender);

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(sender.getFlightState() != SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "far sender did not launch: state=" + sender.getFlightState());
            helper.assertTrue(!sender.isShortRangeFlight(),
                    "far route wrongly used short-range direct flight");
            helper.assertTrue(receiver.getIncomingTransfers().size() == 1
                    && !receiver.getIncomingTransfers().get(0).isShortRange(),
                    "far route transfer was flagged as short-range");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void shortRangeSenderBreakClearsReceiverPadReservationAndDropsCargo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 168);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(11, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        loadCargo(sender);
        boolean[] brokeSender = new boolean[1];
        helper.succeedWhen(() -> {
            if (!brokeSender[0]) {
                helper.assertTrue(sender.isShortRangeFlight()
                                && sender.getFlightState() != SteamDronePortBlockEntity.DroneFlightState.PARKED
                                && receiver.isShortRangePadReserved(level.getGameTime()),
                        "short-range flight did not reserve the receiver pad before break: state="
                                + sender.getFlightState() + ", reserved="
                                + receiver.isShortRangePadReserved(level.getGameTime())
                                + ", transfers=" + receiver.getIncomingTransfers().size());
                brokeSender[0] = true;
                level.setBlockAndUpdate(senderPos, Blocks.AIR.defaultBlockState());
                return;
            }
            helper.assertTrue(!receiver.isShortRangePadReserved(level.getGameTime()),
                    "receiver pad stayed reserved after the short-range sender was broken");
            helper.assertTrue(receiver.getIncomingTransfers().isEmpty(),
                    "receiver kept incoming transfers after the short-range sender was broken: "
                            + receiver.getIncomingTransfers().size());
            int droppedIron = 0;
            int droppedWaterBuckets = 0;
            for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class,
                    new AABB(senderPos).inflate(4.0))) {
                ItemStack stack = drop.getItem();
                if (stack.is(Items.IRON_INGOT)) {
                    droppedIron += stack.getCount();
                } else if (stack.is(Items.WATER_BUCKET)) {
                    droppedWaterBuckets += stack.getCount();
                }
            }
            helper.assertTrue(droppedIron == CARGO_IRON_COUNT
                            && droppedWaterBuckets == CARGO_WATER_MB / 1000,
                    "broken short-range sender did not drop its in-flight cargo: iron=" + droppedIron
                            + ", waterBuckets=" + droppedWaterBuckets);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 20)
    public static void shortRangeWorldDeltaToModelMatchesAllFourFacings(GameTestHelper helper) {
        // GeoBlockRenderer.rotateBlock turns the model with Axis.YP.rotationDegrees(angle):
        // model -> world is x' = cos*x + sin*z, z' = -sin*x + cos*z.
        Map<Direction, Double> geckoRotateYDegrees = Map.of(
                Direction.NORTH, 0.0,
                Direction.EAST, 270.0,
                Direction.SOUTH, 180.0,
                Direction.WEST, 90.0);
        double[][] worldDeltas = {
                {3.5, 0.0}, {0.0, 4.25}, {-6.0, 2.5}, {1.0, -7.0}, {12.0, 12.0}
        };
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            double radians = Math.toRadians(geckoRotateYDegrees.get(facing));
            double cos = Math.cos(radians);
            double sin = Math.sin(radians);
            for (double[] worldDelta : worldDeltas) {
                double[] model = SteamDronePortBlockEntity.worldDeltaToModel(facing, worldDelta[0], worldDelta[1]);
                double forwardX = cos * model[0] + sin * model[1];
                double forwardZ = -sin * model[0] + cos * model[1];
                helper.assertTrue(Math.abs(forwardX - worldDelta[0]) < 1e-9
                                && Math.abs(forwardZ - worldDelta[1]) < 1e-9,
                        "worldDeltaToModel is not the inverse of GeckoLib rotateBlock for " + facing
                                + ": world=(" + worldDelta[0] + ", " + worldDelta[1] + ") model=("
                                + model[0] + ", " + model[1] + ")");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void dronePortBatchesIncomingCargoBeforeLaunching(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 184);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(11, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        sender.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), SENDER_STEAM_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);

        helper.runAfterDelay(2, () ->
                sender.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1)));
        helper.runAfterDelay(22, () -> {
            helper.assertTrue(sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "batch launched too early after a single item: " + sender.getFlightState());
            helper.assertValueEqual(1, countItem(sender, Items.IRON_INGOT),
                    "sender lost the first iron ingot while batching");
            sender.getInventory().setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 1));
        });
        helper.runAfterDelay(45, () -> {
            // More than BATCH_QUIET_TICKS after the first ingot, but the second
            // insertion must extend the wait so the flight has not left yet.
            helper.assertTrue(sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "batch did not extend its wait after a later delivery: " + sender.getFlightState());
            helper.assertTrue(receiver.getIncomingTransfers().isEmpty(),
                    "sender dispatched before the extended wait elapsed");
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(sender.getFlightState() != SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "batch did not launch after the quiet period: " + sender.getFlightState());
            helper.assertValueEqual(1, receiver.getIncomingTransfers().size(),
                    "expected one batched transfer after the quiet period");
            SteamDronePortBlockEntity.IncomingTransfer transfer = receiver.getIncomingTransfers().get(0);
            int iron = 0;
            int gold = 0;
            for (ItemStack stack : transfer.getItems()) {
                if (stack.is(Items.IRON_INGOT)) {
                    iron += stack.getCount();
                } else if (stack.is(Items.GOLD_INGOT)) {
                    gold += stack.getCount();
                }
            }
            helper.assertValueEqual(1, iron, "batched transfer is missing the earlier iron ingot");
            helper.assertValueEqual(1, gold, "batched transfer is missing the later gold ingot");
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(1, countItem(receiver, Items.IRON_INGOT),
                    "batched iron did not arrive");
            helper.assertValueEqual(1, countItem(receiver, Items.GOLD_INGOT),
                    "batched gold did not arrive");
            helper.assertTrue(receiver.getIncomingTransfers().isEmpty(),
                    "batched transfer was not fully consumed");
            helper.assertTrue(sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "sender did not finish the batched flight: " + sender.getFlightState());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 50)
    public static void dronePortLaunchesImmediatelyWhenBatchThresholdReached(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 200);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(11, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        sender.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), SENDER_STEAM_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(2, () -> {
            for (int slot = 0; slot < SteamDronePortBlockEntity.BATCH_MIN_SLOTS; slot++) {
                sender.getInventory().setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, 64));
            }
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(sender.getFlightState() != SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "threshold cargo did not launch without waiting: " + sender.getFlightState());
            helper.assertValueEqual(1, receiver.getIncomingTransfers().size(),
                    "expected one transfer for the threshold batch");
            SteamDronePortBlockEntity.IncomingTransfer transfer = receiver.getIncomingTransfers().get(0);
            int iron = 0;
            for (ItemStack stack : transfer.getItems()) {
                if (stack.is(Items.IRON_INGOT)) {
                    iron += stack.getCount();
                }
            }
            helper.assertValueEqual(SteamDronePortBlockEntity.BATCH_MIN_SLOTS * 64, iron,
                    "threshold batch did not carry every stack in one flight");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void dronePortLaunchesAtMaxWaitWhileCargoKeepsTricklingIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = highChunkOrigin(helper, 216);
        BlockPos senderPos = base.offset(1, 0, 0);
        BlockPos receiverPos = base.offset(11, 0, 0);
        level.setBlockAndUpdate(senderPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        if (!(level.getBlockEntity(senderPos) instanceof SteamDronePortBlockEntity sender)
                || !(level.getBlockEntity(receiverPos) instanceof SteamDronePortBlockEntity receiver)) {
            helper.fail("steam drone ports did not create block entities");
            return;
        }
        sender.setTargetPos(receiverPos);
        sender.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), SENDER_STEAM_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        // One ingot every 10 ticks keeps resetting the quiet window so only max-wait can launch.
        int deliveries = 12;
        for (int i = 0; i < deliveries; i++) {
            helper.runAfterDelay(2 + i * 10, () -> {
                ItemStack current = sender.getInventory().getStackInSlot(0);
                int count = current.isEmpty() ? 0 : current.getCount();
                sender.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, count + 1));
            });
        }
        boolean[] launchedEarly = { false };
        helper.runAfterDelay(100, () -> {
            if (sender.getFlightState() != SteamDronePortBlockEntity.DroneFlightState.PARKED) {
                launchedEarly[0] = true;
            }
        });
        boolean[] launched = { false };
        helper.runAfterDelay(140, () -> {
            launched[0] = sender.getFlightState() != SteamDronePortBlockEntity.DroneFlightState.PARKED;
            helper.assertTrue(!launchedEarly[0],
                    "batch launched before max wait while cargo kept trickling in");
            helper.assertTrue(launched[0],
                    "batch did not launch at max wait while cargo kept trickling in");
            if (!receiver.getIncomingTransfers().isEmpty()) {
                int iron = 0;
                for (ItemStack stack : receiver.getIncomingTransfers().get(0).getItems()) {
                    if (stack.is(Items.IRON_INGOT)) {
                        iron += stack.getCount();
                    }
                }
                helper.assertValueEqual(deliveries, iron,
                        "max-wait batch did not carry every trickled ingot");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(launched[0], "max-wait launch never happened");
            helper.assertValueEqual(deliveries, countItem(receiver, Items.IRON_INGOT),
                    "max-wait batch did not arrive in full");
            helper.assertTrue(receiver.getIncomingTransfers().isEmpty(),
                    "max-wait transfer was not consumed");
            helper.assertTrue(sender.getFlightState() == SteamDronePortBlockEntity.DroneFlightState.PARKED,
                    "sender did not finish the max-wait flight: " + sender.getFlightState());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 40)
    public static void dronePortLoadsLegacyNineSlotInventory(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState());
        SteamDronePortBlockEntity port = helper.getBlockEntity(pos);
        ServerLevel level = helper.getLevel();
        MoltaItemInventory legacy = new MoltaItemInventory(9);
        legacy.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 10));
        legacy.setStackInSlot(8, new ItemStack(Items.GOLD_INGOT, 3));
        CompoundTag tag = new CompoundTag();
        tag.put("Inventory", legacy.serializeNBT(level.registryAccess()));
        port.loadWithComponents(tag, level.registryAccess());

        helper.assertValueEqual(SteamDronePortBlockEntity.INVENTORY_SLOTS, port.getInventory().getSlots(),
                "legacy 9-slot drone port NBT must resize to 18 slots");
        helper.assertTrue(port.getInventory().getStackInSlot(0).is(Items.IRON_INGOT)
                        && port.getInventory().getStackInSlot(0).getCount() == 10,
                "legacy slot 0 contents lost during drone port migration");
        helper.assertTrue(port.getInventory().getStackInSlot(8).is(Items.GOLD_INGOT)
                        && port.getInventory().getStackInSlot(8).getCount() == 3,
                "legacy slot 8 contents lost during drone port migration");
        helper.assertTrue(port.getInventory().getStackInSlot(17).isEmpty(),
                "new slot 17 must be accessible and empty after legacy load");
        helper.succeed();
    }
}
