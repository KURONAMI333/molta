package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaParticlesAndSoundsGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void customParticlesRegisteredAndSendable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.assertTrue(ModParticles.STEAM_JET.isBound(), "steam_jet not bound");
        helper.assertTrue(ModParticles.STEAM_WISP.isBound(), "steam_wisp not bound");
        helper.assertTrue(ModParticles.FORGE_SPARK.isBound(), "forge_spark not bound");
        helper.assertTrue(ModParticles.MOLTEN_DROP.isBound(), "molten_drop not bound");
        helper.assertTrue(ModParticles.PRESSURE_RING.isBound(), "pressure_ring not bound");
        helper.assertTrue(ModParticles.EMBER_MOTE.isBound(), "ember_mote not bound");
        assertParticleRegistered(helper, "steam_jet");
        assertParticleRegistered(helper, "steam_wisp");
        assertParticleRegistered(helper, "forge_spark");
        assertParticleRegistered(helper, "molten_drop");
        assertParticleRegistered(helper, "pressure_ring");
        assertParticleRegistered(helper, "ember_mote");
        sendAll(level, pos);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 200)
    public static void newSoundsRegistered(GameTestHelper helper) {
        helper.assertTrue(ModSounds.TUBE_WHOOSH.isBound(), "tube_whoosh not bound");
        helper.assertTrue(ModSounds.RELIEF_HISS.isBound(), "relief_hiss not bound");
        helper.assertTrue(ModSounds.AUTOMATON_CHARGE.isBound(), "automaton_charge not bound");
        helper.assertTrue(ModSounds.AUTOMATON_SHOVEL.isBound(), "automaton_shovel not bound");
        helper.assertTrue(ModSounds.OVERPRESSURE_VENT.isBound(), "overpressure_vent not bound");
        helper.assertTrue(ModSounds.SHOCKWAVE_BLAST.isBound(), "shockwave_blast not bound");
        assertSoundRegistered(helper, "tube_whoosh");
        assertSoundRegistered(helper, "relief_hiss");
        assertSoundRegistered(helper, "automaton_charge");
        assertSoundRegistered(helper, "automaton_shovel");
        assertSoundRegistered(helper, "overpressure_vent");
        assertSoundRegistered(helper, "shockwave_blast");
        helper.succeed();
    }

    private static void assertParticleRegistered(GameTestHelper helper, String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Molta.MODID, path);
        helper.assertTrue(BuiltInRegistries.PARTICLE_TYPE.containsKey(id),
                "particle type missing from registry: " + id);
    }

    private static void assertSoundRegistered(GameTestHelper helper, String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Molta.MODID, path);
        helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(id),
                "sound event missing from registry: " + id);
    }

    private static void sendAll(ServerLevel level, BlockPos pos) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        level.sendParticles(ModParticles.STEAM_JET.get(), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ModParticles.STEAM_WISP.get(), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ModParticles.FORGE_SPARK.get(), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ModParticles.MOLTEN_DROP.get(), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ModParticles.PRESSURE_RING.get(), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        SimpleParticleType ember = ModParticles.EMBER_MOTE.get();
        level.sendParticles(ember, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
    }
}
