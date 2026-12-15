package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.item.HighPressureGrappleItem;
import com.kuronami.molta.item.OverpressureBootsItem;
import com.kuronami.molta.item.SteamBacktankItem;
import com.kuronami.molta.item.SteamGearServer;
import com.kuronami.molta.item.SteamPileHammerItem;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Beta 0.9 endgame rewards: overpressure armor (steam priority, landing
 * shockwave), the steam pile hammer (enemy-only wave + wrench), the
 * high-pressure grapple recast cap and the core automaton upgrade.
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaEndgameRewardsGameTests {

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static Player mockPlayerAt(GameTestHelper helper, Vec3 relative) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 origin = helper.absoluteVec(relative);
        player.setPos(origin.x, origin.y, origin.z);
        return player;
    }

    private static ItemStack chestWithSteam(int steamMb) {
        ItemStack chest = new ItemStack(ModItems.OVERPRESSURE_CHESTPLATE.get());
        SteamBacktankItem.setSteam(chest, steamMb);
        return chest;
    }

    private static <T extends LivingEntity> T spawnMob(GameTestHelper helper, EntityType<T> type, BlockPos relative) {
        T entity = type.create(helper.getLevel());
        helper.assertTrue(entity != null, "failed to create " + type);
        BlockPos pos = helper.absolutePos(relative);
        entity.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamConsumptionPriorityPrefersOverpressureChestOverBacktank(GameTestHelper helper) {
        layFloor(helper);
        Player player = mockPlayerAt(helper, new Vec3(1.5, 2.0, 1.5));
        ItemStack chest = chestWithSteam(60_000);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        ItemStack spareBacktank = new ItemStack(ModItems.STEAM_BACKTANK.get());
        SteamBacktankItem.setSteam(spareBacktank, 1_000);
        player.getInventory().setItem(0, spareBacktank);

        helper.assertTrue(SteamBacktankItem.wornBacktank(player) == chest,
                "worn tank lookup did not prefer the overpressure chestplate");
        helper.assertValueEqual(SteamBacktankItem.capacityOf(chest), 64_000,
                "overpressure chestplate capacity");
        SteamBacktankItem.setSteam(chest, 70_000);
        helper.assertValueEqual(SteamBacktankItem.getSteam(chest), 64_000,
                "overpressure steam must clamp at 64,000 mB");

        helper.assertTrue(SteamBacktankItem.consumeFromPlayer(player, 300),
                "consuming 300 mB from the overpressure chest failed");
        helper.assertValueEqual(SteamBacktankItem.getSteam(chest), 63_700,
                "overpressure chest steam after paying 300 mB");
        helper.assertValueEqual(SteamBacktankItem.getSteam(spareBacktank), 1_000,
                "the spare backtank must not be touched while the chest is worn");

        // The charging stand fills the overpressure chest through the same helpers.
        BlockPos standPos = new BlockPos(4, 2, 4);
        helper.setBlock(standPos, ModBlocks.STEAM_CHARGING_STAND.get());
        SteamChargingStandBlockEntity stand = helper.getBlockEntity(standPos);
        stand.getSteamTank().fill(new FluidStack(ModFluids.STEAM.get(), 4_000),
                IFluidHandler.FluidAction.EXECUTE);
        ItemStack docked = new ItemStack(ModItems.OVERPRESSURE_CHESTPLATE.get());
        stand.setDocked(docked);
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(SteamBacktankItem.getSteam(stand.getDocked()), 2_000,
                    "docked overpressure chest after 10 ticks at 200 mB/tick");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void overpressureBootsLandingShockwaveHitsOnlyEnemies(GameTestHelper helper) {
        layFloor(helper);
        Player player = mockPlayerAt(helper, new Vec3(1.5, 2.0, 1.5));
        ItemStack chest = chestWithSteam(1_000);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.OVERPRESSURE_BOOTS.get()));
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof OverpressureBootsItem,
                "boots were not equipped");

        Zombie zombie = spawnMob(helper, EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        Villager villager = spawnMob(helper, EntityType.VILLAGER, new BlockPos(3, 2, 2));
        SteamAutomatonEntity automaton = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        BlockPos automatonPos = helper.absolutePos(new BlockPos(3, 2, 0));
        automaton.moveTo(automatonPos.getX() + 0.5, automatonPos.getY(), automatonPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(automaton);
        float automatonFullHealth = automaton.getHealth();

        LivingFallEvent event = new LivingFallEvent(player, 8.0F, 1.0F);
        SteamGearServer.onLivingFall(event);

        helper.assertValueEqual(event.getDamageMultiplier(), 0.0F,
                "overpressure boots did not fully cancel fall damage");
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(),
                "zombie took no shockwave damage: " + zombie.getHealth());
        helper.assertValueEqual(villager.getHealth(), villager.getMaxHealth(),
                "villager was hurt by the shockwave");
        helper.assertValueEqual(automaton.getHealth(), automatonFullHealth,
                "steam automaton was hurt by the shockwave");
        helper.assertValueEqual(SteamBacktankItem.getSteam(chest), 800,
                "shockwave did not spend 200 mB");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void pileHammerShockwaveHitsOnlyEnemiesAndActsAsWrench(GameTestHelper helper) {
        layFloor(helper);
        Player player = mockPlayerAt(helper, new Vec3(1.5, 2.0, 1.5));
        player.setYRot(-90.0F);
        player.setYHeadRot(-90.0F);
        player.setXRot(0.0F);
        ItemStack chest = chestWithSteam(1_000);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        ItemStack hammerStack = new ItemStack(ModItems.STEAM_PILE_HAMMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hammerStack);

        Zombie zombie = spawnMob(helper, EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        Villager villager = spawnMob(helper, EntityType.VILLAGER, new BlockPos(4, 2, 3));
        SteamAutomatonEntity automaton = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        BlockPos automatonPos = helper.absolutePos(new BlockPos(4, 2, 1));
        automaton.moveTo(automatonPos.getX() + 0.5, automatonPos.getY(), automatonPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(automaton);
        float automatonFullHealth = automaton.getHealth();

        SteamPileHammerItem hammer = (SteamPileHammerItem) hammerStack.getItem();
        int timeLeft = hammer.getUseDuration(hammerStack, player) - 10;
        hammer.releaseUsing(hammerStack, helper.getLevel(), player, timeLeft);

        helper.assertValueEqual(SteamBacktankItem.getSteam(chest), 700,
                "pile shockwave did not spend 300 mB");
        helper.assertTrue(player.getCooldowns().isOnCooldown(hammer),
                "pile hammer is not on cooldown after the shockwave");
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(),
                "zombie took no pile shockwave damage: " + zombie.getHealth());
        helper.assertValueEqual(villager.getHealth(), villager.getMaxHealth(),
                "villager was hurt by the pile shockwave");
        helper.assertValueEqual(automaton.getHealth(), automatonFullHealth,
                "steam automaton was hurt by the pile shockwave");

        // The same hammer turns a wrenchable valve.
        BlockPos valveRelative = new BlockPos(5, 2, 5);
        helper.setBlock(valveRelative, ModBlocks.COPPER_VALVE.get());
        BlockPos valveAbsolute = helper.absolutePos(valveRelative);
        boolean openBefore = helper.getBlockState(valveRelative)
                .getValue(com.kuronami.molta.registry.block.CopperValveBlock.OPEN);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(valveAbsolute), Direction.UP, valveAbsolute, false);
        InteractionResult wrenchResult = hammerStack.getItem().useOn(
                new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(wrenchResult.consumesAction(), "pile hammer useOn did not consume");
        boolean openAfter = helper.getBlockState(valveRelative)
                .getValue(com.kuronami.molta.registry.block.CopperValveBlock.OPEN);
        helper.assertTrue(openAfter != openBefore, "pile hammer did not toggle the copper valve");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void highPressureGrappleEnforcesTwoAirRecastCapAndResetsOnGround(GameTestHelper helper) {
        layFloor(helper);
        Player player = mockPlayerAt(helper, new Vec3(1.5, 2.0, 1.5));

        player.setOnGround(true);
        helper.assertTrue(HighPressureGrappleItem.tryUseAirRecast(player),
                "ground recast was refused");
        helper.assertValueEqual(HighPressureGrappleItem.airRecastsUsed(player), 0,
                "a ground recast must reset the counter");

        player.setOnGround(false);
        helper.assertTrue(HighPressureGrappleItem.tryUseAirRecast(player), "first air recast refused");
        helper.assertValueEqual(HighPressureGrappleItem.airRecastsUsed(player), 1, "after first air recast");
        helper.assertTrue(HighPressureGrappleItem.tryUseAirRecast(player), "second air recast refused");
        helper.assertValueEqual(HighPressureGrappleItem.airRecastsUsed(player), 2, "after second air recast");
        helper.assertFalse(HighPressureGrappleItem.tryUseAirRecast(player),
                "third air recast must be refused");
        helper.assertValueEqual(HighPressureGrappleItem.airRecastsUsed(player), 2,
                "a refused recast must not spend a charge");

        // Landing alone (the server tick, not a new shot) refills the recasts.
        player.setOnGround(true);
        SteamGearServer.onPlayerTick(new PlayerTickEvent.Post(player));
        helper.assertValueEqual(HighPressureGrappleItem.airRecastsUsed(player), 0,
                "landing tick did not reset the air recast counter");

        player.setOnGround(false);
        helper.assertTrue(HighPressureGrappleItem.tryUseAirRecast(player),
                "recast was not allowed again after landing");
        helper.assertValueEqual(HighPressureGrappleItem.airRecastsUsed(player), 1,
                "after landing and one new air recast");

        // A real shot at a wall costs 120 mB and pulls the player.
        helper.setBlock(new BlockPos(6, 2, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 3, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 4, 2), Blocks.STONE);
        Player shooter = mockPlayerAt(helper, new Vec3(1.5, 2.0, 2.5));
        shooter.setYRot(-90.0F);
        shooter.setYHeadRot(-90.0F);
        shooter.setXRot(0.0F);
        shooter.setOnGround(true);
        ItemStack chest = chestWithSteam(1_000);
        shooter.setItemSlot(EquipmentSlot.CHEST, chest);
        ItemStack grapple = new ItemStack(ModItems.HIGH_PRESSURE_GRAPPLE.get());
        shooter.setItemInHand(InteractionHand.MAIN_HAND, grapple);
        InteractionResult result = grapple.getItem().use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND)
                .getResult();
        helper.assertTrue(result == InteractionResult.SUCCESS, "grapple Mk.II shot did not succeed");
        helper.assertValueEqual(SteamBacktankItem.getSteam(chest), 880,
                "grapple Mk.II did not spend 120 mB");
        helper.assertTrue(shooter.getDeltaMovement().x > 0.5,
                "grapple Mk.II did not pull the player east: " + shooter.getDeltaMovement());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void coreAutomatonUpgradeRaisesCapacityTo12000AndDropsOnPickup(GameTestHelper helper) {
        layFloor(helper);
        SteamAutomatonEntity automaton = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        BlockPos automatonPos = helper.absolutePos(new BlockPos(2, 2, 2));
        automaton.moveTo(automatonPos.getX() + 0.5, automatonPos.getY(), automatonPos.getZ() + 0.5);
        automaton.setPlayerCreated(true);
        helper.getLevel().addFreshEntity(automaton);
        float baseSpeed = (float) automaton.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
        int workPercent = com.kuronami.molta.config.MoltaConfig.automatonWorkSpeedPercent();
        int baseWorkDelay = automaton.effectiveWorkDelay(200);
        helper.assertValueEqual(baseWorkDelay,
                com.kuronami.molta.config.MoltaConfig.scaleWorkInterval(200, workPercent),
                "base work delay must follow the configured work speed");

        Player player = mockPlayerAt(helper, new Vec3(4.5, 2.0, 2.5));
        ItemStack upgrade = new ItemStack(ModItems.CORE_AUTOMATON_UPGRADE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, upgrade);
        InteractionResult applied = automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(applied.consumesAction(), "core upgrade interaction did not consume");
        helper.assertTrue(automaton.isCoreUpgraded(), "automaton was not upgraded");
        helper.assertValueEqual(upgrade.getCount(), 0, "core upgrade item was not consumed");
        helper.assertValueEqual(automaton.getMaxSteamMb(), 12_000, "upgraded steam capacity");
        automaton.setSteamMb(20_000);
        helper.assertValueEqual(automaton.getSteamMb(), 12_000, "steam must clamp at the upgraded capacity");
        float upgradedSpeed = (float) automaton.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
        helper.assertTrue(Math.abs(upgradedSpeed - baseSpeed * 1.45F) < 1.0E-4F,
                "movement speed not multiplied by 1.45: " + baseSpeed + " -> " + upgradedSpeed);
        // The 2.0x work speed lives in goal intervals only: navigation keeps
        // its plain base speed so movement is not multiplied twice.
        helper.assertTrue(Math.abs(automaton.getWorkSpeedMultiplier()
                        - 2.0D * workPercent / 100.0D) < 1.0E-6D,
                "work speed multiplier must be 2.0x the config: " + automaton.getWorkSpeedMultiplier());
        int upgradedWorkDelay = automaton.effectiveWorkDelay(200);
        helper.assertTrue(upgradedWorkDelay * 2 >= baseWorkDelay - 1
                        && upgradedWorkDelay * 2 <= baseWorkDelay + 1,
                "core upgrade must halve the work delay: " + baseWorkDelay + " -> " + upgradedWorkDelay);

        // Hammer pickup returns exactly one upgrade core.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        player.setShiftKeyDown(true);
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.isRemoved(), "automaton was not discarded on recovery");
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(automatonPos).inflate(3.0));
        long upgradeDrops = drops.stream()
                .filter(entity -> entity.getItem().is(ModItems.CORE_AUTOMATON_UPGRADE.get()))
                .mapToLong(entity -> entity.getItem().getCount())
                .sum();
        helper.assertValueEqual(upgradeDrops, 1L, "upgrade core drop count on pickup");

        // All seven core-forging reward recipes load.
        Set<String> recipePaths = new HashSet<>();
        for (var holder : helper.getLevel().getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get())) {
            recipePaths.add(holder.id().getPath());
        }
        for (String name : List.of("overpressure_goggles_helmet", "overpressure_chestplate",
                "overpressure_leggings", "overpressure_boots", "steam_pile_hammer",
                "high_pressure_grapple", "core_automaton_upgrade")) {
            helper.assertTrue(recipePaths.contains("core_forging/" + name),
                    "missing core_forging recipe: " + name + " (loaded: " + recipePaths + ")");
        }
        helper.succeed();
    }
}
