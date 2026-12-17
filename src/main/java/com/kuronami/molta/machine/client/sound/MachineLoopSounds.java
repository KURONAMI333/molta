package com.kuronami.molta.machine.client.sound;

import com.kuronami.molta.logic.LoopAttenuationLogic;
import com.kuronami.molta.machine.MachineVisualState;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Keeps at most one primary loop and one secondary loop per machine block, and one loop per
 * moving entity, starting and stopping them as the synced state changes.
 *
 * <p>The caller reports the machine's state (typically from the client block entity's
 * {@code loadAdditional}, which reads the server's update tag) together with the sound events
 * and volumes of its loops:
 * <pre>{@code
 * MachineLoopSounds.updateMachine(this,
 *         MachineLoopSelection.of(active, stage),
 *         new MachineLoopSounds.LoopSpec(MySounds.MACHINE_WORK, 0.22F),
 *         new MachineLoopSounds.LoopSpec(MySounds.MACHINE_BOOST, 0.20F));
 * }</pre>
 *
 * <p>A loop that stops being wanted is not cut: it stays for the hysteresis window inside
 * {@link MachineLoopSound#tick()} and then fades out, so a machine that pauses for a moment keeps
 * one continuous loop instead of restarting it. Every machine block gets its own small pitch
 * offset from {@link #posPitch(BlockPos)}, because a row of identical machines at one pitch beats
 * against itself instead of sounding like separate machines.
 *
 * <p>{@link #clear()} is called by the loader registration files in this template on disconnect /
 * logout, and automatically when the client level changes.
 */
public final class MachineLoopSounds {

    /** Largest pitch offset of a machine loop: its pitch stays within 0.96 .. 1.04. */
    private static final float PITCH_SPREAD = 0.04F;

    private static final Map<BlockPos, MachineLoops> MACHINES = new HashMap<>();
    private static final Map<UUID, MachineLoopSound> ENTITIES = new HashMap<>();
    private static WeakReference<Object> activeLevel = new WeakReference<>(null);
    private static float latestMixGain = 1.0F;

    private MachineLoopSounds() {
    }

    /** Current factory mix gain ({@code 1 / sqrt(activeLoops)}) shared with sound keyframes. */
    public static float currentMixGain() {
        return latestMixGain;
    }

    /** One loop slot: the sound event and the volume it plays at. */
    public record LoopSpec(SoundEvent event, float volume) {
    }

    /** Halts and drops all tracked loops (call on client disconnect or level change). */
    public static void clear() {
        for (MachineLoops loops : MACHINES.values()) {
            loops.haltAll();
        }
        MACHINES.clear();
        for (MachineLoopSound sound : ENTITIES.values()) {
            sound.halt();
        }
        ENTITIES.clear();
        activeLevel = new WeakReference<>(null);
        latestMixGain = 1.0F;
        MachineVisualState.setFactoryMixGain(1.0F);
    }

    /**
     * Pitch of the loop at {@code pos}, in {@code 1 - PITCH_SPREAD} to {@code 1 + PITCH_SPREAD}.
     *
     * <p>The offset comes only from the block position, so a loop keeps its pitch while it is
     * restarted and neighbouring machines land on different pitches.
     */
    public static float posPitch(BlockPos pos) {
        int hash = (pos.getX() * 73856093) ^ (pos.getY() * 19349663) ^ (pos.getZ() * 83492791);
        float unit = Math.floorMod(hash, 1000) / 999.0F;
        return 1.0F - PITCH_SPREAD + unit * (2.0F * PITCH_SPREAD);
    }

    /**
     * Matches the loops of one machine to its synced state. Call only on the client.
     *
     * <p>{@code secondary} may be {@code null} (or have a {@code null} event) for a single-loop
     * machine. A {@code null} spec also means "no loop for this slot even when selected".
     */
    public static void updateMachine(BlockEntity machine, MachineLoopSelection selection,
            LoopSpec primary, LoopSpec secondary) {
        SoundManager manager = soundManager();
        if (manager == null || machine == null || selection == null) {
            return;
        }
        pruneStopped();
        BlockPos pos = machine.getBlockPos().immutable();
        MachineLoops loops = MACHINES.get(pos);
        if (loops == null) {
            if (!selection.primary() && !selection.secondary()) {
                return;
            }
            loops = new MachineLoops();
            MACHINES.put(pos, loops);
        }
        float pitch = posPitch(pos);
        loops.primary = maintain(manager, loops.primary, selection.primary(), primary,
                machine, pitch);
        loops.secondary = maintain(manager, loops.secondary, selection.secondary(), secondary,
                machine, pitch);
        if (loops.isStopped()) {
            MACHINES.remove(pos);
        }
        applyMixAttenuation();
    }

    /**
     * Applies the factory mix: with {@code N} sounding loops each gets
     * {@code 1 / sqrt(N)} gain, and only the nearest
     * {@link LoopAttenuationLogic#MAX_AUDIBLE_LOOPS} stay audible.
     */
    private static void applyMixAttenuation() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        List<MachineLoopSound> sounding = new ArrayList<>();
        List<Double> distances = new ArrayList<>();
        for (Map.Entry<BlockPos, MachineLoops> entry : MACHINES.entrySet()) {
            double distance = entry.getKey().distSqr(minecraft.player.blockPosition());
            for (MachineLoopSound sound : entry.getValue().sounding()) {
                sounding.add(sound);
                distances.add(distance);
            }
        }
        int count = sounding.size();
        if (count == 0) {
            latestMixGain = 1.0F;
            MachineVisualState.setFactoryMixGain(1.0F);
            return;
        }
        float gain = LoopAttenuationLogic.gainForActiveLoops(count);
        latestMixGain = gain;
        MachineVisualState.setFactoryMixGain(gain);
        double[] distanceArray = new double[count];
        for (int i = 0; i < count; i++) {
            distanceArray[i] = distances.get(i);
        }
        int[] nearest = LoopAttenuationLogic.nearestAudible(distanceArray);
        for (int i = 0; i < count; i++) {
            sounding.get(i).applyExternalGain(
                    LoopAttenuationLogic.isAudible(nearest, i) ? gain : 0.0F);
        }
    }

    /** Starts or refreshes the loop of a moving entity (for example a cage or a vehicle). */
    public static void updateEntity(Entity entity, SoundEvent event, float volume, float pitch) {
        SoundManager manager = soundManager();
        if (manager == null || entity == null || event == null) {
            return;
        }
        ENTITIES.values().removeIf(MachineLoopSound::isStopped);
        UUID id = entity.getUUID();
        MachineLoopSound current = ENTITIES.get(id);
        if (current != null && current.isOwnedBy(entity) && !current.isStopped()) {
            current.revive();
            return;
        }
        if (current != null) {
            current.halt();
        }
        MachineLoopSound sound = MachineLoopSound.forEntity(event, entity, volume, pitch);
        ENTITIES.put(id, sound);
        manager.play(sound);
    }

    /**
     * Keeps one loop slot in step with the synced state. A wanted slot revives its loop or starts
     * a new one; an unwanted slot keeps the running loop for the hysteresis window so a short
     * pause does not restart the sound.
     */
    private static MachineLoopSound maintain(SoundManager manager, MachineLoopSound current,
            boolean wanted, LoopSpec spec, BlockEntity owner, float pitch) {
        if (current != null && current.isOwnedBy(owner) && !current.isStopped()) {
            if (wanted && spec != null) {
                current.revive();
            } else {
                current.requestQuiet();
            }
            return current;
        }
        if (current != null && !current.isStopped()) {
            current.halt();
        }
        if (!wanted || spec == null || spec.event() == null) {
            return null;
        }
        MachineLoopSound sound = MachineLoopSound.forBlock(spec.event(), owner, spec.volume(), pitch);
        manager.play(sound);
        return sound;
    }

    /** Drops the bookkeeping of loops that stopped themselves after their fade-out. */
    private static void pruneStopped() {
        MACHINES.entrySet().removeIf(entry -> entry.getValue().isStopped());
        ENTITIES.values().removeIf(MachineLoopSound::isStopped);
    }

    private static SoundManager soundManager() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.level == null || !minecraft.level.isClientSide()) {
            return null;
        }
        if (activeLevel.get() != minecraft.level) {
            clear();
            activeLevel = new WeakReference<>(minecraft.level);
        }
        return minecraft.getSoundManager();
    }

    /** The two loops of one machine position. */
    private static final class MachineLoops {
        private MachineLoopSound primary;
        private MachineLoopSound secondary;

        private boolean isStopped() {
            return stopped(primary) && stopped(secondary);
        }

        private List<MachineLoopSound> sounding() {
            List<MachineLoopSound> result = new ArrayList<>(2);
            if (!stopped(primary) && primary.isSounding()) {
                result.add(primary);
            }
            if (!stopped(secondary) && secondary.isSounding()) {
                result.add(secondary);
            }
            return result;
        }

        private void haltAll() {
            if (!stopped(primary)) {
                primary.halt();
            }
            if (!stopped(secondary)) {
                secondary.halt();
            }
        }

        private static boolean stopped(MachineLoopSound sound) {
            return sound == null || sound.isStopped();
        }
    }
}
