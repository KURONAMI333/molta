package com.kuronami.molta.client.sound;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * One aggregated looping sound per (event, SoundSource) on the client.
 *
 * <p>Fifty working machines do not own fifty sound channels: the caller reports every working
 * machine through {@link #update} each time its synced state changes (typically from the client
 * block entity's update tag, or from its client tick), and this pool keeps one
 * {@link AbstractTickableSoundInstance} per event and source, placed at the nearest machine and
 * scaled by {@code sqrt(count)} (capped at 3x, final volume clamped to 1.0).
 *
 * <p>A loop stops itself when its machines are removed, replaced, unloaded, or stop being
 * reported for {@link #STALE_TICKS} ticks. Client side only: keep this class in the client
 * source set (or a client-only package) so dedicated servers never load it.
 */
public final class MachineSoundPool {

    /** Ticks a machine stays in a loop after its last {@link #update} report. */
    private static final int STALE_TICKS = 40;

    /** Largest count gain: sqrt(count) is capped here. */
    private static final float MAX_COUNT_BOOST = 3.0F;

    /** Quiet starting volume, so a new loop fades in conceptually instead of clicking. */
    private static final float START_VOLUME = 0.02F;

    private static final Map<ChannelKey, PooledLoop> LOOPS = new HashMap<>();

    private record ChannelKey(ResourceLocation id, SoundSource source) {
    }

    private MachineSoundPool() {
    }

    /** {@link #update} for events held as {@code SoundEvent}. */
    public static void update(BlockEntity machine, SoundEvent event, SoundSource source,
            float volume, float pitch) {
        update(machine, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event), source, volume, pitch);
    }

    /**
     * Reports that {@code machine} is currently running, with the loop event, source, volume and
     * pitch. Call on the client whenever the synced running state or pitch changes; call
     * {@link #stop} when it stops being tracked.
     */
    public static void update(BlockEntity machine, Holder<SoundEvent> event, SoundSource source,
            float volume, float pitch) {
        if (machine == null || event == null || source == null) {
            return;
        }
        Level level = machine.getLevel();
        if (level == null || !level.isClientSide()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getSoundManager() == null) {
            return;
        }
        SoundEvent value = event.value();
        ChannelKey key = new ChannelKey(value.getLocation(), source);
        LOOPS.values().removeIf(PooledLoop::isStopped);
        PooledLoop loop = LOOPS.get(key);
        if (loop == null) {
            loop = new PooledLoop(value, source);
            LOOPS.put(key, loop);
            minecraft.getSoundManager().play(loop);
        }
        loop.refresh(machine, volume, pitch);
    }

    /** Removes {@code machine} from every pool (for example when its block entity is removed). */
    public static void stop(BlockEntity machine) {
        if (machine == null) {
            return;
        }
        BlockPos pos = machine.getBlockPos();
        for (PooledLoop loop : LOOPS.values()) {
            loop.remove(pos, machine);
        }
        LOOPS.values().removeIf(PooledLoop::isStopped);
    }

    /** Halts all pooled loops (call on client disconnect or level change). */
    public static void clear() {
        for (PooledLoop loop : LOOPS.values()) {
            loop.halt();
        }
        LOOPS.clear();
    }

    private static final class Member {
        final BlockEntity machine;
        final float volume;
        final float pitch;
        int ttl = STALE_TICKS;

        Member(BlockEntity machine, float volume, float pitch) {
            this.machine = machine;
            this.volume = volume;
            this.pitch = pitch;
        }
    }

    private static final class PooledLoop extends AbstractTickableSoundInstance {

        private final Map<BlockPos, Member> members = new HashMap<>();

        PooledLoop(SoundEvent event, SoundSource source) {
            super(event, source, RandomSource.create());
            this.looping = true;
            this.volume = START_VOLUME;
            this.pitch = 1.0F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        void refresh(BlockEntity machine, float volume, float pitch) {
            if (isStopped()) {
                return;
            }
            members.put(machine.getBlockPos().immutable(),
                    new Member(machine, clamp(volume, 0.0F, 1.0F), Math.max(0.05F, pitch)));
        }

        void remove(BlockPos pos, BlockEntity machine) {
            Member current = members.get(pos);
            if (current != null && current.machine == machine) {
                members.remove(pos);
            }
            if (members.isEmpty()) {
                stop();
            }
        }

        void halt() {
            members.clear();
            stop();
        }

        @Override
        public void tick() {
            if (members.isEmpty()) {
                stop();
                return;
            }
            Iterator<Map.Entry<BlockPos, Member>> it = members.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BlockPos, Member> entry = it.next();
                Member member = entry.getValue();
                member.ttl--;
                if (member.ttl <= 0 || !present(entry.getKey(), member.machine)) {
                    it.remove();
                }
            }
            if (members.isEmpty()) {
                stop();
                return;
            }

            double listenerX = 0.0D;
            double listenerY = 0.0D;
            double listenerZ = 0.0D;
            boolean hasListener = false;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.player != null) {
                listenerX = minecraft.player.getX();
                listenerY = minecraft.player.getY() + minecraft.player.getEyeHeight();
                listenerZ = minecraft.player.getZ();
                hasListener = true;
            }

            BlockPos nearestPos = null;
            Member nearest = null;
            double bestDistance = Double.MAX_VALUE;
            float maxVolume = 0.0F;
            for (Map.Entry<BlockPos, Member> entry : members.entrySet()) {
                BlockPos pos = entry.getKey();
                Member member = entry.getValue();
                maxVolume = Math.max(maxVolume, member.volume);
                if (hasListener) {
                    double dx = pos.getX() + 0.5D - listenerX;
                    double dy = pos.getY() + 0.5D - listenerY;
                    double dz = pos.getZ() + 0.5D - listenerZ;
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (nearest == null || distance < bestDistance) {
                        bestDistance = distance;
                        nearest = member;
                        nearestPos = pos;
                    }
                } else if (nearest == null) {
                    nearest = member;
                    nearestPos = pos;
                }
            }
            if (nearest == null || nearestPos == null) {
                stop();
                return;
            }
            this.x = nearestPos.getX() + 0.5D;
            this.y = nearestPos.getY() + 0.5D;
            this.z = nearestPos.getZ() + 0.5D;
            this.pitch = nearest.pitch;
            float boost = Math.min(MAX_COUNT_BOOST, (float) Math.sqrt(members.size()));
            this.volume = Math.min(1.0F, maxVolume * boost);
        }

        private static boolean present(BlockPos pos, BlockEntity machine) {
            if (machine.isRemoved()) {
                return false;
            }
            Level level = machine.getLevel();
            if (level == null) {
                return false;
            }
            BlockPos livePos = machine.getBlockPos();
            return livePos.equals(pos) && level.isLoaded(pos) && level.getBlockEntity(pos) == machine;
        }

        private static float clamp(float value, float min, float max) {
            return Math.max(min, Math.min(max, value));
        }
    }
}
