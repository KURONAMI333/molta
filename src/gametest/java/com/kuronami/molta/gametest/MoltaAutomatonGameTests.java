package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaAutomatonGameTests {

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void automatonCoreSpawnsAndTogglesGuardAndRecovers(GameTestHelper helper) {
        layFloor(helper);
        BlockPos clicked = helper.absolutePos(new BlockPos(2, 0, 2));
        BlockPos expectedHome = clicked.relative(Direction.UP);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack core = new ItemStack(ModItems.STEAM_AUTOMATON_CORE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, core);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        var result = core.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(result.consumesAction(), "core useOn did not consume");
        helper.assertTrue(core.getCount() == 0, "core was not consumed in survival: " + core.getCount());

        var automatons = helper.getLevel().getEntitiesOfClass(SteamAutomatonEntity.class,
                new AABB(expectedHome).inflate(3.0));
        helper.assertTrue(automatons.size() == 1, "automaton was not spawned: " + automatons.size());
        SteamAutomatonEntity automaton = automatons.get(0);
        helper.assertTrue(automaton.isPlayerCreated(), "player-created flag is not set");
        helper.assertTrue(automaton.isPersistenceRequired(), "player-created automaton must not despawn");
        helper.assertTrue(automaton.getHomePos().isPresent(), "home position is not set");
        helper.assertTrue(automaton.getHomePos().get().equals(expectedHome),
                "home position mismatch: " + automaton.getHomePos().get());

        // Coal repairs the automaton and is consumed.
        automaton.setHealth(30.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 2));
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.getHealth() == 45.0F, "coal heal failed: " + automaton.getHealth());
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1,
                "coal was not consumed: " + player.getItemInHand(InteractionHand.MAIN_HAND).getCount());

        // Hammer toggles guard mode.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SMITHING_HAMMER.get()));
        boolean before = automaton.isGuarding();
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.isGuarding() != before, "hammer did not toggle guarding");

        // Sneak + hammer recovers the core.
        player.setShiftKeyDown(true);
        automaton.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(automaton.isRemoved(), "automaton was not discarded on recovery");
        helper.assertTrue(player.getInventory().contains(new ItemStack(ModItems.STEAM_AUTOMATON_CORE.get())),
                "core was not returned to the player");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 400)
    public static void automatonAttacksNearbyHostileMob(GameTestHelper helper) {
        layFloor(helper);

        SteamAutomatonEntity automaton = ModEntities.STEAM_AUTOMATON.get().create(helper.getLevel());
        helper.assertTrue(automaton != null, "failed to create steam automaton");
        BlockPos automatonPos = helper.absolutePos(new BlockPos(1, 1, 2));
        automaton.moveTo(automatonPos.getX() + 0.5, automatonPos.getY(), automatonPos.getZ() + 0.5);
        automaton.setHomePos(automatonPos);
        helper.getLevel().addFreshEntity(automaton);

        LivingEntity husk = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(husk != null, "failed to create husk");
        BlockPos huskPos = helper.absolutePos(new BlockPos(3, 1, 2));
        husk.moveTo(huskPos.getX() + 0.5, huskPos.getY(), huskPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(husk);
        float huskFullHealth = husk.getHealth();

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(automaton.getTarget() == husk || husk.getHealth() < huskFullHealth
                            || husk.isRemoved() || !husk.isAlive(),
                    "automaton did not target the husk: target=" + automaton.getTarget());
            helper.runAfterDelay(160, () -> {
                helper.assertTrue(husk.isRemoved() || !husk.isAlive() || husk.getHealth() < huskFullHealth,
                        "husk took no damage: " + husk.getHealth());
                helper.succeed();
            });
        });
    }
}
