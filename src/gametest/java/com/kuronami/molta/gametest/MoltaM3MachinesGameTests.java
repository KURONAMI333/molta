package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SubterraneanBoreLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamDynamoBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.blockentity.CastIronVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDynamoBlockEntity;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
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

    private static void placeDynamo(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.STEAM_DYNAMO.get().defaultBlockState()
                .setValue(SteamDynamoBlock.FACING, facing));
        for (Vec3i offset : SteamDynamoBlock.FOOTPRINT.worldOffsets(facing)) {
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
            bore.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    IFluidHandler.FluidAction.EXECUTE);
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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void castIronVaultMerges2x2x2AndPreservesItems(GameTestHelper helper) {
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                for (int dz = 0; dz < 2; dz++) {
                    helper.setBlock(new BlockPos(1 + dx, 1 + dy, 1 + dz),
                            ModBlocks.CAST_IRON_VAULT.get());
                }
            }
        }
        helper.runAfterDelay(10, () -> {
            CastIronVaultBlockEntity controller = helper.getBlockEntity(new BlockPos(1, 1, 1));
            helper.assertTrue(controller.isController(), "min corner is not the vault controller");
            helper.assertTrue(controller.getWidth() == 2 && controller.getHeight() == 2,
                    "merged vault is not 2x2: " + controller.getWidth() + "x" + controller.getHeight());
            helper.assertTrue(controller.getTotalSlots() == 160,
                    "merged vault capacity is not 160: " + controller.getTotalSlots());
            ItemStack remainder = controller.getItemHandler().insertItem(0,
                    new ItemStack(Items.IRON_INGOT, 5), false);
            helper.assertTrue(remainder.isEmpty(), "vault insert left remainder: " + remainder);
            helper.assertTrue(controller.getUsedSlots() >= 1,
                    "vault used slots not updated: " + controller.getUsedSlots());
            boolean found = false;
            for (int slot = 0; slot < controller.getItemHandler().getSlots(); slot++) {
                if (controller.getItemHandler().getStackInSlot(slot).is(Items.IRON_INGOT)) {
                    found = true;
                    break;
                }
            }
            helper.assertTrue(found, "inserted iron not found in vault");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void vaultBreakNonControllerPreservesControllerItems(GameTestHelper helper) {
        BlockPos[] positions = {
                new BlockPos(1, 1, 1), new BlockPos(2, 1, 1),
                new BlockPos(1, 1, 2), new BlockPos(2, 1, 2)
        };
        for (BlockPos pos : positions) {
            helper.setBlock(pos, ModBlocks.CAST_IRON_VAULT.get());
        }
        helper.runAfterDelay(10, () -> {
            CastIronVaultBlockEntity controller = helper.getBlockEntity(new BlockPos(1, 1, 1));
            helper.assertTrue(controller.isController(), "min corner is not the vault controller");
            int inserted = 0;
            for (int slot = 0; slot < 25; slot++) {
                ItemStack remainder = controller.getItemHandler().insertItem(slot,
                        new ItemStack(Items.IRON_INGOT, 64), false);
                helper.assertTrue(remainder.isEmpty(),
                        "vault insert left remainder at slot " + slot + ": " + remainder);
                inserted += 64;
            }
            BlockPos brokenPos = new BlockPos(2, 1, 2);
            helper.destroyBlock(brokenPos);
            int preserved = 0;
            for (BlockPos pos : positions) {
                if (pos.equals(brokenPos)) {
                    continue;
                }
                CastIronVaultBlockEntity be = helper.getBlockEntity(pos);
                if (be == null || !be.isController()) {
                    continue;
                }
                for (int slot = 0; slot < be.getItemHandler().getSlots(); slot++) {
                    ItemStack stack = be.getItemHandler().getStackInSlot(slot);
                    if (stack.is(Items.IRON_INGOT)) {
                        preserved += stack.getCount();
                    }
                }
            }
            BlockPos absBroken = helper.absolutePos(brokenPos);
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(absBroken).inflate(2.5))) {
                if (entity.getItem().is(Items.IRON_INGOT)) {
                    preserved += entity.getItem().getCount();
                }
            }
            helper.assertTrue(preserved == inserted,
                    "vault contents not conserved after non-controller break: preserved=" + preserved
                            + " inserted=" + inserted);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void steamDynamoConvertsMoltaSteamAndSuperheatedSteamToFe(GameTestHelper helper) {
        BlockPos steamPos = new BlockPos(1, 2, 2);
        BlockPos superPos = new BlockPos(4, 2, 2);
        placeDynamo(helper, steamPos);
        placeDynamo(helper, superPos);
        SteamDynamoBlockEntity steamDynamo = helper.getBlockEntity(steamPos);
        SteamDynamoBlockEntity superDynamo = helper.getBlockEntity(superPos);
        steamDynamo.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        superDynamo.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            helper.assertTrue(steamDynamo.getEnergyAmount() > 0,
                    "steam dynamo produced no FE: steam tank " + steamDynamo.getSteamAmount());
            helper.assertTrue(superDynamo.getEnergyAmount() > 0,
                    "superheated dynamo produced no FE: steam tank " + superDynamo.getSteamAmount());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void boreRefusesOrdinarySteam(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        bore.getInventory().setStackInSlot(SubterraneanBoreBlockEntity.DRILL_SLOT,
                new ItemStack(ModItems.BRONZE_CINDER_DRILL.get()));
        int accepted = bore.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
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
        for (long candidate = 0; candidate < 500; candidate++) {
            List<String> ids = SubterraneanBoreLogic.outputsForCycle(OreWorldgenScanner.weights(),
                    SubterraneanBoreLogic.DrillTier.MOLTANIUM, abs.getY(), seed, candidate);
            if (new HashSet<>(ids).size() >= 2) {
                cycle = candidate;
                expectedDrops = ids.size();
                break;
            }
        }
        helper.assertTrue(cycle >= 0, "no cycle with two distinct drops found");

        // One free output slot, the rest full: two distinct drops cannot fit together.
        for (int slot = 1; slot <= 8; slot++) {
            bore.getInventory().setStackInSlot(slot, new ItemStack(Items.STONE, 64));
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("Progress", 9);
        tag.putInt("EffectiveTicks", 10);
        tag.putBoolean("Initialized", true);
        tag.putLong("Seed", seed);
        tag.putLong("Cycle", cycle);
        bore.loadWithComponents(tag, helper.getLevel().registryAccess());
        bore.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);

        int drops = expectedDrops;
        long found = cycle;
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(bore.getInventory().getStackInSlot(0).isEmpty(),
                    "a partial drop was inserted into the only free slot");
            helper.assertValueEqual(found, bore.getCycle(), "cycle advanced despite a refused drop set");
            bore.getInventory().setStackInSlot(8, ItemStack.EMPTY);
            helper.succeedWhen(() -> {
                int inserted = 0;
                for (int slot = 0; slot <= 8; slot++) {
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
