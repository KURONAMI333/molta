package com.kuronami.molta.sound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Shared playback helpers for MOD sounds.
 *
 * <p>One place fixes the conventions that otherwise drift per call site:
 * <ul>
 *   <li>{@link SoundSource} is always an explicit argument, so the player's volume sliders work.
 *   <li>Pitch jitter is applied here, per category, instead of inside the audio files.
 *   <li>{@link #play} broadcasts from the server only ({@code playSound(null, ...)} plays for
 *       everyone once); {@link #playLocal} plays on the client only. Never use both for one cue.
 *   <li>{@link #playLayered} delays follow-up layers in whole ticks (50 ms). Finer offsets must be
 *       baked into one OGG instead.
 * </ul>
 */
public final class SoundKit {

    /** Pitch half-range for impacts: metal hits, shatters, heavy mechanism clunks. */
    public static final float SPREAD_IMPACT = 0.08F;

    /** Pitch half-range for working machines: pistons, presses, gears. */
    public static final float SPREAD_MECHANISM = 0.06F;

    /** Pitch half-range for creature voices. */
    public static final float SPREAD_CREATURE = 0.12F;

    /** Pitch half-range for UI clicks and chimes. */
    public static final float SPREAD_UI = 0.03F;

    /** Lowest pitch used after jitter, so a sound never stalls or goes silent. */
    private static final float MIN_PITCH = 0.05F;

    /** Upper bound of queued delayed layers, so a broken caller cannot grow memory without limit. */
    private static final int MAX_DELAYED = 4096;

    private static final List<DelayedPlay> DELAYED = new ArrayList<>();

    private SoundKit() {
    }

    /** One follow-up layer of a layered cue: the sound and its delay in whole ticks. */
    public record Layer(SoundEvent event, int delayTicks) {
    }

    private record DelayedPlay(ServerLevel level, BlockPos pos, Holder<SoundEvent> event,
            SoundSource source, float volume, float pitch, int ticksLeft) {
    }

    /**
     * Broadcasts a one-shot sound to every player near {@code pos}. Server side only; calling it on
     * the client is a no-op (the server sends the packet).
     */
    public static void play(Level level, BlockPos pos, SoundEvent event, SoundSource source,
            float volume, float pitchCenter, float pitchSpread) {
        play(level, pos, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event), source, volume,
                pitchCenter, pitchSpread);
    }

    /** {@link #play} for events stored as {@code Holder<SoundEvent>} (newer versions and registries). */
    public static void play(Level level, BlockPos pos, Holder<SoundEvent> event, SoundSource source,
            float volume, float pitchCenter, float pitchSpread) {
        if (level.isClientSide()) {
            return;
        }
        float pitch = jitter(level.getRandom(), pitchCenter, pitchSpread);
        playNow(level, pos, event, source, volume, pitch);
    }

    /**
     * Plays a sound on this client only. Client side only; calling it on the server is a no-op.
     * Use for cues the client already knows about in full (local UI, the owner's own tool swing);
     * use {@link #play} for anything other players must hear.
     */
    public static void playLocal(Level level, BlockPos pos, SoundEvent event, SoundSource source,
            float volume, float pitchCenter, float pitchSpread) {
        if (!level.isClientSide()) {
            return;
        }
        float pitch = jitter(level.getRandom(), pitchCenter, pitchSpread);
        level.playLocalSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, event, source,
                volume, pitch, false);
    }

    /** {@link #playLocal} for events stored as {@code Holder<SoundEvent>}. */
    public static void playLocal(Level level, BlockPos pos, Holder<SoundEvent> event,
            SoundSource source, float volume, float pitchCenter, float pitchSpread) {
        if (!level.isClientSide()) {
            return;
        }
        float pitch = jitter(level.getRandom(), pitchCenter, pitchSpread);
        level.playLocalSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, event.value(),
                source, volume, pitch, false);
    }

    /**
     * Broadcasts a layered one-shot from the server. The first layer plays now, the others after
     * their {@code delayTicks}. Call {@link #tickDelayed(MinecraftServer)} from the server tick
     * event. The pitch jitter is chosen once for the whole cue, so the layers stay in tune.
     */
    public static void playLayered(Level level, BlockPos pos, SoundSource source, float volume,
            float pitchCenter, float pitchSpread, List<Layer> layers) {
        if (level.isClientSide() || layers == null || layers.isEmpty()) {
            return;
        }
        float pitch = jitter(level.getRandom(), pitchCenter, pitchSpread);
        BlockPos key = pos.immutable();
        for (Layer layer : layers) {
            if (layer == null || layer.event() == null) {
                continue;
            }
            Holder<SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(layer.event());
            int delay = Math.max(0, layer.delayTicks());
            if (delay == 0 || !(level instanceof ServerLevel serverLevel)) {
                playNow(level, key, holder, source, volume, pitch);
            } else if (DELAYED.size() < MAX_DELAYED) {
                DELAYED.add(new DelayedPlay(serverLevel, key, holder, source, volume, pitch, delay));
            }
        }
    }

    /**
     * Advances the delayed-layer queue. Call once per server tick, for example from NeoForge's
     * {@code ServerTickEvents.END_SERVER_TICK} (see README.md).
     */
    public static void tickDelayed(MinecraftServer server) {
        if (server == null || DELAYED.isEmpty()) {
            return;
        }
        List<DelayedPlay> keep = new ArrayList<>(DELAYED.size());
        for (DelayedPlay play : DELAYED) {
            if (play.level().getServer() != server) {
                continue;
            }
            int left = play.ticksLeft() - 1;
            if (left <= 0) {
                playNow(play.level(), play.pos(), play.event(), play.source(), play.volume(),
                        play.pitch());
            } else {
                keep.add(new DelayedPlay(play.level(), play.pos(), play.event(), play.source(),
                        play.volume(), play.pitch(), left));
            }
        }
        DELAYED.clear();
        DELAYED.addAll(keep);
    }

    /** Drops every queued delayed layer (call when the server stops). */
    public static void clearDelayed() {
        DELAYED.clear();
    }

    private static void playNow(Level level, BlockPos pos, Holder<SoundEvent> event,
            SoundSource source, float volume, float pitch) {
        level.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, event,
                source, volume, pitch);
    }

    private static float jitter(RandomSource random, float center, float spread) {
        float spreadAbs = Math.abs(spread);
        float pitch = spreadAbs <= 0.0F
                ? center
                : center + (random.nextFloat() * 2.0F - 1.0F) * spreadAbs;
        return Math.max(MIN_PITCH, pitch);
    }

    /**
     * Per-block and per-group minimum intervals for one-shot sounds, tick based.
     *
     * <p>One machine cannot retrigger faster than {@code blockIntervalTicks}. In addition, all
     * machines sharing a {@code group} (for example "press" across fifty blocks) share one
     * {@code groupIntervalTicks} gate, so they do not all fire in the same tick and eat the
     * client's sound channels. Keep one tracker per MOD or per machine group; the server thread
     * is the only caller.
     */
    public static final class CooldownTracker {

        private static final int PRUNE_THRESHOLD = 4096;
        private static final long PRUNE_AGE_TICKS = 1200L;

        private final Map<BlockPos, Long> lastByBlock = new HashMap<>();
        private final Map<String, Long> lastByGroup = new HashMap<>();

        /**
         * Returns true and records the sound when both gates allow it now: the block's own
         * interval and (when {@code group != null} and {@code groupIntervalTicks > 0}) the group
         * interval.
         */
        public boolean tryAcquire(Level level, BlockPos pos, String group, int blockIntervalTicks,
                int groupIntervalTicks) {
            long now = level.getGameTime();
            BlockPos key = pos.immutable();
            Long blockLast = lastByBlock.get(key);
            if (blockLast != null && now - blockLast < blockIntervalTicks) {
                return false;
            }
            boolean hasGroup = group != null && groupIntervalTicks > 0;
            if (hasGroup) {
                Long groupLast = lastByGroup.get(group);
                if (groupLast != null && now - groupLast < groupIntervalTicks) {
                    return false;
                }
            }
            lastByBlock.put(key, now);
            if (hasGroup) {
                lastByGroup.put(group, now);
            }
            if (lastByBlock.size() > PRUNE_THRESHOLD) {
                prune(now);
            }
            return true;
        }

        /** Forgets all recorded intervals (call when a level unloads). */
        public void clear() {
            lastByBlock.clear();
            lastByGroup.clear();
        }

        private void prune(long now) {
            Iterator<Map.Entry<BlockPos, Long>> it = lastByBlock.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue() > PRUNE_AGE_TICKS) {
                    it.remove();
                }
            }
            lastByGroup.entrySet().removeIf(e -> now - e.getValue() > PRUNE_AGE_TICKS);
        }
    }
}
