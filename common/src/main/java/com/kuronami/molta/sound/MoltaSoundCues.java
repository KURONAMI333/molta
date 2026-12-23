package com.kuronami.molta.sound;

import com.kuronami.molta.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Molta's sound cues on top of {@link SoundKit}.
 *
 * <p>Tier 1 cues combine the main event with its {@code *_layer} events through
 * {@link SoundKit#playLayered}. Tier 2 one-shots apply runtime pitch jitter and share a
 * {@link SoundKit.CooldownTracker} gate so a row of identical machines never fires in the
 * same tick. Server-side rules stay in {@link SoundKit}; the only local cue is the tube whose
 * travel the client already tracks in full.
 */
public final class MoltaSoundCues {

    private static final SoundKit.CooldownTracker BELLOWS_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker HAMMER_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker STAMPER_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker ROLLER_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker DOOR_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker STEAM_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker HISS_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker VENT_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker WHISTLE_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker MOLTEN_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker GRAPPLE_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker SONAR_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker SHOCKWAVE_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker ANCHOR_COOLDOWN = new SoundKit.CooldownTracker();
    private static final SoundKit.CooldownTracker STEAM_OPEN_JET_COOLDOWN =
            new SoundKit.CooldownTracker();

    private MoltaSoundCues() {
    }

    /** Forgets every per-block and per-group cooldown (call when the server stops). */
    public static void clearCooldowns() {
        BELLOWS_COOLDOWN.clear();
        HAMMER_COOLDOWN.clear();
        STAMPER_COOLDOWN.clear();
        ROLLER_COOLDOWN.clear();
        DOOR_COOLDOWN.clear();
        STEAM_COOLDOWN.clear();
        HISS_COOLDOWN.clear();
        VENT_COOLDOWN.clear();
        WHISTLE_COOLDOWN.clear();
        MOLTEN_COOLDOWN.clear();
        GRAPPLE_COOLDOWN.clear();
        SONAR_COOLDOWN.clear();
        SHOCKWAVE_COOLDOWN.clear();
        ANCHOR_COOLDOWN.clear();
        STEAM_OPEN_JET_COOLDOWN.clear();
    }

    // -- Tier 1 layered cues -------------------------------------------------

    /** Valve turn cue using the standard block volume and source. */
    public static void playValveTurn(Level level, BlockPos pos) {
        playValveTurn(level, pos, 1.0F);
    }

    /** Valve turn cue whose pitch follows the valve opening stage. */
    public static void playValveTurn(Level level, BlockPos pos, float basePitch) {
        playValveTurn(level, pos, SoundSource.BLOCKS, 0.40F, basePitch);
    }

    public static void playValveTurn(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (level.isClientSide()) {
            return;
        }
        SoundKit.playLayered(level, pos, source, volume, pitchCenter, SoundKit.SPREAD_MECHANISM,
                List.of(
                        new SoundKit.Layer(ModSounds.VALVE_TURN.get(), 0),
                        new SoundKit.Layer(ModSounds.VALVE_TURN_LAYER.get(), 0),
                        new SoundKit.Layer(ModSounds.VALVE_TURN_LAYER2.get(), 1)));
    }

    public static void playDeployExtend(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (level.isClientSide()) {
            return;
        }
        SoundKit.playLayered(level, pos, source, volume, pitchCenter, SoundKit.SPREAD_MECHANISM,
                List.of(
                        new SoundKit.Layer(ModSounds.DEPLOY_EXTEND.get(), 0),
                        new SoundKit.Layer(ModSounds.DEPLOY_EXTEND_LAYER.get(), 1)));
    }

    public static void playDeployLock(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (level.isClientSide()) {
            return;
        }
        SoundKit.playLayered(level, pos, source, volume, pitchCenter, SoundKit.SPREAD_MECHANISM,
                List.of(
                        new SoundKit.Layer(ModSounds.DEPLOY_LOCK.get(), 0),
                        new SoundKit.Layer(ModSounds.DEPLOY_LOCK_LAYER.get(), 1)));
    }

    public static void playAutomatonShovel(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (level.isClientSide()) {
            return;
        }
        SoundKit.playLayered(level, pos, source, volume, pitchCenter, SoundKit.SPREAD_MECHANISM,
                List.of(
                        new SoundKit.Layer(ModSounds.AUTOMATON_SHOVEL.get(), 0),
                        new SoundKit.Layer(ModSounds.AUTOMATON_SHOVEL_LAYER.get(), 1)));
    }

    public static void playAutomatonCharge(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (level.isClientSide()) {
            return;
        }
        SoundKit.playLayered(level, pos, source, volume, pitchCenter, SoundKit.SPREAD_MECHANISM,
                List.of(
                        new SoundKit.Layer(ModSounds.AUTOMATON_CHARGE.get(), 0),
                        new SoundKit.Layer(ModSounds.AUTOMATON_CHARGE_LAYER.get(), 1)));
    }

    public static void playBellowsPuff(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(BELLOWS_COOLDOWN, level, pos, "bellows", 4, 1)) {
            return;
        }
        SoundKit.playLayered(level, pos, source, volume, pitchCenter, SoundKit.SPREAD_MECHANISM,
                List.of(
                        new SoundKit.Layer(ModSounds.BELLOWS_PUFF.get(), 0),
                        new SoundKit.Layer(ModSounds.BELLOWS_PUFF_LAYER.get(), 0)));
    }

    /** Client-only layered whoosh for a pneumatic tube capsule arriving nearby. */
    public static void playTubeWhooshLocal(Level level, BlockPos pos, float volume) {
        if (!level.isClientSide()) {
            return;
        }
        SoundKit.playLocal(level, pos, ModSounds.TUBE_WHOOSH.get(), SoundSource.BLOCKS, volume,
                1.0F, SoundKit.SPREAD_MECHANISM);
        SoundKit.playLocal(level, pos, ModSounds.TUBE_WHOOSH_LAYER.get(), SoundSource.BLOCKS,
                volume, 1.0F, SoundKit.SPREAD_MECHANISM);
    }

    // -- Tier 2 one-shots -----------------------------------------------------

    public static void playHammerStrike(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(HAMMER_COOLDOWN, level, pos, "hammer", 3, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.HAMMER_STRIKE.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_IMPACT);
    }

    public static void playStamperClang(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(STAMPER_COOLDOWN, level, pos, "stamper", 4, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.STAMPER_CLANG.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_IMPACT);
    }

    public static void playRollerPressThud(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(ROLLER_COOLDOWN, level, pos, "roller", 4, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.ROLLER_PRESS_THUD.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_IMPACT);
    }

    public static void playBlastDoorSlide(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(DOOR_COOLDOWN, level, pos, "blast_door", 4, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.BLAST_DOOR_SLIDE.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playSteamPuff(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(STEAM_COOLDOWN, level, pos, "steam_puff", 3, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.STEAM_PUFF.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playReliefHiss(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(HISS_COOLDOWN, level, pos, "relief_hiss", 24, 12)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.RELIEF_HISS.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playOverpressureVent(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(VENT_COOLDOWN, level, pos, "overpressure_vent", 30, 16)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.OVERPRESSURE_VENT.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playWhistleBlast(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(WHISTLE_COOLDOWN, level, pos, "whistle", 4, 2)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.WHISTLE_BLAST.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playMoltenPour(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(MOLTEN_COOLDOWN, level, pos, "molten_pour", 4, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.MOLTEN_POUR.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playGrappleLaunch(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(GRAPPLE_COOLDOWN, level, pos, "grapple", 2, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.GRAPPLE_LAUNCH.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playSonarPing(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter) {
        if (!gate(SONAR_COOLDOWN, level, pos, "sonar", 4, 2)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.SONAR_PING.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    public static void playShockwaveBlast(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(SHOCKWAVE_COOLDOWN, level, pos, "shockwave", 4, 2)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.SHOCKWAVE_BLAST.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_IMPACT);
    }

    public static void playDeployAnchor(Level level, BlockPos pos, SoundSource source,
            float volume, float pitchCenter) {
        if (!gate(ANCHOR_COOLDOWN, level, pos, "deploy_anchor", 4, 1)) {
            return;
        }
        SoundKit.play(level, pos, ModSounds.DEPLOY_ANCHOR.get(), source, volume, pitchCenter,
                SoundKit.SPREAD_MECHANISM);
    }

    /**
     * Steam jet escaping from an open pipe end: relief hiss with a thin steam puff layer on top.
     * Shares its own cooldown gate (10 ticks per block, 4 ticks across the group).
     */
    public static void playSteamOpenJet(Level level, BlockPos pos, float volume, float pitch) {
        if (!gate(STEAM_OPEN_JET_COOLDOWN, level, pos, "steam_open_jet", 10, 4)) {
            return;
        }
        float safeVolume = Math.max(0.05F, Math.min(0.45F, volume));
        float safePitch = Math.max(0.80F, Math.min(1.50F, pitch));
        SoundKit.play(level, pos, ModSounds.RELIEF_HISS.get(), SoundSource.BLOCKS, safeVolume,
                safePitch, SoundKit.SPREAD_MECHANISM);
        SoundKit.play(level, pos, ModSounds.STEAM_PUFF.get(), SoundSource.BLOCKS,
                safeVolume * 0.35F, safePitch * 1.05F, SoundKit.SPREAD_MECHANISM);
    }

    private static boolean gate(SoundKit.CooldownTracker tracker, Level level, BlockPos pos,
            String group, int blockIntervalTicks, int groupIntervalTicks) {
        if (level.isClientSide() || pos == null) {
            return false;
        }
        return tracker.tryAcquire(level, pos, group, blockIntervalTicks, groupIntervalTicks);
    }
}
