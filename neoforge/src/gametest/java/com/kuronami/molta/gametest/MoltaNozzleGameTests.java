package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.CopperPipeNozzleBlock;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaNozzleGameTests {

    private static CopperPipeNozzleBlockEntity placeNozzle(GameTestHelper helper, BlockPos pos,
            Direction facing, net.minecraft.world.level.material.Fluid fluid) {
        helper.setBlock(pos, ModBlocks.COPPER_PIPE_NOZZLE.get().defaultBlockState()
                .setValue(CopperPipeNozzleBlock.FACING, facing));
        CopperPipeNozzleBlockEntity nozzle = helper.getBlockEntity(pos);
        nozzle.getTank().fill(new MoltaFluidStack(fluid, CopperPipeNozzleBlockEntity.CAPACITY_MB),
                MoltaFluidHandler.FluidAction.EXECUTE);
        return nozzle;
    }

    private static void placeFloor(GameTestHelper helper) {
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void blazeFuelJetDamagesHostileWithoutIgnitingWood(GameTestHelper helper) {
        placeFloor(helper);
        BlockPos nozzlePos = new BlockPos(1, 2, 2);
        placeNozzle(helper, nozzlePos, Direction.EAST, ModFluids.GEOTHERMAL_FUEL.get());
        LivingEntity spider = helper.spawnWithNoFreeWill(EntityType.SPIDER, new BlockPos(3, 2, 2));
        BlockPos woodPos = new BlockPos(6, 2, 2);
        helper.setBlock(woodPos, Blocks.OAK_PLANKS);
        float maxHealth = spider.getMaxHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(spider.getHealth() < maxHealth || spider.getRemainingFireTicks() > 0,
                    "blaze jet never hit the hostile: health=" + spider.getHealth()
                            + " fire=" + spider.getRemainingFireTicks());
            helper.assertTrue(helper.getBlockState(woodPos).is(Blocks.OAK_PLANKS),
                    "blaze jet replaced the wood block: " + helper.getBlockState(woodPos));
            helper.assertTrue(!helper.getBlockState(woodPos.above()).is(Blocks.FIRE)
                            && !helper.getBlockState(woodPos.below()).is(Blocks.FIRE)
                            && !helper.getBlockState(woodPos.relative(Direction.WEST)).is(Blocks.FIRE),
                    "blaze jet ignited fire next to the wood");
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 300)
    public static void healingMistHealsTamedWolfAndNotZombie(GameTestHelper helper) {
        placeFloor(helper);
        BlockPos nozzlePos = new BlockPos(1, 2, 2);
        placeNozzle(helper, nozzlePos, Direction.EAST, ModFluids.HEALING_MIST.get());
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(3, 2, 2));
        wolf.setTame(true, true);
        float wolfStart = wolf.getMaxHealth() / 2.0F;
        wolf.setHealth(wolfStart);
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        zombie.setInvulnerable(true);
        float zombieStart = zombie.getMaxHealth() / 2.0F;
        zombie.setHealth(zombieStart);
        helper.succeedWhen(() -> {
            helper.assertTrue(wolf.getHealth() > wolfStart,
                    "healing mist never healed the tamed wolf: " + wolf.getHealth()
                            + " from " + wolfStart);
            helper.assertTrue(zombie.getHealth() == zombieStart,
                    "healing mist changed the hostile zombie: " + zombie.getHealth()
                            + " from " + zombieStart);
        });
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void steamUpdraftResetsFallDistanceAndPushesUp(GameTestHelper helper) {
        BlockPos nozzlePos = new BlockPos(2, 2, 2);
        placeNozzle(helper, nozzlePos, Direction.UP, ModFluids.STEAM.get());
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 3, 2));
        pig.fallDistance = 5.0F;
        helper.succeedWhen(() -> helper.assertTrue(
                pig.getDeltaMovement().y > 0.1 && pig.fallDistance == 0.0F,
                "steam updraft did not lift the pig: vy=" + pig.getDeltaMovement().y
                        + " fallDistance=" + pig.fallDistance));
    }
}
