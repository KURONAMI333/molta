package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamDroneEntity;
import com.kuronami.molta.event.ForgeTemperEvents;
import com.kuronami.molta.item.DroneRouteCardItem;
import com.kuronami.molta.logic.ForgeTemperLogic;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.logic.MagmaCoreThermalLogic.CoolantThrottle;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
import com.kuronami.molta.registry.blockentity.CrucibleMelterBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCrusherBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Integration tests for the gameplay overhaul features: Magma Core overheat
 * control, hammer rotation &amp; menu throttle, output overflow drop,
 * forge-tempering gear rules, 2x1x2 drone port proxy interactions &amp; pad
 * centers, top-only toss-in suction, and Molten Spout foundry surge.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaGameplayOverhaulGameTests {

    private static final BlockPos SAFE_CORE = new BlockPos(2, 1, 3);
    private static final BlockPos OVERCLOCK_CORE = new BlockPos(6, 1, 3);
    private static final BlockPos MONUMENT_CORE = new BlockPos(4, 1, 4);

    private static void fillCore(MagmaCoreBlockEntity core) {
        core.getWaterTank().fill(new FluidStack(Fluids.WATER, MagmaCoreBlockEntity.WATER_CAPACITY_MB),
                IFluidHandler.FluidAction.EXECUTE);
        core.getFuelTank().fill(new FluidStack(ModFluids.GEOTHERMAL_FUEL.get(),
                MagmaCoreBlockEntity.FUEL_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
        core.getCoolantTank().fill(new FluidStack(ModFluids.COOLANT_FLUID.get(),
                MagmaCoreBlockEntity.COOLANT_CAPACITY_MB), IFluidHandler.FluidAction.EXECUTE);
    }

    private static void keepSupplied(GameTestHelper helper, BlockPos first, BlockPos second, int refills) {
        if (refills <= 0) {
            return;
        }
        helper.runAfterDelay(80, () -> {
            MagmaCoreBlockEntity a = helper.getBlockEntity(first);
            MagmaCoreBlockEntity b = helper.getBlockEntity(second);
            if (a != null) {
                fillCore(a);
            }
            if (b != null) {
                fillCore(b);
            }
            keepSupplied(helper, first, second, refills - 1);
        });
    }

    private static void insertMoltaniumIngredients(MagmaCoreBlockEntity core) {
        core.getInventory().setStackInSlot(0, new ItemStack(ModItems.TANTALUM_INGOT.get()));
        core.getInventory().setStackInSlot(1, new ItemStack(ModItems.PALLADIUM_INGOT.get()));
        core.getInventory().setStackInSlot(2, new ItemStack(ModItems.CINDER_GOLD_INGOT.get()));
    }

    private static InteractionResult useHammerOn(GameTestHelper helper, Player player, BlockPos relativePos) {
        BlockPos abs = helper.absolutePos(relativePos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        ItemStack hammer = player.getItemInHand(InteractionHand.MAIN_HAND);
        UseOnContext ctx = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, hammer, hit);
        return hammer.useOn(ctx);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 500)
    public static void magmaCoreOverclockThrottleBoostsSpeedSteamAndComparator(GameTestHelper helper) {
        helper.setBlock(SAFE_CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        helper.setBlock(OVERCLOCK_CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get());
        MagmaCoreBlockEntity safeCore = helper.getBlockEntity(SAFE_CORE);
        MagmaCoreBlockEntity overclockCore = helper.getBlockEntity(OVERCLOCK_CORE);
        safeCore.setThrottle(CoolantThrottle.SAFE);
        overclockCore.setThrottle(CoolantThrottle.OVERCLOCK);
        fillCore(safeCore);
        fillCore(overclockCore);
        keepSupplied(helper, SAFE_CORE, OVERCLOCK_CORE, 5);

        int ambientSignal = helper.getBlockState(SAFE_CORE)
                .getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(SAFE_CORE));
        helper.assertValueEqual(0, ambientSignal, "ambient Magma Core comparator signal must be 0");

        helper.runAfterDelay(240, () -> {
            MagmaCoreBlockEntity safe = helper.getBlockEntity(SAFE_CORE);
            MagmaCoreBlockEntity overclock = helper.getBlockEntity(OVERCLOCK_CORE);
            helper.assertTrue(safe.isActive() && !safe.isOverclock(),
                    "SAFE core should run in nominal band, temp=" + safe.getTemperatureK());
            helper.assertTrue(overclock.isActive() && overclock.isOverclock()
                            && overclock.getTemperatureK() > MagmaCoreThermalLogic.BAND_MAX_K,
                    "OVERCLOCK core should exceed 1700 K, temp=" + overclock.getTemperatureK());
            helper.assertValueEqual(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK,
                    safe.getLastSteamPerTickMb(), "SAFE core superheated steam output mB/t");
            helper.assertValueEqual(480,
                    overclock.getLastSteamPerTickMb(), "OVERCLOCK core 1.5x superheated steam output mB/t");

            int safeSignal = helper.getBlockState(SAFE_CORE)
                    .getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(SAFE_CORE));
            int overclockSignal = helper.getBlockState(OVERCLOCK_CORE)
                    .getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(OVERCLOCK_CORE));
            helper.assertValueEqual(MagmaCoreThermalLogic.comparatorOutput(safe.getTemperatureK()),
                    safeSignal, "SAFE core comparator signal should match temperature logic");
            helper.assertValueEqual(MagmaCoreThermalLogic.comparatorOutput(overclock.getTemperatureK()),
                    overclockSignal, "OVERCLOCK core comparator signal should match temperature logic");
            helper.assertTrue(overclockSignal > safeSignal,
                    "OVERCLOCK comparator signal (" + overclockSignal
                            + ") must exceed SAFE signal (" + safeSignal + ")");

            insertMoltaniumIngredients(safe);
            insertMoltaniumIngredients(overclock);
        });

        helper.runAfterDelay(360, () -> {
            MagmaCoreBlockEntity safe = helper.getBlockEntity(SAFE_CORE);
            MagmaCoreBlockEntity overclock = helper.getBlockEntity(OVERCLOCK_CORE);
            helper.assertTrue(overclock.getInventory().getStackInSlot(3).is(ModItems.MOLTANIUM_INGOT.get()),
                    "OVERCLOCK core at 2x speed did not finish moltanium forging in 120 ticks (progress="
                            + overclock.getForgeProgress() + "/" + overclock.getForgeDuration()
                            + ", temp=" + overclock.getTemperatureK() + ")");
            helper.assertValueEqual(0, overclock.getScramCooldownTicks(),
                    "OVERCLOCK core with coolant must not SCRAM while forging");
            helper.assertTrue(safe.getInventory().getStackInSlot(3).isEmpty(),
                    "SAFE core at 1x speed finished too early (120 ticks < 200 ticks)");
            helper.assertTrue(safe.getForgeProgress() > 0 && safe.getForgeProgress() < safe.getForgeDuration(),
                    "SAFE core should still be mid-forge: "
                            + safe.getForgeProgress() + "/" + safe.getForgeDuration());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void magmaCoreHammerRotatesAndMenuCyclesThrottlePreservingSneakPickup(GameTestHelper helper) {
        helper.setBlock(MONUMENT_CORE, ModBlocks.MAGMA_CORE_CONTROLLER.get().defaultBlockState()
                .setValue(MagmaCoreControllerBlock.FACING, Direction.NORTH));
        BlockState placed = helper.getBlockState(MONUMENT_CORE);
        BlockPos absCore = helper.absolutePos(MONUMENT_CORE);
        ModBlocks.MAGMA_CORE_CONTROLLER.get().setPlacedBy(helper.getLevel(), absCore, placed, null, ItemStack.EMPTY);
        MagmaCoreBlockEntity core = helper.getBlockEntity(MONUMENT_CORE);
        helper.assertTrue(core.getThrottle() == CoolantThrottle.SAFE, "initial throttle must be SAFE");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(absCore.getX() + 0.5, absCore.getY() + 1.0, absCore.getZ() + 2.5);
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));

        InteractionResult rotateResult = useHammerOn(helper, player, MONUMENT_CORE);
        helper.assertTrue(rotateResult.consumesAction(), "non-sneak hammer rotation must consume: " + rotateResult);
        helper.assertBlockPresent(ModBlocks.MAGMA_CORE_CONTROLLER.get(), MONUMENT_CORE);
        helper.assertTrue(helper.getBlockState(MONUMENT_CORE).getValue(MagmaCoreControllerBlock.FACING) == Direction.EAST,
                "non-sneak hammer click should rotate Magma Core clockwise to EAST, got "
                        + helper.getBlockState(MONUMENT_CORE).getValue(MagmaCoreControllerBlock.FACING));
        helper.assertTrue(core.getThrottle() == CoolantThrottle.SAFE,
                "non-sneak hammer rotation must not alter throttle, got " + core.getThrottle());

        MagmaCoreMenu menu = new MagmaCoreMenu(1, player.getInventory(), core);
        helper.assertTrue(menu.clickMenuButton(player, MagmaCoreMenu.BUTTON_THROTTLE),
                "menu throttle button should advance SAFE -> OVERCLOCK");
        helper.assertTrue(core.getThrottle() == CoolantThrottle.OVERCLOCK && menu.throttle() == CoolantThrottle.OVERCLOCK,
                "expected OVERCLOCK, got " + core.getThrottle());
        helper.assertTrue(menu.clickMenuButton(player, MagmaCoreMenu.BUTTON_THROTTLE),
                "menu throttle button should advance OVERCLOCK -> RAZOR");
        helper.assertTrue(core.getThrottle() == CoolantThrottle.RAZOR,
                "expected RAZOR, got " + core.getThrottle());
        helper.assertTrue(menu.clickMenuButton(player, MagmaCoreMenu.BUTTON_THROTTLE),
                "menu throttle button should advance RAZOR -> OFF");
        helper.assertTrue(core.getThrottle() == CoolantThrottle.OFF && menu.throttle() == CoolantThrottle.OFF,
                "expected OFF, got " + core.getThrottle());
        helper.assertTrue(menu.clickMenuButton(player, MagmaCoreMenu.BUTTON_THROTTLE),
                "menu throttle button should wrap OFF -> SAFE");
        helper.assertTrue(core.getThrottle() == CoolantThrottle.SAFE,
                "wrapped throttle should be SAFE, got " + core.getThrottle());
        helper.assertTrue(menu.clickMenuButton(player, MagmaCoreMenu.BUTTON_THROTTLE),
                "menu button should advance throttle to OVERCLOCK before pickup");

        // Spectators and out-of-range players cannot toggle the throttle.
        Player spectator = helper.makeMockPlayer(GameType.SPECTATOR);
        spectator.setPos(absCore.getX() + 0.5, absCore.getY() + 1.0, absCore.getZ() + 2.5);
        helper.assertTrue(!menu.clickMenuButton(spectator, MagmaCoreMenu.BUTTON_THROTTLE),
                "spectator must not toggle Magma Core throttle");
        Player farPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
        farPlayer.setPos(absCore.getX() + 40.0, absCore.getY() + 1.0, absCore.getZ() + 40.0);
        helper.assertTrue(!menu.clickMenuButton(farPlayer, MagmaCoreMenu.BUTTON_THROTTLE),
                "out-of-range player must not toggle Magma Core throttle");
        helper.assertTrue(core.getThrottle() == CoolantThrottle.OVERCLOCK,
                "rejected clicks must preserve OVERCLOCK throttle");

        player.setShiftKeyDown(true);
        InteractionResult pickup = useHammerOn(helper, player, MONUMENT_CORE);
        helper.assertTrue(pickup.consumesAction(), "sneak hammer pickup must consume: " + pickup);
        helper.assertBlockNotPresent(ModBlocks.MAGMA_CORE_CONTROLLER.get(), MONUMENT_CORE);

        ItemStack picked = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack candidate = player.getInventory().getItem(i);
            if (candidate.is(ModItems.MAGMA_CORE_CONTROLLER.get())) {
                picked = candidate;
                break;
            }
        }
        helper.assertTrue(!picked.isEmpty(), "picked Magma Core item missing from inventory");
        var beData = picked.get(DataComponents.BLOCK_ENTITY_DATA);
        helper.assertTrue(beData != null && "overclock".equals(beData.copyTag().getString("Throttle")),
                "picked Magma Core item did not preserve Throttle NBT");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 600)
    public static void magmaCoreOverclockBonusOverflowDropsItemEntity(GameTestHelper helper) {
        List<BlockPos> cores = new ArrayList<>();
        for (int x = 1; x <= 7; x += 2) {
            for (int z = 1; z <= 7; z += 2) {
                BlockPos pos = new BlockPos(x, 1, z);
                helper.setBlock(pos, ModBlocks.MAGMA_CORE_CONTROLLER.get());
                MagmaCoreBlockEntity core = helper.getBlockEntity(pos);
                core.setThrottle(CoolantThrottle.OVERCLOCK);
                fillCore(core);
                core.getInventory().setStackInSlot(3, new ItemStack(ModItems.MOLTANIUM_INGOT.get(), 63));
                cores.add(pos);
            }
        }

        // Feed ingredients and keep slot 3 at 63/64 so any +1 overclock bonus must overflow and drop.
        for (int delay = 80; delay <= 520; delay += 40) {
            final boolean feedForge = delay >= 200;
            helper.runAfterDelay(delay, () -> {
                for (BlockPos pos : cores) {
                    MagmaCoreBlockEntity core = helper.getBlockEntity(pos);
                    if (core == null) {
                        continue;
                    }
                    fillCore(core);
                    if (feedForge) {
                        if (core.getInventory().getStackInSlot(0).isEmpty()) {
                            core.getInventory().setStackInSlot(0, new ItemStack(ModItems.TANTALUM_INGOT.get(), 16));
                        }
                        if (core.getInventory().getStackInSlot(1).isEmpty()) {
                            core.getInventory().setStackInSlot(1, new ItemStack(ModItems.PALLADIUM_INGOT.get(), 16));
                        }
                        if (core.getInventory().getStackInSlot(2).isEmpty()) {
                            core.getInventory().setStackInSlot(2, new ItemStack(ModItems.CINDER_GOLD_INGOT.get(), 16));
                        }
                        ItemStack out = core.getInventory().getStackInSlot(3);
                        if (out.getCount() >= 64) {
                            core.getInventory().setStackInSlot(3, new ItemStack(ModItems.MOLTANIUM_INGOT.get(), 63));
                        }
                    }
                }
            });
        }

        BlockPos minAbs = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos maxAbs = helper.absolutePos(new BlockPos(8, 4, 8));
        AABB scanBox = new AABB(minAbs.getX(), minAbs.getY(), minAbs.getZ(),
                maxAbs.getX() + 1.0, maxAbs.getY() + 1.0, maxAbs.getZ() + 1.0);
        helper.succeedWhen(() -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, scanBox,
                    e -> e.isAlive() && e.getItem().is(ModItems.MOLTANIUM_INGOT.get()));
            helper.assertTrue(!drops.isEmpty(),
                    "expected at least one overflow Moltanium Ingot ItemEntity from 63/64 overclock bonus");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void forgeTemperingArmorStackProxyAndToolRules(GameTestHelper helper) {
        BlockPos bathPos = new BlockPos(2, 1, 2);
        BlockState bathState = ModBlocks.QUENCHING_BATH.get().defaultBlockState()
                .setValue(QuenchingBathBlock.FACING, Direction.NORTH);
        helper.setBlock(bathPos, bathState);
        BlockPos absBath = helper.absolutePos(bathPos);
        ModBlocks.QUENCHING_BATH.get().setPlacedBy(helper.getLevel(), absBath, bathState, null, ItemStack.EMPTY);
        BlockPos proxyPos = bathPos.offset(1, 0, 0);
        helper.assertBlockPresent(ModBlocks.MACHINE_PART.get(), proxyPos);

        QuenchingBathBlockEntity bath = helper.getBlockEntity(bathPos);
        bath.getQuenchFluidTank().fill(new FluidStack(ModFluids.COOLANT_FLUID.get(), 4000),
                IFluidHandler.FluidAction.EXECUTE);

        // Non-benefiting damageable items must be rejected.
        for (ItemStack ineligible : List.of(
                new ItemStack(Items.FLINT_AND_STEEL),
                new ItemStack(Items.BOW),
                new ItemStack(Items.SHIELD),
                new ItemStack(Items.ELYTRA))) {
            helper.assertTrue(!ForgeTemperEvents.isTemperableGear(ineligible),
                    "ineligible gear accepted: " + ineligible);
            helper.assertTrue(!bath.canTemperInWorld(ineligible),
                    "quenching bath accepted ineligible gear: " + ineligible);
        }

        // Right-click tempering through the proxy cell for 4 armor pieces.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        BlockPos absProxy = helper.absolutePos(proxyPos);
        BlockHitResult proxyHit = new BlockHitResult(Vec3.atCenterOf(absProxy), Direction.UP, absProxy, false);

        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        ItemStack legs = new ItemStack(Items.IRON_LEGGINGS);
        ItemStack boots = new ItemStack(Items.IRON_BOOTS);
        for (ItemStack piece : List.of(helmet, chest, legs, boots)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, piece);
            ItemInteractionResult res = helper.getBlockState(proxyPos)
                    .useItemOn(piece, helper.getLevel(), player, InteractionHand.MAIN_HAND, proxyHit);
            helper.assertTrue(res.consumesAction(), "proxy right-click did not temper " + piece + ": " + res);
            helper.assertTrue(ForgeTemperEvents.isTempered(piece), "piece not tempered via proxy: " + piece);
        }
        helper.assertValueEqual(4000 - 4 * ForgeTemperLogic.TEMPER_FLUID_MB, bath.getQuenchFluidAmount(),
                "coolant consumed after 4 armor tempers");

        // Double-tempering must be rejected without spending coolant.
        int fluidBeforeDouble = bath.getQuenchFluidAmount();
        helper.assertTrue(!bath.canTemperInWorld(helmet), "already tempered helmet must be rejected");
        helper.assertTrue(!bath.tryTemperInWorld(helper.getLevel(), player, helmet),
                "tryTemperInWorld must reject already tempered item");
        helper.assertValueEqual(fluidBeforeDouble, bath.getQuenchFluidAmount(),
                "rejected double-temper spent coolant");

        // Equip all 4 tempered armor pieces: slot-unique modifier IDs must sum to +4.0 toughness,
        // and removing 1 piece must preserve +3.0 toughness.
        double baseToughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.tick();
        double fullToughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        helper.assertTrue(Math.abs((fullToughness - baseToughness) - 4.0D) < 1e-6D,
                "4 tempered armor pieces must add +4.0 toughness, got +" + (fullToughness - baseToughness));

        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.tick();
        double threeToughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        helper.assertTrue(Math.abs((threeToughness - baseToughness) - 3.0D) < 1e-6D,
                "removing 1 tempered armor piece must keep +3.0 toughness, got +" + (threeToughness - baseToughness));

        // BreakSpeed: sword & helmet must NOT accelerate mining; pickaxe must gain x1.15.
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        ItemStack pileHammer = new ItemStack(ModItems.STEAM_PILE_HAMMER.get());
        helper.assertTrue(bath.tryTemperInWorld(helper.getLevel(), player, sword), "sword temper failed");
        helper.assertTrue(bath.tryTemperInWorld(helper.getLevel(), player, pickaxe), "pickaxe temper failed");
        helper.assertTrue(bath.tryTemperInWorld(helper.getLevel(), player, axe), "axe temper failed");
        helper.assertTrue(bath.tryTemperInWorld(helper.getLevel(), player, pileHammer), "pile hammer temper failed");

        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        PlayerEvent.BreakSpeed swordBreak = new PlayerEvent.BreakSpeed(player, Blocks.STONE.defaultBlockState(),
                10.0F, absBath);
        NeoForge.EVENT_BUS.post(swordBreak);
        helper.assertTrue(Math.abs(swordBreak.getNewSpeed() - 10.0F) < 1e-5F,
                "tempered sword must not boost mining speed, got " + swordBreak.getNewSpeed());

        player.setItemInHand(InteractionHand.MAIN_HAND, helmet);
        PlayerEvent.BreakSpeed helmetBreak = new PlayerEvent.BreakSpeed(player, Blocks.STONE.defaultBlockState(),
                10.0F, absBath);
        NeoForge.EVENT_BUS.post(helmetBreak);
        helper.assertTrue(Math.abs(helmetBreak.getNewSpeed() - 10.0F) < 1e-5F,
                "tempered helmet in hand must not boost mining speed, got " + helmetBreak.getNewSpeed());

        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        PlayerEvent.BreakSpeed pickBreak = new PlayerEvent.BreakSpeed(player, Blocks.STONE.defaultBlockState(),
                10.0F, absBath);
        NeoForge.EVENT_BUS.post(pickBreak);
        helper.assertTrue(Math.abs(pickBreak.getNewSpeed() - 11.5F) < 1e-4F,
                "tempered pickaxe must boost mining speed by 1.15x, got " + pickBreak.getNewSpeed());

        // Tooltip category keys must separate weapon / tool / weapon_tool / armor.
        helper.assertValueEqual("tooltip.molta.forge_tempered.weapon", ForgeTemperEvents.tooltipKeyFor(sword),
                "sword tooltip key");
        helper.assertValueEqual("tooltip.molta.forge_tempered.tool", ForgeTemperEvents.tooltipKeyFor(pickaxe),
                "pickaxe tooltip key");
        helper.assertValueEqual("tooltip.molta.forge_tempered.weapon_tool", ForgeTemperEvents.tooltipKeyFor(axe),
                "axe tooltip key");
        helper.assertValueEqual("tooltip.molta.forge_tempered.weapon_tool", ForgeTemperEvents.tooltipKeyFor(pileHammer),
                "pile hammer tooltip key");
        helper.assertValueEqual("tooltip.molta.forge_tempered.armor", ForgeTemperEvents.tooltipKeyFor(helmet),
                "helmet tooltip key");

        // Stack count > 1 protection: only 1 item is tempered and returned to player inventory.
        Player stackPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stackedTools = new ItemStack(Items.IRON_PICKAXE, 2);
        int fluidBeforeStack = bath.getQuenchFluidAmount();
        helper.assertTrue(bath.tryTemperInWorld(helper.getLevel(), stackPlayer, stackedTools),
                "stacked tool temper should succeed for 1 item");
        helper.assertValueEqual(1, stackedTools.getCount(), "remaining untempered stack count");
        helper.assertTrue(!ForgeTemperEvents.isTempered(stackedTools), "remaining stack must stay untempered");
        helper.assertValueEqual(fluidBeforeStack - ForgeTemperLogic.TEMPER_FLUID_MB, bath.getQuenchFluidAmount(),
                "stacked temper must spend fluid for only 1 item");
        int temperedReturned = 0;
        for (int i = 0; i < stackPlayer.getInventory().getContainerSize(); i++) {
            ItemStack inv = stackPlayer.getInventory().getItem(i);
            if (inv.is(Items.IRON_PICKAXE) && ForgeTemperEvents.isTempered(inv)) {
                temperedReturned += inv.getCount();
            }
        }
        helper.assertValueEqual(1, temperedReturned, "player inventory must receive exactly 1 tempered pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void dronePortProxyRouteCardLinkAndSouthWestPadCenters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Both 2x1x2 footprints fit cleanly inside the 9x9x9 template at distance sqrt(6^2 + 6^2) = 8.49 >= 8.0.
        BlockPos receiverRel = new BlockPos(1, 1, 2);
        BlockPos senderRel = new BlockPos(7, 1, 8);
        BlockPos receiverPos = helper.absolutePos(receiverRel);
        BlockPos senderPos = helper.absolutePos(senderRel);

        BlockState southState = ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState()
                .setValue(SteamDronePortBlock.FACING, Direction.SOUTH);
        BlockState westState = ModBlocks.STEAM_DRONE_PORT.get().defaultBlockState()
                .setValue(SteamDronePortBlock.FACING, Direction.WEST);
        helper.setBlock(receiverRel, southState);
        ModBlocks.STEAM_DRONE_PORT.get().setPlacedBy(level, receiverPos, southState, null, ItemStack.EMPTY);
        helper.setBlock(senderRel, westState);
        ModBlocks.STEAM_DRONE_PORT.get().setPlacedBy(level, senderPos, westState, null, ItemStack.EMPTY);

        // SOUTH facing: right=WEST(-1,0), back=NORTH(0,-1) -> proxy at (-1,0,-1)
        BlockPos receiverProxy = receiverPos.offset(-1, 0, -1);
        // WEST facing: right=NORTH(0,-1), back=EAST(+1,0) -> proxy at (+1,0,-1)
        BlockPos senderProxy = senderPos.offset(1, 0, -1);
        helper.assertTrue(level.getBlockState(receiverProxy).is(ModBlocks.MACHINE_PART.get()),
                "south-facing port proxy missing at " + receiverProxy);
        helper.assertTrue(level.getBlockState(senderProxy).is(ModBlocks.MACHINE_PART.get()),
                "west-facing port proxy missing at " + senderProxy);

        Player player = FakePlayerFactory.getMinecraft(level);
        ItemStack card = new ItemStack(ModItems.DRONE_ROUTE_CARD.get());
        DroneRouteCardItem routeCard = (DroneRouteCardItem) card.getItem();

        // Route card right-click on receiver proxy must skip GUI and save controller pos.
        BlockHitResult recHit = new BlockHitResult(Vec3.atCenterOf(receiverProxy), Direction.UP, receiverProxy, false);
        ItemInteractionResult bypass = level.getBlockState(receiverProxy)
                .useItemOn(card, level, player, InteractionHand.MAIN_HAND, recHit);
        helper.assertTrue(bypass == ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION,
                "proxy must skip default block interaction for route card, got " + bypass);

        player.setShiftKeyDown(false);
        InteractionResult saveRes = routeCard.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, card, recHit));
        helper.assertTrue(saveRes.consumesAction(), "route card save on proxy failed: " + saveRes);
        helper.assertTrue(receiverPos.equals(DroneRouteCardItem.getSavedPos(card)),
                "route card saved wrong pos from proxy: " + DroneRouteCardItem.getSavedPos(card));

        // Sneak right-click on sender proxy must link sender controller to receiver controller.
        BlockHitResult sendHit = new BlockHitResult(Vec3.atCenterOf(senderProxy), Direction.UP, senderProxy, false);
        player.setShiftKeyDown(true);
        InteractionResult linkRes = routeCard.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, card, sendHit));
        player.setShiftKeyDown(false);
        helper.assertTrue(linkRes.consumesAction(), "route card link on proxy failed: " + linkRes);

        SteamDronePortBlockEntity senderPort = (SteamDronePortBlockEntity) level.getBlockEntity(senderPos);
        helper.assertTrue(senderPort != null && receiverPos.equals(senderPort.getTargetPos()),
                "sender port did not link via proxy, target=" + (senderPort == null ? null : senderPort.getTargetPos()));

        // Fluid bucket interaction on proxy must delegate to bucketFluidHandler().
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        ItemInteractionResult bucketRes = level.getBlockState(senderProxy)
                .useItemOn(bucket, level, player, InteractionHand.MAIN_HAND, sendHit);
        helper.assertTrue(bucketRes.consumesAction(), "bucket fill via drone port proxy failed: " + bucketRes);
        helper.assertValueEqual(1000, senderPort.getCargoFluidAmount(),
                "bucket fill via proxy did not fill cargo tank");

        // Verify SOUTH and WEST facing 2x1x2 pad geometric centers on spawn.
        SteamDroneEntity southDrone = SteamDroneEntity.spawnForFlight(level, receiverPos, senderPos,
                List.of(), FluidStack.EMPTY);
        helper.assertTrue(southDrone != null, "failed to spawn drone at SOUTH port");
        double expectedSouthX = receiverPos.getX() + 0.5 - 0.5;
        double expectedSouthZ = receiverPos.getZ() + 0.5 - 0.5;
        helper.assertTrue(Math.abs(southDrone.getX() - expectedSouthX) < 1e-4
                        && Math.abs(southDrone.getY() - (receiverPos.getY() + SteamDroneEntity.LANDING_Y_OFFSET)) < 1e-4
                        && Math.abs(southDrone.getZ() - expectedSouthZ) < 1e-4,
                "SOUTH pad center mismatch: got " + southDrone.position());
        southDrone.discard();

        SteamDroneEntity westDrone = SteamDroneEntity.spawnForFlight(level, senderPos, receiverPos,
                List.of(), FluidStack.EMPTY);
        helper.assertTrue(westDrone != null, "failed to spawn drone at WEST port");
        double expectedWestX = senderPos.getX() + 0.5 + 0.5;
        double expectedWestZ = senderPos.getZ() + 0.5 - 0.5;
        helper.assertTrue(Math.abs(westDrone.getX() - expectedWestX) < 1e-4
                        && Math.abs(westDrone.getY() - (senderPos.getY() + SteamDroneEntity.LANDING_Y_OFFSET)) < 1e-4
                        && Math.abs(westDrone.getZ() - expectedWestZ) < 1e-4,
                "WEST pad center mismatch: got " + westDrone.position());
        westDrone.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void tossInTopOnlyAndMoltenSpoutFoundrySurge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // 1) Steam Crusher (2x2x1): top cells are Y=2; lower cells Y=1 must not suck, infinite-delay items must not suck.
        BlockPos crusherPos = new BlockPos(1, 1, 1);
        BlockState crusherState = ModBlocks.STEAM_CRUSHER.get().defaultBlockState()
                .setValue(SteamCrusherBlock.FACING, Direction.NORTH);
        helper.setBlock(crusherPos, crusherState);
        ModBlocks.STEAM_CRUSHER.get().setPlacedBy(level, helper.absolutePos(crusherPos), crusherState, null, ItemStack.EMPTY);

        BlockPos crusherTopAbs = helper.absolutePos(crusherPos.above());
        ItemEntity topOre = new ItemEntity(level,
                crusherTopAbs.getX() + 0.5, crusherTopAbs.getY() + 1.0, crusherTopAbs.getZ() + 0.5,
                new ItemStack(Items.RAW_IRON, 3));
        topOre.setDeltaMovement(Vec3.ZERO);
        topOre.setNoPickUpDelay();
        level.addFreshEntity(topOre);

        BlockPos crusherTopRightAbs = helper.absolutePos(crusherPos.offset(1, 1, 0));
        ItemEntity displayOre = new ItemEntity(level,
                crusherTopRightAbs.getX() + 0.5, crusherTopRightAbs.getY() + 1.0, crusherTopRightAbs.getZ() + 0.5,
                new ItemStack(Items.RAW_COPPER, 2));
        displayOre.setDeltaMovement(Vec3.ZERO);
        displayOre.setNeverPickUp();
        level.addFreshEntity(displayOre);

        // 2) Crucible Melter (1x2x1): top cell at Y=2 sucks meltable ingot.
        BlockPos melterPos = new BlockPos(4, 1, 1);
        BlockState melterState = ModBlocks.CRUCIBLE_MELTER.get().defaultBlockState()
                .setValue(CrucibleMelterBlock.FACING, Direction.NORTH);
        helper.setBlock(melterPos, melterState);
        ModBlocks.CRUCIBLE_MELTER.get().setPlacedBy(level, helper.absolutePos(melterPos), melterState, null, ItemStack.EMPTY);

        BlockPos melterTopAbs = helper.absolutePos(melterPos.above());
        ItemEntity topIngot = new ItemEntity(level,
                melterTopAbs.getX() + 0.5, melterTopAbs.getY() + 1.0, melterTopAbs.getZ() + 0.5,
                new ItemStack(Items.IRON_INGOT, 2));
        topIngot.setDeltaMovement(Vec3.ZERO);
        topIngot.setNoPickUpDelay();
        level.addFreshEntity(topIngot);

        // Lower-tier (non-top) hover item placed right at controller top Y+0.95 must NOT be sucked.
        BlockPos melterCtrlAbs = helper.absolutePos(melterPos);
        ItemEntity lowerIngot = new ItemEntity(level,
                melterCtrlAbs.getX() + 0.5, melterCtrlAbs.getY() + 0.95, melterCtrlAbs.getZ() + 0.5,
                new ItemStack(Items.GOLD_INGOT, 1));
        lowerIngot.setNoGravity(true);
        lowerIngot.setDeltaMovement(Vec3.ZERO);
        lowerIngot.setNoPickUpDelay();
        level.addFreshEntity(lowerIngot);

        // 3) Molten Spout -> Casting Stamper & Alloy Mixer foundry surge.
        BlockPos stamperPos = new BlockPos(1, 1, 5);
        BlockState stamperState = ModBlocks.CASTING_STAMPER.get().defaultBlockState()
                .setValue(CastingStamperBlock.FACING, Direction.NORTH);
        helper.setBlock(stamperPos, stamperState);
        ModBlocks.CASTING_STAMPER.get().setPlacedBy(level, helper.absolutePos(stamperPos), stamperState, null, ItemStack.EMPTY);
        BlockPos stamperSpoutPos = stamperPos.above(3);
        helper.setBlock(stamperSpoutPos, ModBlocks.MOLTEN_SPOUT.get());
        MoltenSpoutBlockEntity stamperSpout = helper.getBlockEntity(stamperSpoutPos);
        stamperSpout.getTank().fill(new FluidStack(ModFluids.MOLTEN_IRON.get(), 288),
                IFluidHandler.FluidAction.EXECUTE);

        BlockPos mixerPos = new BlockPos(5, 1, 5);
        BlockState mixerState = ModBlocks.ALLOY_MIXER.get().defaultBlockState()
                .setValue(AlloyMixerBlock.FACING, Direction.NORTH);
        helper.setBlock(mixerPos, mixerState);
        ModBlocks.ALLOY_MIXER.get().setPlacedBy(level, helper.absolutePos(mixerPos), mixerState, null, ItemStack.EMPTY);
        BlockPos mixerSpoutPos = mixerPos.offset(1, 3, 0);
        helper.setBlock(mixerSpoutPos, ModBlocks.MOLTEN_SPOUT.get());
        MoltenSpoutBlockEntity mixerSpout = helper.getBlockEntity(mixerSpoutPos);
        mixerSpout.getTank().fill(new FluidStack(ModFluids.MOLTEN_COPPER.get(), 288),
                IFluidHandler.FluidAction.EXECUTE);

        helper.runAfterDelay(25, () -> {
            SteamCrusherBlockEntity crusher = helper.getBlockEntity(crusherPos);
            CrucibleMelterBlockEntity melter = helper.getBlockEntity(melterPos);
            CastingStamperBlockEntity stamper = helper.getBlockEntity(stamperPos);
            AlloyMixerBlockEntity mixer = helper.getBlockEntity(mixerPos);

            helper.assertTrue(crusher.getInventory().getStackInSlot(0).is(Items.RAW_IRON)
                            && crusher.getInventory().getStackInSlot(0).getCount() == 3,
                    "SteamCrusher did not suck top-cell RAW_IRON: " + crusher.getInventory().getStackInSlot(0));
            helper.assertTrue(displayOre.isAlive() && !displayOre.getItem().isEmpty(),
                    "SteamCrusher sucked an item with infinite pickup delay");

            helper.assertTrue(melter.getInventory().getStackInSlot(0).is(Items.IRON_INGOT)
                            && melter.getInventory().getStackInSlot(0).getCount() == 2,
                    "CrucibleMelter did not suck top-cell IRON_INGOT: " + melter.getInventory().getStackInSlot(0));
            helper.assertTrue(lowerIngot.isAlive() && !lowerIngot.getItem().isEmpty(),
                    "CrucibleMelter sucked a lower-cell item instead of top-only");

            helper.assertTrue(stamper.getFoundrySurgeTicks() > 0,
                    "CastingStamper did not receive Foundry Surge from MoltenSpout");
            helper.assertTrue(mixer.getFoundrySurgeTicks() > 0,
                    "AlloyMixer did not receive Foundry Surge from MoltenSpout via proxy");
            helper.succeed();
        });
    }
}
