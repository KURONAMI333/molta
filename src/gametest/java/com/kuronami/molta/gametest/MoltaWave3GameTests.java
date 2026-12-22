package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SubterraneanBoreLogic;
import com.kuronami.molta.logic.SubterraneanBoreLogic.DrillTier;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Wave 3: bore drill tiers with bedrock-band rare metals, rare-metal
 * distillation and hardened drill-bit quenching, driven through real machines.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaWave3GameTests {

    private static void placeBore(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.SUBTERRANEAN_BORE.get().defaultBlockState()
                .setValue(SubterraneanBoreBlock.FACING, facing));
        for (Vec3i offset : SubterraneanBoreBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeAlembic(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.DISTILLATION_ALEMBIC.get().defaultBlockState()
                .setValue(DistillationAlembicBlock.FACING, facing));
        for (Vec3i offset : DistillationAlembicBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static void placeQuench(GameTestHelper helper, BlockPos pos) {
        Direction facing = Direction.EAST;
        helper.setBlock(pos, ModBlocks.QUENCHING_BATH.get().defaultBlockState()
                .setValue(QuenchingBathBlock.FACING, facing));
        for (Vec3i offset : QuenchingBathBlock.FOOTPRINT.worldOffsets(facing)) {
            helper.setBlock(pos.offset(offset),
                    MachineFootprint.withOffset(ModBlocks.MACHINE_PART.get(), offset));
        }
    }

    private static boolean hasRareMetal(SubterraneanBoreBlockEntity bore) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = bore.getInventory().getStackInSlot(slot);
            if (stack.is(ModItems.RAW_TANTALUM.get()) || stack.is(ModItems.RAW_PALLADIUM.get())) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void subterraneanBoreOnBedrockYieldsRareMetals(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        // The bore's 3x3 footprint must sit directly on bedrock (y - 1).
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(new BlockPos(3 + dx, 1, 3 + dz),
                        net.minecraft.world.level.block.Blocks.BEDROCK);
            }
        }
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        helper.assertTrue(bore.isBedrockBand(),
                "bore at " + helper.absolutePos(pos) + " did not detect the bedrock below");
        bore.getInventory().setStackInSlot(SubterraneanBoreBlockEntity.DRILL_SLOT,
                new ItemStack(ModItems.MOLTANIUM_DRILL.get()));
        helper.succeedWhen(() -> {
            bore.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(hasRareMetal(bore), "no tantalum or palladium yet (cycle " + bore.getCycle() + ")");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void subterraneanBoreWithoutBedrockNeverYieldsRareMetals(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        placeBore(helper, pos);
        SubterraneanBoreBlockEntity bore = helper.getBlockEntity(pos);
        helper.assertTrue(!bore.isBedrockBand(),
                "bore at " + helper.absolutePos(pos) + " must not detect bedrock");
        bore.getInventory().setStackInSlot(SubterraneanBoreBlockEntity.DRILL_SLOT,
                new ItemStack(ModItems.MOLTANIUM_DRILL.get()));
        helper.succeedWhen(() -> {
            bore.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (bore.getCycle() < 4) {
                helper.assertTrue(false, "waiting for cycles (have " + bore.getCycle() + ")");
            }
            helper.assertTrue(!hasRareMetal(bore), "rare metal without bedrock");
            for (long cycle = 0; cycle < 5000; cycle++) {
                for (String id : SubterraneanBoreLogic.outputsForCycle(
                        SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE, DrillTier.MOLTANIUM, false, 11L, cycle)) {
                    helper.assertTrue(!id.equals(SubterraneanBoreLogic.RAW_TANTALUM)
                                    && !id.equals(SubterraneanBoreLogic.RAW_PALLADIUM),
                            "logic yielded " + id + " without bedrock");
                }
            }
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void distillationAlembicRefinesRareRawOresIntoTwoIngots(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeAlembic(helper, pos);
        DistillationAlembicBlockEntity alembic = helper.getBlockEntity(pos);
        alembic.getInventory().setStackInSlot(0, new ItemStack(ModItems.RAW_TANTALUM.get()));
        alembic.getInventory().setStackInSlot(1, new ItemStack(ModItems.COAL_DUST.get()));
        alembic.getInputFluidTank().fill(new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 250),
                MoltaFluidHandler.FluidAction.EXECUTE);

        AtomicBoolean tantalumDone = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            alembic.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            ItemStack out = alembic.getInventory().getStackInSlot(DistillationAlembicBlockEntity.OUTPUT_SLOT);
            if (!tantalumDone.get()) {
                helper.assertTrue(out.is(ModItems.TANTALUM_INGOT.get()) && out.getCount() == 2,
                        "distillation did not refine raw tantalum into two ingots: " + out);
                alembic.getInventory().setStackInSlot(DistillationAlembicBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
                alembic.getInventory().setStackInSlot(0, new ItemStack(ModItems.RAW_PALLADIUM.get()));
                alembic.getInventory().setStackInSlot(1, new ItemStack(ModItems.COAL_DUST.get()));
                alembic.getInputFluidTank().fill(new MoltaFluidStack(ModFluids.CATALYST_OIL.get(), 250),
                        MoltaFluidHandler.FluidAction.EXECUTE);
                tantalumDone.set(true);
                helper.assertTrue(false, "tantalum refined; waiting palladium");
            }
            helper.assertTrue(out.is(ModItems.PALLADIUM_INGOT.get()) && out.getCount() == 2,
                    "distillation did not refine raw palladium into two ingots: " + out);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void quenchingBathRepairsWornToolWithCoolant(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeQuench(helper, pos);
        QuenchingBathBlockEntity bath = helper.getBlockEntity(pos);
        ItemStack worn = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
        int before = worn.getMaxDamage() - 10;
        worn.setDamageValue(before);
        bath.getInventory().setStackInSlot(0, worn);
        bath.getQuenchFluidTank().fill(new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(), 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            ItemStack out = bath.getInventory().getStackInSlot(1);
            helper.assertTrue(out.is(net.minecraft.world.item.Items.IRON_PICKAXE)
                            && out.getDamageValue() < before,
                    "quenching bath did not repair the worn tool: " + out);
            helper.assertTrue(bath.getQuenchFluidAmount() <= 1000 - QuenchingBathBlockEntity.REPAIR_COOLANT_MB,
                    "repair did not spend coolant: " + bath.getQuenchFluidAmount());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void quenchingBathQuenchesPalladiumPlate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        placeQuench(helper, pos);
        QuenchingBathBlockEntity bath = helper.getBlockEntity(pos);
        bath.getInventory().setStackInSlot(0, new ItemStack(ModItems.PALLADIUM_INGOT.get()));
        bath.getQuenchFluidTank().fill(new MoltaFluidStack(Fluids.WATER, 1000),
                MoltaFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            bath.getSteamTank().fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(bath.getInventory().getStackInSlot(1).is(ModItems.PALLADIUM_PLATE.get()),
                    "quenching bath did not quench the palladium plate: " + bath.getInventory().getStackInSlot(1));
        });
    }
}
