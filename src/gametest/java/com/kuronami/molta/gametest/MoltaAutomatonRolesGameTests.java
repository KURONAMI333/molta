package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.item.PortableSteamBoilerItem;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.menu.SteamAutomatonMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaAutomatonRolesGameTests {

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

    private static void assertNear(GameTestHelper helper, double actual, double expected, String message) {
        helper.assertTrue(Math.abs(actual - expected) < 1.0E-4D,
                message + ": expected=" + expected + " actual=" + actual);
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void automatonTankBucklerTauntsAndReducesAttack(GameTestHelper helper) {
        layFloor(helper, 11);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 5));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "failed to create zombie");
        BlockPos zombiePos = helper.absolutePos(new BlockPos(6, 1, 5));
        zombie.moveTo(zombiePos.getX() + 0.5, zombiePos.getY(), zombiePos.getZ() + 0.5, 0.0F, 0.0F);
        zombie.setNoAi(true);
        zombie.setTarget(player);
        helper.getLevel().addFreshEntity(zombie);

        var loadout = automaton.getLoadout();
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_SHIELD,
                new ItemStack(ModItems.TANTALUM_BUCKLER.get()));
        assertNear(helper, automaton.getAttributeValue(Attributes.MAX_HEALTH), 90.0D, "buckler max health");
        assertNear(helper, automaton.getAttributeValue(Attributes.ARMOR), 14.0D, "buckler armor");
        assertNear(helper, automaton.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 1.0D,
                "buckler knockback resistance");
        assertNear(helper, automaton.getAttributeValue(Attributes.ATTACK_DAMAGE), 6.0D, "buckler attack penalty");
        helper.assertTrue(automaton.hasBrassBuckler(), "buckler should be flagged as fitted");

        helper.runAfterDelay(25, () -> {
            helper.assertTrue(zombie.getTarget() == automaton,
                    "buckler did not taunt nearby zombie onto the automaton");
            loadout.setStackInSlot(SteamAutomatonEntity.SLOT_SHIELD, new ItemStack(Items.SHIELD));
            assertNear(helper, automaton.getAttributeValue(Attributes.ARMOR), 11.0D, "vanilla shield armor");
            assertNear(helper, automaton.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.9D,
                    "vanilla shield knockback resistance");
            assertNear(helper, automaton.getAttributeValue(Attributes.MAX_HEALTH), 60.0D,
                    "shield swap restores base health");
            assertNear(helper, automaton.getAttributeValue(Attributes.ATTACK_DAMAGE), 8.0D,
                    "vanilla shield keeps base attack");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void automatonNozzlePushesCreeperSafely(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(2, 1, 2));
        automaton.setBehaviorMode(SteamAutomatonEntity.BehaviorMode.GUARD);
        automaton.getLoadout().setStackInSlot(SteamAutomatonEntity.SLOT_WEAPON,
                new ItemStack(ModItems.HANDHELD_NOZZLE.get()));
        automaton.setSteamMb(2_000);

        Creeper creeper = EntityType.CREEPER.create(helper.getLevel());
        helper.assertTrue(creeper != null, "failed to create creeper");
        BlockPos creeperPos = helper.absolutePos(new BlockPos(7, 1, 6));
        creeper.moveTo(creeperPos.getX() + 0.5, creeperPos.getY(), creeperPos.getZ() + 0.5, 0.0F, 0.0F);
        creeper.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        helper.getLevel().addFreshEntity(creeper);

        double startX = creeper.getX();
        int steamBefore = automaton.getSteamMb();
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(creeper.isAlive(), "creeper must survive the nozzle push");
            helper.assertTrue(creeper.getX() > startX + 0.1D,
                    "creeper was not pushed away from 6m: start=" + startX + " now=" + creeper.getX()
                            + " delta=" + creeper.getDeltaMovement()
                            + " steam=" + automaton.getSteamMb() + "/" + steamBefore);
            helper.assertTrue(automaton.getSteamMb() < steamBefore,
                    "nozzle jet must consume steam: before=" + steamBefore + " now=" + automaton.getSteamMb());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void automatonBrokenDormancyPreventsPermanentLossAndRepairs(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        automaton.setOwnerUuid(player.getUUID());
        automaton.setPlayerCreated(true);
        automaton.setSteamMb(2_000);

        boolean hit = automaton.hurt(helper.getLevel().damageSources().generic(), 500.0F);
        helper.assertTrue(hit, "lethal hit should register as broken dormancy");
        helper.assertTrue(automaton.isAlive() && !automaton.isDeadOrDying(),
                "owned automaton must not die when breaking");
        helper.assertTrue(automaton.isBrokenDormant(), "broken dormant flag was not set");
        assertNear(helper, automaton.getHealth(), 1.0D, "broken health");
        helper.assertTrue(automaton.getSteamMb() == 0, "broken steam should be zero");
        helper.assertTrue(automaton.isDormant(), "broken automaton should be dormant");

        helper.assertTrue(!automaton.hurt(helper.getLevel().damageSources().generic(), 50.0F),
                "broken automaton must be invulnerable while dormant");
        helper.assertTrue(automaton.isAlive() && automaton.isBrokenDormant(),
                "broken automaton took further damage or died");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT));
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!automaton.isBrokenDormant(), "repair did not clear broken dormancy");
        helper.assertTrue(!automaton.isDormant(), "repair did not wake the automaton");
        assertNear(helper, automaton.getHealth(), automaton.getMaxHealth() * 0.5D, "repair restores half health");
        helper.assertTrue(automaton.getSteamMb() == SteamAutomatonEntity.EMERGENCY_STEAM_MB,
                "repair steam wrong: " + automaton.getSteamMb());
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(),
                "repair should consume the ingot");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void automatonModulesAndCorePickupPreserveLoadout(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        automaton.setOwnerUuid(player.getUUID());
        automaton.setPlayerCreated(true);

        var loadout = automaton.getLoadout();
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_WEAPON, new ItemStack(Items.IRON_SWORD));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_SHIELD,
                new ItemStack(ModItems.TANTALUM_BUCKLER.get()));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_FUEL, new ItemStack(Items.COAL, 8));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START,
                new ItemStack(ModItems.STEAM_SAVER_VALVE.get()));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START + 1,
                new ItemStack(ModItems.COOLING_JACKET.get()));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START + 2,
                new ItemStack(ModItems.AUTO_EJECT_GEAR.get()));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_SATCHEL_START, new ItemStack(Items.COBBLESTONE, 10));
        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_SATCHEL_START + 1, new ItemStack(Items.IRON_INGOT, 5));

        helper.assertTrue(!loadout.isItemValid(SteamAutomatonEntity.SLOT_SATCHEL_START + 2,
                new ItemStack(Items.SHULKER_BOX)), "shulker boxes must not fit the satchel");
        assertNear(helper, automaton.getAttributeValue(Attributes.ARMOR), 14.0D, "buckler armor");
        assertNear(helper, automaton.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.25D * 1.12D,
                "auto eject gear speed bonus");
        helper.assertTrue(automaton.fireImmune(), "cooling jacket should grant fire immunity");
        automaton.setSteamMb(4_000);
        int spent = automaton.consumeSteamMb(60);
        helper.assertTrue(spent == 45, "steam saver valve discount wrong: spent=" + spent);

        loadout.setStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START + 2,
                new ItemStack(ModItems.CORE_AUTOMATON_UPGRADE.get()));
        helper.assertTrue(automaton.isCoreUpgraded(), "core upgrade module was not recognized");
        helper.assertTrue(automaton.getMaxSteamMb() == 8_000,
                "core upgrade should double steam capacity: " + automaton.getMaxSteamMb());
        assertNear(helper, automaton.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.25D,
                "removing auto eject gear restores base speed");

        automaton.setBehaviorMode(SteamAutomatonEntity.BehaviorMode.FOLLOW);
        automaton.addSteamMb(500);
        automaton.setHealth(40.0F);
        int steamBefore = automaton.getSteamMb();

        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.isRemoved(), "sneak hammer pickup should recover the automaton");

        ItemStack core = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.is(ModItems.STEAM_AUTOMATON_CORE.get())) {
                core = candidate;
                break;
            }
        }
        helper.assertTrue(!core.isEmpty(), "recovered core missing from player inventory");
        var custom = core.get(DataComponents.CUSTOM_DATA);
        helper.assertTrue(custom != null, "recovered core has no snapshot data");
        CompoundTag snapshot = custom.copyTag().getCompound(SteamAutomatonEntity.CORE_SNAPSHOT_KEY);
        helper.assertTrue(!snapshot.isEmpty(), "recovered core snapshot is empty");

        SteamAutomatonEntity restored = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(restored != null, "failed to create restored automaton");
        restored.readCoreSnapshot(snapshot);
        var restoredLoadout = restored.getLoadout();
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_WEAPON).is(Items.IRON_SWORD),
                "weapon not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_SHIELD)
                .is(ModItems.TANTALUM_BUCKLER.get()), "shield not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_FUEL).is(Items.COAL)
                && restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_FUEL).getCount() == 8,
                "fuel not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START)
                .is(ModItems.STEAM_SAVER_VALVE.get()), "valve module not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START + 1)
                .is(ModItems.COOLING_JACKET.get()), "cooling jacket not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_MODULE_START + 2)
                .is(ModItems.CORE_AUTOMATON_UPGRADE.get()), "core upgrade not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_SATCHEL_START)
                .getCount() == 10, "satchel stack count not restored");
        helper.assertTrue(restoredLoadout.getStackInSlot(SteamAutomatonEntity.SLOT_SATCHEL_START + 1)
                .is(Items.IRON_INGOT), "satchel item not restored");
        helper.assertTrue(restored.getBehaviorMode() == SteamAutomatonEntity.BehaviorMode.FOLLOW,
                "behavior mode not restored: " + restored.getBehaviorMode());
        helper.assertTrue(restored.getSteamMb() == steamBefore,
                "steam not restored: " + restored.getSteamMb() + " expected " + steamBefore);
        assertNear(helper, restored.getHealth(), 40.0D, "health not restored");
        helper.assertTrue(player.getUUID().equals(restored.getOwnerUuid()), "owner not restored");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void nonOwnerCannotRecoverChangeModeOrUseMenu(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        automaton.setOwnerUuid(owner.getUUID());
        automaton.setPlayerCreated(true);
        owner.moveTo(automaton.getX(), automaton.getY(), automaton.getZ());
        stranger.moveTo(automaton.getX(), automaton.getY(), automaton.getZ());

        stranger.setShiftKeyDown(true);
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        automaton.mobInteract(stranger, InteractionHand.MAIN_HAND);
        helper.assertTrue(!automaton.isRemoved(), "non-owner recovered the automaton with the hammer");

        stranger.setShiftKeyDown(false);
        SteamAutomatonEntity.BehaviorMode before = automaton.getBehaviorMode();
        automaton.mobInteract(stranger, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.getBehaviorMode() == before,
                "non-owner changed the behavior mode: " + before + " -> " + automaton.getBehaviorMode());

        SteamAutomatonMenu strangerMenu = new SteamAutomatonMenu(0, stranger.getInventory(), automaton);
        helper.assertTrue(!strangerMenu.stillValid(stranger), "menu accepted a non-owner as valid");
        helper.assertTrue(!strangerMenu.clickMenuButton(stranger, SteamAutomatonMenu.BUTTON_CYCLE_MODE),
                "non-owner cycled the mode through the menu");
        helper.assertTrue(automaton.getBehaviorMode() == before, "menu click changed the mode for a non-owner");

        SteamAutomatonMenu ownerMenu = new SteamAutomatonMenu(1, owner.getInventory(), automaton);
        helper.assertTrue(ownerMenu.stillValid(owner), "owner menu was rejected");
        helper.assertTrue(ownerMenu.clickMenuButton(owner, SteamAutomatonMenu.BUTTON_CYCLE_MODE),
                "owner could not cycle the mode through the menu");
        helper.assertTrue(automaton.getBehaviorMode() == before.next(), "owner click did not cycle the mode");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void recoveredCoreCannotEnterAnotherAutomatonSatchel(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity source = spawnAutomaton(helper, new BlockPos(3, 1, 4));
        SteamAutomatonEntity other = spawnAutomaton(helper, new BlockPos(5, 1, 4));
        ItemStack core = source.createRecoveredCoreStack();
        helper.assertTrue(core.is(ModItems.STEAM_AUTOMATON_CORE.get()), "recovered core is not a core item");
        helper.assertTrue(!core.canFitInsideContainerItems(), "core item must refuse container storage");
        helper.assertTrue(!other.getLoadout().isItemValid(SteamAutomatonEntity.SLOT_SATCHEL_START, core),
                "core item was accepted into another automaton's satchel");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void brokenDormantAutomatonDiesToKill(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        automaton.setOwnerUuid(player.getUUID());
        automaton.setSteamMb(2_000);
        helper.assertTrue(automaton.hurt(helper.getLevel().damageSources().generic(), 500.0F),
                "lethal hit should register as broken dormancy");
        helper.assertTrue(automaton.isBrokenDormant(), "broken dormant flag was not set");
        automaton.kill();
        helper.assertTrue(automaton.isRemoved() || automaton.isDeadOrDying(),
                "kill() could not remove a broken dormant automaton");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void portableBoilerRefuelsThroughMobInteract(GameTestHelper helper) {
        layFloor(helper, 9);
        SteamAutomatonEntity automaton = spawnAutomaton(helper, new BlockPos(4, 1, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        automaton.setOwnerUuid(player.getUUID());
        automaton.setSteamMb(1_000);
        automaton.setDormant(false);
        player.moveTo(automaton.getX(), automaton.getY(), automaton.getZ());

        ItemStack boiler = new ItemStack(ModItems.PORTABLE_STEAM_BOILER.get());
        PortableSteamBoilerItem.setSteamMb(boiler, 2_000);
        player.setItemInHand(InteractionHand.MAIN_HAND, boiler);
        int before = automaton.getSteamMb();

        InteractionResult result = player.interactOn(automaton, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction(), "boiler interaction was not consumed: " + result);
        helper.assertTrue(automaton.getSteamMb() > before,
                "boiler did not refuel the automaton: before=" + before + " after=" + automaton.getSteamMb());
        helper.succeed();
    }
}
