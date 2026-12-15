package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaMagmaCoreGameTests {

    private static final BlockPos ORIGIN = new BlockPos(1, 1, 1);
    private static final BlockPos CONTROLLER_POS = ORIGIN.offset(2, 0, 2);

    private static void setInterior(GameTestHelper helper, int x, int y, int z,
            net.minecraft.world.level.block.Block block) {
        helper.setBlock(ORIGIN.offset(1 + x, 1 + y, 1 + z), block);
    }

    private static MagmaCoreBlockEntity buildCore(GameTestHelper helper, boolean scramConfig) {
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
                    setInterior(helper, x, y, z, net.minecraft.world.level.block.Blocks.AIR);
                }
            }
        }
        setInterior(helper, 1, 1, 1, ModBlocks.CORE_ROD.get());
        setInterior(helper, 0, 1, 1, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 1, 1, 0, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 1, 1, 2, ModBlocks.CORE_REFLECTOR.get());
        setInterior(helper, 1, 2, 1, ModBlocks.CORE_REFLECTOR.get());
        if (scramConfig) {
            setInterior(helper, 1, 0, 1, ModBlocks.CORE_REFLECTOR.get());
        }
        setInterior(helper, 2, 1, 1, ModBlocks.CORE_EXCHANGER.get());
        return helper.getBlockEntity(CONTROLLER_POS);
    }

    private static void fillFuelAndWater(MagmaCoreBlockEntity core) {
        core.getBlazeTank().fill(new FluidStack(ModFluids.BLAZE_FUEL.get(), 16_000),
                IFluidHandler.FluidAction.EXECUTE);
        core.getWaterTank().fill(new FluidStack(Fluids.WATER, 64_000),
                IFluidHandler.FluidAction.EXECUTE);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void magmaCore5x5x5FormsAndGeneratesSuperheatedSteam(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildCore(helper, false);
        fillFuelAndWater(core);
        helper.succeedWhen(() -> {
            helper.assertTrue(core.isValidStructure(),
                    "magma core shell was not recognized: state=" + core.stateCode());
            helper.assertTrue(core.getSolverState() != null && core.getMaxRodHeat() > 0,
                    "magma core rod did not heat up");
            helper.assertTrue(core.getSteamAmount() > 0,
                    "magma core produced no superheated steam: heat=" + core.getMaxRodHeat()
                            + " tempK=" + core.getMaxTempK()
                            + " blaze=" + core.getBlazeAmount()
                            + " water=" + core.getWaterAmount());
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void magmaCoreForgesCoreAlloyAtHighTemp(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildCore(helper, false);
        fillFuelAndWater(core);
        core.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 16_000),
                IFluidHandler.FluidAction.EXECUTE);
        core.getInventory().setStackInSlot(0,
                new ItemStack(ModItems.TEMPERED_BLACKSTEEL_INGOT.get(), 4));
        core.getInventory().setStackInSlot(1,
                new ItemStack(ModItems.CINDER_GOLD_INGOT.get(), 4));
        core.getInventory().setStackInSlot(2, new ItemStack(Items.NETHERITE_SCRAP, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(core.getInventory().getStackInSlot(3).is(ModItems.CORE_ALLOY_INGOT.get()),
                    "magma core forged no core alloy: state=" + core.stateCode()
                            + " heat=" + core.getMaxRodHeat()
                            + " tempK=" + core.getMaxTempK()
                            + " steam=" + core.getSteamAmount()
                            + " progress=" + core.getForgeProgress() + "/" + core.getForgeDuration()
                            + " slots=" + core.getInventory().getStackInSlot(0) + ","
                            + core.getInventory().getStackInSlot(1) + ","
                            + core.getInventory().getStackInSlot(2) + ","
                            + core.getInventory().getStackInSlot(3));
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void magmaCoreForgeCarriesEnchantmentsFromGearInputs(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildCore(helper, false);
        fillFuelAndWater(core);
        core.getSteamTank().fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), 32_000),
                IFluidHandler.FluidAction.EXECUTE);
        var enchantmentRegistry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var protection = enchantmentRegistry.getHolderOrThrow(Enchantments.PROTECTION);
        ItemStack boots = new ItemStack(ModItems.DWARVEN_BOOTS.get());
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.upgrade(protection, 4);
        boots.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        core.getInventory().setStackInSlot(0, boots);
        core.getInventory().setStackInSlot(1, new ItemStack(ModItems.CORE_ALLOY_INGOT.get(), 2));
        core.getInventory().setStackInSlot(2, new ItemStack(ModItems.QUENCHED_ARMOR_PLATE.get(), 2));
        helper.succeedWhen(() -> {
            ItemStack out = core.getInventory().getStackInSlot(3);
            helper.assertTrue(out.is(ModItems.OVERPRESSURE_BOOTS.get()),
                    "magma core forged no overpressure boots: " + out
                            + " progress=" + core.getForgeProgress() + "/" + core.getForgeDuration()
                            + " tempK=" + core.getMaxTempK() + " steam=" + core.getSteamAmount());
            ItemEnchantments forged = out.get(DataComponents.ENCHANTMENTS);
            helper.assertTrue(forged != null && forged.getLevel(protection) == 4,
                    "protection IV was not carried to the forged boots: " + forged);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 1200)
    public static void magmaCoreScramsSafelyWithoutExplosion(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildCore(helper, true);
        fillFuelAndWater(core);
        helper.succeedWhen(() -> {
            helper.assertTrue(core.isScrammed() || core.stateCode() == MagmaCoreBlockEntity.STATE_SCRAM,
                    "magma core did not scram: state=" + core.stateCode()
                            + " heat=" + core.getMaxRodHeat()
                            + " tempK=" + core.getMaxTempK());
            helper.assertTrue(helper.getBlockState(CONTROLLER_POS)
                            .is(ModBlocks.MAGMA_CORE_CONTROLLER.get()),
                    "magma core controller was destroyed");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 900)
    public static void magmaCoreShellBreakPreservesHeatAndScramCooldown(GameTestHelper helper) {
        MagmaCoreBlockEntity core = buildCore(helper, false);
        fillFuelAndWater(core);
        BlockPos shellPos = ORIGIN.offset(2, 0, 0);
        AtomicBoolean broken = new AtomicBoolean(false);
        AtomicBoolean restored = new AtomicBoolean(false);
        AtomicInteger waitTicks = new AtomicInteger(0);
        AtomicInteger recordedHeat = new AtomicInteger(0);
        AtomicInteger recordedScram = new AtomicInteger(0);
        helper.succeedWhen(() -> {
            if (!broken.get()) {
                helper.assertTrue(core.isValidStructure() && core.getSteamAmount() > 0,
                        "magma core did not heat up before shell break: state=" + core.stateCode()
                                + " heat=" + core.getMaxRodHeat());
                recordedHeat.set(core.getMaxRodHeat());
                recordedScram.set(core.getSolverState() != null
                        ? core.getSolverState().scramCooldownTicks : 0);
                helper.destroyBlock(shellPos);
                broken.set(true);
                helper.assertTrue(false, "shell broken; waiting to restore");
            }
            if (!restored.get()) {
                if (waitTicks.incrementAndGet() < 15) {
                    helper.assertTrue(false, "waiting with shell broken");
                }
                helper.setBlock(shellPos, ModBlocks.BLACKSTEEL_CASING.get());
                restored.set(true);
                helper.assertTrue(false, "shell restored; waiting for reformation");
            }
            helper.assertTrue(core.isValidStructure(),
                    "magma core did not reform after shell restore: state=" + core.stateCode());
            helper.assertTrue(recordedHeat.get() > 0
                            && core.getMaxRodHeat() >= recordedHeat.get(),
                    "rod heat was reset by shell break: recorded=" + recordedHeat.get()
                            + " now=" + core.getMaxRodHeat());
            helper.assertTrue(core.getSolverState() != null
                            && core.getSolverState().scramCooldownTicks >= recordedScram.get(),
                    "scram cooldown was not preserved: recorded=" + recordedScram.get()
                            + " now=" + (core.getSolverState() == null
                            ? -1 : core.getSolverState().scramCooldownTicks));
        });
    }
}
