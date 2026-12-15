package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.QuenchingRecipeInput;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaOpenMagmaCoreGameTests {

    private static final BlockPos ORIGIN = new BlockPos(1, 1, 1);
    private static final BlockPos CONTROLLER_POS = ORIGIN.offset(2, 0, 2);

    private static void setInterior(GameTestHelper helper, int x, int y, int z,
            net.minecraft.world.level.block.Block block) {
        helper.setBlock(ORIGIN.offset(1 + x, 1 + y, 1 + z), block);
    }

    /**
     * 5x5x5 open tower: forged pillar frame, solid perimeter band, air in the
     * central window at y=2. Two windows stay open; the other two hold ports.
     */
    private static MagmaCoreBlockEntity buildOpenTower(GameTestHelper helper, boolean withPuzzle) {
        for (int y = 0; y < 5; y++) {
            for (int z = 0; z < 5; z++) {
                for (int x = 0; x < 5; x++) {
                    BlockPos pos = ORIGIN.offset(x, y, z);
                    if (x > 0 && x < 4 && y > 0 && y < 4 && z > 0 && z < 4) {
                        helper.setBlock(pos, Blocks.AIR);
                        continue;
                    }
                    int edges = (x == 0 || x == 4 ? 1 : 0) + (y == 0 || y == 4 ? 1 : 0)
                            + (z == 0 || z == 4 ? 1 : 0);
                    if (edges >= 2) {
                        helper.setBlock(pos, ModBlocks.FORGED_PILLAR.get());
                        continue;
                    }
                    boolean onX = x == 0 || x == 4;
                    boolean onZ = z == 0 || z == 4;
                    boolean sideWall = y > 0 && y < 4 && onX != onZ;
                    int u = onX ? z : x;
                    boolean window = sideWall && y == 2 && u == 2;
                    helper.setBlock(pos, window ? Blocks.AIR : ModBlocks.BLACKSTEEL_CASING.get());
                }
            }
        }
        helper.setBlock(CONTROLLER_POS, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        helper.setBlock(ORIGIN.offset(2, 4, 2), ModBlocks.MAGMA_CORE_STEAM_PORT.get());
        helper.setBlock(ORIGIN.offset(0, 2, 2), ModBlocks.MAGMA_CORE_FLUID_PORT.get());
        helper.setBlock(ORIGIN.offset(4, 2, 2), ModBlocks.MAGMA_CORE_FORGE_PORT.get());
        if (withPuzzle) {
            setInterior(helper, 1, 1, 1, ModBlocks.CORE_ROD.get());
            setInterior(helper, 0, 1, 1, ModBlocks.CORE_REFLECTOR.get());
            setInterior(helper, 1, 1, 0, ModBlocks.CORE_REFLECTOR.get());
            setInterior(helper, 1, 1, 2, ModBlocks.CORE_REFLECTOR.get());
            setInterior(helper, 1, 2, 1, ModBlocks.CORE_REFLECTOR.get());
            setInterior(helper, 2, 1, 1, ModBlocks.CORE_EXCHANGER.get());
        }
        return helper.getBlockEntity(CONTROLLER_POS);
    }

    private static void fillFuelAndWater(MagmaCoreBlockEntity core) {
        core.getBlazeTank().fill(new FluidStack(ModFluids.BLAZE_FUEL.get(), 16_000),
                IFluidHandler.FluidAction.EXECUTE);
        core.getWaterTank().fill(new FluidStack(Fluids.WATER, 64_000),
                IFluidHandler.FluidAction.EXECUTE);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void openTowerFormsWithCenterWindowsAndRejectsFrameAirCheat(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildOpenTower(helper, false);
        AtomicBoolean bandBroken = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            if (!bandBroken.get()) {
                helper.assertTrue(core.isValidStructure(),
                        "open tower did not form: state=" + core.stateCode());
                helper.assertTrue(core.isOpenTower(), "open tower flag was not detected");
                helper.destroyBlock(ORIGIN.offset(0, 1, 2));
                bandBroken.set(true);
                helper.assertTrue(false, "perimeter band broken; waiting for rejection");
            }
            helper.assertTrue(!core.isValidStructure(),
                    "open tower accepted a skeletal frame with air in the perimeter band");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void windowWaterEvaporatesWithoutBreakingTheOpenTower(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildOpenTower(helper, false);
        // Central side-wall window cell (z face, y=2, x=2): air in the shell.
        BlockPos windowPos = ORIGIN.offset(2, 2, 0);
        AtomicBoolean waterPlaced = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(core.isValidStructure(),
                    "open tower did not form: state=" + core.stateCode());
            helper.assertTrue(core.isOpenTower(), "open tower flag was not detected");
            if (!waterPlaced.get()) {
                helper.setBlock(windowPos, Blocks.WATER.defaultBlockState());
                waterPlaced.set(true);
                helper.assertTrue(false, "water placed in the window; waiting for evaporation");
            }
            helper.assertTrue(helper.getBlockState(windowPos).getFluidState().isEmpty(),
                    "window water was not evaporated: " + helper.getBlockState(windowPos));
            helper.assertTrue(core.isValidStructure(), "window water broke the core shell");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void openTowerDamagesEntityAtHighHeatAndEvaporatesWater(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildOpenTower(helper, true);
        fillFuelAndWater(core);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, ORIGIN.offset(2, 1, 2));
        // Free interior cell (interior-relative 2,1,2): not a rod, reflector or exchanger.
        BlockPos waterPos = ORIGIN.offset(3, 2, 3);
        AtomicBoolean waterPlaced = new AtomicBoolean(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(core.isValidStructure(),
                    "open tower did not form: state=" + core.stateCode());
            helper.assertTrue(core.isOpenTower(), "open tower flag was not detected");
            if (!waterPlaced.get()) {
                helper.assertTrue(core.getMaxTempK() >= 800,
                        "core not hot enough yet: tempK=" + core.getMaxTempK());
                helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth() || zombie.isDeadOrDying(),
                        "entity inside the hot core took no damage: hp=" + zombie.getHealth());
                helper.setBlock(waterPos, Blocks.WATER.defaultBlockState());
                waterPlaced.set(true);
                helper.assertTrue(false, "water placed; waiting for evaporation");
            }
            helper.assertTrue(helper.getBlockState(waterPos).isAir(),
                    "water inside the core was not evaporated: " + helper.getBlockState(waterPos));
            helper.assertTrue(core.isValidStructure(), "water broke the core shell");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void coreForgingRecipeProducesCoreAlloyRegardlessOfSlotOrder(GameTestHelper helper) {
        for (int y = 0; y < 5; y++) {
            for (int z = 0; z < 5; z++) {
                for (int x = 0; x < 5; x++) {
                    boolean interior = x > 0 && x < 4 && y > 0 && y < 4 && z > 0 && z < 4;
                    if (!interior) {
                        helper.setBlock(ORIGIN.offset(x, y, z), ModBlocks.BLACKSTEEL_CASING.get());
                    }
                }
            }
        }
        helper.setBlock(CONTROLLER_POS, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        helper.setBlock(ORIGIN.offset(2, 4, 2), ModBlocks.MAGMA_CORE_STEAM_PORT.get());
        helper.setBlock(ORIGIN.offset(0, 2, 2), ModBlocks.MAGMA_CORE_FLUID_PORT.get());
        helper.setBlock(ORIGIN.offset(4, 2, 2), ModBlocks.MAGMA_CORE_FORGE_PORT.get());
        for (int y = 0; y < 3; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = 0; x < 3; x++) {
                    setInterior(helper, x, y, z, Blocks.AIR);
                }
            }
        }
        setInterior(helper, 1, 1, 1, ModBlocks.CORE_ROD.get());
        setInterior(helper, 0, 1, 1, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 1, 1, 0, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 1, 1, 2, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 1, 2, 1, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 2, 1, 1, ModBlocks.CORE_EXCHANGER.get());

        MagmaCoreBlockEntity core = helper.getBlockEntity(CONTROLLER_POS);
        fillFuelAndWater(core);
        core.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 16_000),
                IFluidHandler.FluidAction.EXECUTE);
        // Deliberately reversed order: the recipe is order-independent.
        core.getInventory().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.NETHERITE_SCRAP, 2));
        core.getInventory().setStackInSlot(1, new ItemStack(ModItems.CINDER_GOLD_INGOT.get(), 2));
        core.getInventory().setStackInSlot(2, new ItemStack(ModItems.TEMPERED_BLACKSTEEL_INGOT.get(), 2));
        helper.succeedWhen(() -> helper.assertTrue(
                core.getInventory().getStackInSlot(3).is(ModItems.CORE_ALLOY_INGOT.get()),
                "core alloy was not forged from shuffled slots: output="
                        + core.getInventory().getStackInSlot(3)
                        + " progress=" + core.getForgeProgress() + "/" + core.getForgeDuration()
                        + " tempK=" + core.getMaxTempK() + " steam=" + core.getSteamAmount()));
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

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 800)
    public static void quenchingBathProducesAllThreeNewParts(GameTestHelper helper) {
        BlockPos[] positions = {new BlockPos(2, 2, 2), new BlockPos(2, 2, 5), new BlockPos(2, 2, 8)};
        ItemStack[] inputs = {
                new ItemStack(ModBlocks.CAST_IRON_BLOCK.get()),
                new ItemStack(ModItems.TEMPERED_BLACKSTEEL_PLATE.get()),
                new ItemStack(ModItems.BRONZE_GEAR.get())};
        FluidStack[] fluids = {
                new FluidStack(ModFluids.CATALYST_OIL.get(), 100),
                new FluidStack(ModFluids.CATALYST_OIL.get(), 100),
                new FluidStack(Fluids.WATER, 250)};
        ItemStack[] expected = {
                new ItemStack(ModItems.QUENCHED_PILE_HEAD.get()),
                new ItemStack(ModItems.QUENCHED_ARMOR_PLATE.get()),
                new ItemStack(ModItems.QUENCHED_DRILL_BIT.get())};
        QuenchingBathBlockEntity[] baths = new QuenchingBathBlockEntity[3];
        for (int i = 0; i < 3; i++) {
            placeQuench(helper, positions[i]);
            baths[i] = helper.getBlockEntity(positions[i]);
            baths[i].getQuenchFluidTank().fill(fluids[i], IFluidHandler.FluidAction.EXECUTE);
            baths[i].getInventory().setStackInSlot(0, inputs[i]);
            // The inputs must resolve to the new part, never to the tempered steel bath.
            var resolved = helper.getLevel().getRecipeManager().getRecipeFor(
                    ModRecipeTypes.QUENCHING.get(),
                    new QuenchingRecipeInput(inputs[i], fluids[i]),
                    helper.getLevel());
            helper.assertTrue(resolved.isPresent()
                            && ItemStack.isSameItemSameComponents(
                                    resolved.get().value().getResult(), expected[i]),
                    "quenching input " + inputs[i] + " resolved to "
                            + (resolved.isPresent() ? resolved.get().value().getResult() : "nothing"));
        }
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                baths[i].getSteamTank().fill(
                        new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
                helper.assertTrue(
                        baths[i].getInventory().getStackInSlot(1).is(expected[i].getItem()),
                        "bath " + i + " did not produce " + expected[i] + ": got "
                                + baths[i].getInventory().getStackInSlot(1));
            }
        });
    }
}
