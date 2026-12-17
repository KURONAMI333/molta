package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaStokerAutomatonGameTests {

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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void stokerAutomatonFeedsBoilerFromChest(GameTestHelper helper) {
        layFloor(helper, 7);

        BlockPos chestRel = new BlockPos(1, 1, 3);
        helper.setBlock(chestRel, Blocks.CHEST);
        BlockPos chestAbs = helper.absolutePos(chestRel);
        var chestBe = helper.getLevel().getBlockEntity(chestAbs);
        helper.assertTrue(chestBe instanceof ChestBlockEntity, "chest block entity missing: " + chestBe);
        ((ChestBlockEntity) chestBe).setItem(0, new ItemStack(Items.COAL, 8));

        BlockPos boilerRel = new BlockPos(5, 1, 3);
        helper.setBlock(boilerRel, ModBlocks.STEAM_BOILER.get());
        BlockPos boilerAbs = helper.absolutePos(boilerRel);
        var boilerBe = helper.getLevel().getBlockEntity(boilerAbs);
        helper.assertTrue(boilerBe instanceof SteamBoilerBlockEntity, "boiler block entity missing: " + boilerBe);
        SteamBoilerBlockEntity boiler = (SteamBoilerBlockEntity) boilerBe;
        helper.assertTrue(boiler.getInventory().getStackInSlot(0).isEmpty(), "boiler slot 0 must start empty");

        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(3, 1, 3));
        automaton.setAttachment(SteamAutomatonEntity.Attachment.STOKER);
        helper.assertTrue(automaton.hasStokerShovel(), "stoker shovel attachment not fitted");
        automaton.refreshNearbyCache();
        helper.assertTrue(!automaton.getCachedFuelSourcePositions().isEmpty(),
                "fuel source cache is empty: " + automaton.getCachedFuelSourcePositions());
        helper.assertTrue(!automaton.getCachedBoilerPositions().isEmpty(),
                "boiler cache is empty: " + automaton.getCachedBoilerPositions());

        helper.runAfterDelay(200, () -> {
            int fed = boiler.getInventory().getStackInSlot(0).getCount();
            helper.assertTrue(fed > 0, "stoker did not feed the boiler after 200t: slot0=" + fed
                    + " carried=" + automaton.getCarriedStack() + " steam=" + automaton.getSteamMb());
            helper.runAfterDelay(200, () -> {
                int later = boiler.getInventory().getStackInSlot(0).getCount();
                helper.assertTrue(later >= fed, "boiler fuel decreased: " + fed + " -> " + later);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void lowSteamAutomatonsRefillViaReservationLock(GameTestHelper helper) {
        layFloor(helper, 7);

        BlockPos standRel = new BlockPos(3, 1, 3);
        helper.setBlock(standRel, ModBlocks.STEAM_CHARGING_STAND.get());
        BlockPos standAbs = helper.absolutePos(standRel);
        var standBe = helper.getLevel().getBlockEntity(standAbs);
        helper.assertTrue(standBe instanceof SteamChargingStandBlockEntity,
                "charging stand block entity missing: " + standBe);
        SteamChargingStandBlockEntity stand = (SteamChargingStandBlockEntity) standBe;
        int filled = stand.getSteamTank().fill(
                new FluidStack(ModFluids.STEAM.get(), 4_000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 4_000, "stand fill failed: " + filled);

        SteamAutomatonEntity first = spawnAutomaton(helper, new BlockPos(1, 1, 3));
        SteamAutomatonEntity second = spawnAutomaton(helper, new BlockPos(5, 1, 3));
        first.setSteamMb(400);
        second.setSteamMb(400);

        // Reservation lock: only one holder at a time until released or expired.
        long now = helper.getLevel().getGameTime();
        UUID firstId = first.getUUID();
        UUID secondId = second.getUUID();
        helper.assertTrue(stand.tryReserve(firstId, now), "first automaton could not reserve the stand");
        helper.assertTrue(!stand.tryReserve(secondId, now), "second automaton reserved over a live lock");
        helper.assertTrue(stand.isReservedByOther(secondId, now), "live lock not reported to the other automaton");
        helper.assertTrue(!stand.isReservedByOther(firstId, now), "holder reported as other");
        helper.assertTrue(stand.tryReserve(secondId, now + SteamChargingStandBlockEntity.RESERVATION_TTL_TICKS + 1),
                "expired lock could not be taken over");
        stand.releaseReservation(secondId);
        helper.assertTrue(stand.getReservedAutomatonUuid() == null, "reservation was not released");

        first.refreshNearbyCache();
        second.refreshNearbyCache();
        helper.assertTrue(!second.getCachedChargingStandPositions().isEmpty(),
                "charging stand cache is empty: " + second.getCachedChargingStandPositions());

        helper.runAfterDelay(300, () -> {
            helper.assertTrue(first.getSteamMb() > 800,
                    "first automaton did not refill past the low threshold: " + first.getSteamMb());
            helper.assertTrue(second.getSteamMb() > 800,
                    "second automaton did not refill past the low threshold: " + second.getSteamMb());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void dormantAutomatonWakesAndPersistsOwnershipAndLoad(GameTestHelper helper) {
        layFloor(helper, 5);

        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(2, 1, 2));
        automaton.setDormant(true);
        automaton.setSteamMb(0);
        automaton.setHealth(30.0F);
        helper.assertTrue(automaton.isDormant(), "automaton is not dormant at zero steam");
        helper.assertTrue(automaton.getOwnerUuid() == null, "automaton must start unowned");
        helper.assertTrue(!automaton.isPlayerCreated(), "automaton must not start player-created");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 2));
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!automaton.isDormant(), "coal did not wake the dormant automaton");
        helper.assertTrue(automaton.getSteamMb() == 1_600,
                "coal wake steam mismatch: " + automaton.getSteamMb());
        helper.assertTrue(player.getUUID().equals(automaton.getOwnerUuid()),
                "coal wake did not claim ownership: " + automaton.getOwnerUuid());
        helper.assertTrue(automaton.isPlayerCreated(), "coal wake did not mark player-created");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                "coal was not consumed on wake: " + player.getItemInHand(InteractionHand.MAIN_HAND).getCount());

        // Hammer wake path on a second unowned dormant automaton.
        SteamAutomatonEntity second = spawnAutomaton(helper, new BlockPos(4, 1, 2));
        second.setDormant(true);
        second.setSteamMb(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        second.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!second.isDormant(), "hammer did not wake the dormant automaton");
        helper.assertTrue(second.getSteamMb() == 800,
                "hammer emergency steam mismatch: " + second.getSteamMb());
        helper.assertTrue(player.getUUID().equals(second.getOwnerUuid()),
                "hammer wake did not claim ownership");

        // NBT round-trip: owner, steam, attachment and carried load survive.
        automaton.setCarriedStack(new ItemStack(Items.COAL, 5));
        automaton.setAttachment(SteamAutomatonEntity.Attachment.STOKER);
        automaton.setSteamMb(1_234);
        CompoundTag tag = new CompoundTag();
        automaton.addAdditionalSaveData(tag);

        SteamAutomatonEntity restored = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(restored != null, "failed to create restored automaton");
        restored.readAdditionalSaveData(tag);
        helper.assertTrue(player.getUUID().equals(restored.getOwnerUuid()),
                "ownerUuid did not round-trip: " + restored.getOwnerUuid());
        helper.assertTrue(restored.getSteamMb() == 1_234, "steamMb did not round-trip: " + restored.getSteamMb());
        helper.assertTrue(!restored.isDormant(), "restored automaton must not be dormant");
        helper.assertTrue(restored.getAttachment() == SteamAutomatonEntity.Attachment.STOKER,
                "attachment did not round-trip: " + restored.getAttachment());
        helper.assertTrue(restored.getCarriedStack().is(Items.COAL) && restored.getCarriedStack().getCount() == 5,
                "carriedStack did not round-trip: " + restored.getCarriedStack());

        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void outpostSpawnsRunningLavaFallsAndDormantAutomaton(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(1, 60, 1));
        DwarvenSteamOutpostPiece piece = new DwarvenSteamOutpostPiece(
                helper.getLevel().getStructureManager(), origin, Rotation.NONE);
        var box = piece.getBoundingBox();
        piece.postProcess(helper.getLevel(), null, null, RandomSource.create(),
                box, new ChunkPos(origin), origin);

        boolean foundSpout = false;
        boolean foundLitLavaTrough = false;
        boolean foundFullLavaTank = false;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    BlockPos abs = new BlockPos(x, y, z);
                    var state = helper.getLevel().getBlockState(abs);
                    if (state.getBlock() == ModBlocks.MOLTEN_SPOUT.get()) {
                        foundSpout = true;
                    } else if (state.getBlock() == ModBlocks.MOLTEN_TROUGH.get()
                            && state.getValue(MoltenTroughBlock.FLUID_VISUAL) == MoltenTroughBlock.FluidVisual.LAVA
                            && state.getValue(MoltenTroughBlock.LIT)) {
                        foundLitLavaTrough = true;
                    }
                    if (helper.getLevel().getBlockEntity(abs) instanceof CastIronTankBlockEntity tank) {
                        var fluid = tank.getCombinedFluid();
                        if (fluid.getFluid() == Fluids.LAVA.getSource() && fluid.getAmount() == 4_000) {
                            foundFullLavaTank = true;
                        }
                    }
                }
            }
        }
        helper.assertTrue(foundSpout, "outpost lava-falls spout was not built");
        helper.assertTrue(foundLitLavaTrough, "outpost lit lava trough was not built");
        helper.assertTrue(foundFullLavaTank, "outpost upper tank with 4000mB lava was not built");

        var automatons = helper.getLevel().getEntitiesOfClass(SteamAutomatonEntity.class,
                new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1));
        helper.assertTrue(!automatons.isEmpty(), "outpost automaton was not spawned");
        helper.assertTrue(automatons.stream().anyMatch(a -> a.isDormant() && a.getSteamMb() == 0),
                "outpost automaton is not dormant at zero steam: " + automatons.stream()
                        .map(a -> a.isDormant() + "/" + a.getSteamMb()).toList());

        // The closed return loop on the falls' back wall must be built in
        // full: extract at the lower trough, riser, then feed to the tank.
        BlockPos[] returnLocals = {
                new BlockPos(10, 2, 3), new BlockPos(11, 2, 3), new BlockPos(11, 3, 3),
                new BlockPos(11, 4, 3), new BlockPos(11, 5, 3), new BlockPos(10, 5, 3),
                new BlockPos(9, 5, 3), new BlockPos(8, 5, 3),
        };
        for (BlockPos local : returnLocals) {
            BlockPos abs = origin.offset(local);
            var state = helper.getLevel().getBlockState(abs);
            helper.assertTrue(state.getBlock() == ModBlocks.CINDER_GOLD_FLUID_PIPE.get(),
                    "lava-falls return pipe missing at local " + local + ": " + state.getBlock());
            helper.assertTrue(helper.getLevel().getBlockEntity(abs) instanceof FluidPipeBlockEntity,
                    "lava-falls return pipe has no pipe block entity at local " + local);
        }

        // After 120 ticks the falls must still be circulating: the seeded
        // lava is conserved across tank, troughs, spout buffer and the
        // return-line pool, and the lower trough is not backed up full
        // (a stalled falls fills it to its 576 mB capacity and stops).
        helper.runAfterDelay(120, () -> {
            ServerLevel serverLevel = (ServerLevel) helper.getLevel();
            BlockPos tankAbs = origin.offset(new BlockPos(8, 5, 4));
            BlockPos upperAbs = origin.offset(new BlockPos(9, 5, 4));
            BlockPos spoutAbs = origin.offset(new BlockPos(10, 5, 4));
            BlockPos lowerAbs = origin.offset(new BlockPos(10, 2, 4));
            BlockPos extractAbs = origin.offset(new BlockPos(10, 2, 3));

            long tankLava = 0;
            if (helper.getLevel().getBlockEntity(tankAbs) instanceof CastIronTankBlockEntity tank) {
                var fluid = tank.getCombinedFluid();
                if (fluid.getFluid() == Fluids.LAVA.getSource()) {
                    tankLava = fluid.getAmount();
                }
            }
            long upperLava = lavaIn(helper, upperAbs);
            long lowerLava = lavaIn(helper, lowerAbs);
            int spoutBuffer = 0;
            boolean spoutPouring = false;
            if (helper.getLevel().getBlockEntity(spoutAbs) instanceof MoltenSpoutBlockEntity spout) {
                var fluid = spout.getTank().getFluidInTank(0);
                if (fluid.getFluid() == Fluids.LAVA.getSource()) {
                    spoutBuffer = fluid.getAmount();
                }
                spoutPouring = spout.isPouring();
            }
            SteamSegment returnSegment = SteamNetworkManager.get(serverLevel)
                    .getSegment(serverLevel, extractAbs);
            helper.assertTrue(returnSegment != null, "return line has no pool segment after 120t");
            helper.assertValueEqual(returnSegment.ratedVolumeMb(), 8000L,
                    "return line rated volume (8 pipes in one pool)");
            long total = tankLava + upperLava + lowerLava + spoutBuffer + returnSegment.amountMb();
            helper.assertValueEqual(total, 4632L,
                    "lava total after 120t: tank=" + tankLava + " upper=" + upperLava
                            + " lower=" + lowerLava + " spout=" + spoutBuffer
                            + " returnPool=" + returnSegment.amountMb());
            helper.assertTrue(spoutPouring || spoutBuffer > 0,
                    "spout stalled after 120t: pouring=" + spoutPouring + " buffer=" + spoutBuffer
                            + " lower=" + lowerLava);
            helper.assertTrue(lowerLava < 576,
                    "lower trough backed up full, return loop not draining: lower=" + lowerLava);
            helper.succeed();
        });
    }

    private static long lavaIn(GameTestHelper helper, BlockPos abs) {
        if (helper.getLevel().getBlockEntity(abs) instanceof MoltenTroughBlockEntity trough) {
            var fluid = trough.getTank().getFluidInTank(0);
            if (fluid.getFluid() == Fluids.LAVA.getSource()) {
                return fluid.getAmount();
            }
        }
        return 0;
    }
}
