package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MetalCrystalGrowerBlock;
import com.kuronami.molta.registry.block.SteamDynamoBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.blockentity.CastIronVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.MetalCrystalGrowerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDynamoBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaM3MachinesGameTests {

    private static void placeGrower(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.METAL_CRYSTAL_GROWER.get().defaultBlockState()
                .setValue(MetalCrystalGrowerBlock.FACING, facing));
        for (Vec3i offset : MetalCrystalGrowerBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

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

    private static void fillGrower(MetalCrystalGrowerBlockEntity grower) {
        grower.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        grower.getCatalystOilTank().fill(new FluidStack(ModFluids.CATALYST_OIL.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        grower.getMoltenMetalTank().fill(new FluidStack(ModFluids.sourceFor("iron").get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void metalCrystalGrowerGrowsIronAndRejectsAlloy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeGrower(helper, pos);
        MetalCrystalGrowerBlockEntity grower = helper.getBlockEntity(pos);
        grower.getInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));
        fillGrower(grower);
        BlockPos alloyPos = new BlockPos(4, 2, 2);
        placeGrower(helper, alloyPos);
        MetalCrystalGrowerBlockEntity alloy = helper.getBlockEntity(alloyPos);
        alloy.getInventory().setStackInSlot(0, new ItemStack(ModItems.BRONZE_INGOT.get(), 1));
        fillGrower(alloy);
        // One cycle needs 200 ticks x 40 mB/t = 8000 mB, more than the 4000 mB
        // tank holds, so top the steam up the way a pipe feed would.
        helper.succeedWhen(() -> {
            if (grower.getSteamAmount() < 400) {
                grower.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
            }
            helper.assertTrue(grower.getInventory().getStackInSlot(1).is(Items.IRON_NUGGET),
                    "crystal grower produced no iron nuggets: out=" + grower.getInventory().getStackInSlot(1)
                            + " sample=" + grower.getInventory().getStackInSlot(0)
                            + " steam=" + grower.getSteamAmount()
                            + " catalyst=" + grower.getCatalystOilAmount()
                            + " molten=" + grower.getMoltenMetalAmount()
                            + " progress=" + grower.getProgress() + "/" + grower.getEffectiveTicks());
            helper.assertTrue(grower.getInventory().getStackInSlot(0).is(Items.IRON_INGOT),
                    "sample ingot was consumed");
            helper.assertTrue(alloy.getInventory().getStackInSlot(1).isEmpty(),
                    "crystal grower accepted a bronze alloy sample");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void subterraneanBoreExtractsRawOresOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        bore.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertBlockEntityData(pos,
                (SubterraneanBoreBlockEntity be) -> {
                    for (int slot = 0; slot < 9; slot++) {
                        ItemStack stack = be.getInventory().getStackInSlot(slot);
                        if (stack.isEmpty()) {
                            continue;
                        }
                        if (stack.is(Items.COBBLED_DEEPSLATE) || stack.is(Items.COAL)
                                || stack.is(Items.RAW_IRON) || stack.is(Items.RAW_COPPER)
                                || stack.is(Items.RAW_GOLD) || stack.is(ModItems.RAW_TIN.get())
                                || stack.is(ModItems.RAW_LEAD.get())) {
                            return true;
                        }
                        return false;
                    }
                    return false;
                },
                () -> "subterranean bore produced no raw output"));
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
}
