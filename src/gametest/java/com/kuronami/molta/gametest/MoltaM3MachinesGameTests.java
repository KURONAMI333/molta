package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SubterraneanBoreLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaM3MachinesGameTests {

    private static void placeBore(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.SUBTERRANEAN_BORE.get().defaultBlockState()
                .setValue(SubterraneanBoreBlock.FACING, facing));
        for (Vec3i offset : SubterraneanBoreBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void subterraneanBoreExtractsRawOresOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        bore.getInventory().setStackInSlot(SubterraneanBoreBlockEntity.DRILL_SLOT,
                new ItemStack(ModItems.BRONZE_CINDER_DRILL.get()));
        helper.succeedWhen(() -> {
            bore.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertBlockEntityData(pos,
                    (SubterraneanBoreBlockEntity be) -> {
                        for (int slot = 0; slot < 9; slot++) {
                            ItemStack stack = be.getInventory().getStackInSlot(slot);
                            if (stack.isEmpty()) {
                                continue;
                            }
                            if (stack.getItem().getDescriptionId().contains("ingot")) {
                                return false;
                            }
                            return true;
                        }
                        return false;
                    },
                    () -> "subterranean bore produced no raw output");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void boreRefusesOrdinarySteam(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        bore.getInventory().setStackInSlot(SubterraneanBoreBlockEntity.DRILL_SLOT,
                new ItemStack(ModItems.BRONZE_CINDER_DRILL.get()));
        int accepted = bore.getSteamTank().fill(new MoltaFluidStack(ModFluids.STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(0, accepted, "the bore accepted ordinary steam");
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(0, bore.getProgress(), "the bore progressed on ordinary steam");
            for (int slot = 0; slot < 9; slot++) {
                helper.assertTrue(bore.getInventory().getStackInSlot(slot).isEmpty(),
                        "the bore extracted ore on ordinary steam");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void boreRefusesPartialMultiDropIntoOneFreeSlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        bore.getInventory().setStackInSlot(SubterraneanBoreBlockEntity.DRILL_SLOT,
                new ItemStack(ModItems.MOLTANIUM_DRILL.get()));
        BlockPos abs = helper.absolutePos(pos);
        long seed = SubterraneanBoreLogic.positionSeed(helper.getLevel().getSeed(),
                abs.getX(), abs.getY(), abs.getZ());
        long cycle = -1;
        int expectedDrops = 0;
        boolean onBedrock = bore.isBedrockBand();
        for (long candidate = 0; candidate < 500; candidate++) {
            List<String> ids = SubterraneanBoreLogic.outputsForCycle(OreWorldgenScanner.weights(),
                    SubterraneanBoreLogic.DrillTier.MOLTANIUM, onBedrock, seed, candidate);
            if (new HashSet<>(ids).size() >= 2) {
                cycle = candidate;
                expectedDrops = ids.size();
                break;
            }
        }
        helper.assertTrue(cycle >= 0, "no cycle with two distinct drops found");

        // One free output slot, the rest full: two distinct drops cannot fit together.
        for (int slot : SubterraneanBoreBlockEntity.OUTPUT_SLOTS) {
            if (slot != 0) {
                bore.getInventory().setStackInSlot(slot, new ItemStack(Items.STONE, 64));
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("Progress", 9);
        tag.putInt("EffectiveTicks", 10);
        tag.putBoolean("Initialized", true);
        tag.putLong("Seed", seed);
        tag.putLong("Cycle", cycle);
        bore.loadWithComponents(tag, helper.getLevel().registryAccess());
        bore.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                MoltaFluidHandler.FluidAction.EXECUTE);

        int drops = expectedDrops;
        long found = cycle;
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(bore.getInventory().getStackInSlot(0).isEmpty(),
                    "a partial drop was inserted into the only free slot");
            helper.assertValueEqual(found, bore.getCycle(), "cycle advanced despite a refused drop set");
            bore.getInventory().setStackInSlot(7, ItemStack.EMPTY);
            bore.getInventory().setStackInSlot(8, ItemStack.EMPTY);
            helper.succeedWhen(() -> {
                int inserted = 0;
                for (int slot : SubterraneanBoreBlockEntity.OUTPUT_SLOTS) {
                    ItemStack stack = bore.getInventory().getStackInSlot(slot);
                    if (!stack.isEmpty() && !stack.is(Items.STONE)) {
                        inserted += stack.getCount();
                    }
                }
                helper.assertTrue(inserted >= drops, "drops were lost after space was freed: " + inserted);
                helper.assertTrue(bore.getCycle() > found, "cycle did not advance after a full insert");
            });
        });
    }
}
