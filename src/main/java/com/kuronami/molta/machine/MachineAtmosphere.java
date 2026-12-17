package com.kuronami.molta.machine;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Living-workshop atmosphere: client-side idle particles for running
 * machines and server-side completion bursts. Client particles come from
 * {@code animateTick} only, so they cost no network traffic; bursts are
 * sent by the server when a process completes.
 */
public final class MachineAtmosphere {
    private MachineAtmosphere() {
    }

    /** Firebox flames and smoke at the front, chimney smoke above, while lit. */
    public static void animateFirebox(Level level, BlockPos pos, Direction facing, RandomSource random,
            boolean lit, double chimneyY) {
        if (!lit) {
            return;
        }
        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;
        double frontX = cx + facing.getStepX() * 0.55;
        double frontZ = cz + facing.getStepZ() * 0.55;
        double sideX = facing.getStepZ() * (random.nextDouble() - 0.5) * 0.3;
        double sideZ = facing.getStepX() * (random.nextDouble() - 0.5) * 0.3;
        double flameY = pos.getY() + 0.35 + random.nextDouble() * 0.2;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.FLAME, frontX + sideX, flameY, frontZ + sideZ,
                    facing.getStepX() * 0.02, 0.03, facing.getStepZ() * 0.02);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, frontX + sideX, flameY + 0.15, frontZ + sideZ,
                    facing.getStepX() * 0.01, 0.04, facing.getStepZ() * 0.01);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    cx + (random.nextDouble() - 0.5) * 0.3, pos.getY() + chimneyY,
                    cz + (random.nextDouble() - 0.5) * 0.3, 0.0, 0.03, 0.0);
        }
    }

    /** Lava sparks and smoke over the crucible mouth while melting or holding molten metal. */
    public static void animateMelter(Level level, BlockPos pos, RandomSource random,
            boolean active, boolean hasMolten) {
        if (!active && !hasMolten) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.38;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.38;
        double y = pos.getY() + 1.85;
        if (random.nextInt(3) == 0) {
            level.addParticle(ModParticles.MOLTEN_DROP.get(), x, y, z,
                    (random.nextDouble() - 0.5) * 0.02, 0.02 + random.nextDouble() * 0.02,
                    (random.nextDouble() - 0.5) * 0.02);
        }
        if (random.nextInt(5) == 0) {
            level.addParticle(ModParticles.EMBER_MOTE.get(), x, y + 0.05, z, 0.0, 0.03, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x, y + 0.05, z, 0.0, 0.03, 0.0);
        }
    }

    /** Thin steam puffs from a running steam machine. */
    public static void animateSteamMachine(Level level, BlockPos pos, RandomSource random,
            boolean active, double yOffset) {
        if (!active || random.nextInt(3) != 0) {
            return;
        }
        level.addParticle(ModParticles.STEAM_WISP.get(),
                pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
                pos.getY() + yOffset,
                pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
                0.0, 0.04, 0.0);
    }

    /** Splash and mist while the ore washer runs. */
    public static void animateWasher(Level level, BlockPos pos, RandomSource random, boolean active) {
        if (!active) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SPLASH, x, pos.getY() + 0.9, z, 0.0, 0.05, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ModParticles.STEAM_WISP.get(), x, pos.getY() + 1.0, z, 0.0, 0.03, 0.0);
        }
    }

    /** Electric sparks and steam while the dynamo runs. */
    public static void animateDynamo(Level level, BlockPos pos, RandomSource random, boolean active) {
        if (!active) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, pos.getY() + 0.8, z,
                    (random.nextDouble() - 0.5) * 0.05, 0.02, (random.nextDouble() - 0.5) * 0.05);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ModParticles.STEAM_WISP.get(), x, pos.getY() + 1.05, z, 0.0, 0.03, 0.0);
        }
    }

    /** A small breath of air at the bellows mouth while it works. */
    public static void animateBellows(Level level, BlockPos pos, Direction facing, RandomSource random,
            boolean working) {
        if (!working || random.nextInt(3) != 0) {
            return;
        }
        level.addParticle(ModParticles.STEAM_JET.get(),
                pos.getX() + 0.5 + facing.getStepX() * 0.65,
                pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 0.2,
                pos.getZ() + 0.5 + facing.getStepZ() * 0.65,
                facing.getStepX() * 0.03, 0.01, facing.getStepZ() * 0.03);
    }

    /** Sparks and steam when a stamp or a forge press stroke completes. */
    public static void burstStampImpact(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.8;
        double z = pos.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.LAVA, x, y, z, 5, 0.3, 0.15, 0.3, 0.15);
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), x, y + 0.1, z, 4, 0.25, 0.1, 0.25, 0.08);
    }

    /** Steam cloud and puff when a quench completes. */
    public static void burstQuenchSteam(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.9;
        double z = pos.getZ() + 0.5;
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), x, y, z, 8, 0.4, 0.15, 0.3, 0.1);
        MoltaSoundCues.playSteamPuff(serverLevel, pos, SoundSource.BLOCKS, 0.40F, 1.25F);
    }

    /** Crit sparks when the smithing hammer strikes a machine. */
    public static void burstHammerSpark(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                5, 0.2, 0.2, 0.2, 0.1);
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                5, 0.2, 0.2, 0.2, 0.1);
    }

    /** Updates a block's LIT property only when it exists and actually changed. */
    public static void syncLitState(ServerLevel serverLevel, BlockPos pos, BlockState state, boolean lit) {
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != lit) {
            serverLevel.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }
}
