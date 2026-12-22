package com.kuronami.molta.machine.client.sound;

import com.kuronami.molta.client.sound.MachineSoundPool;
import com.kuronami.molta.logic.LoopAttenuationLogic;
import com.kuronami.molta.machine.MachineVisualState;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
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
 * <p>Block machine loops are handed to {@link MachineSoundPool}, so any number of identical
 * machines share one channel per (event, {@code SoundSource}). Entity loops keep their own
 * {@link MachineLoopSound}, which still fades in and out with hysteresis. Every machine block
 * gets its own small pitch offset from {@link #posPitch(BlockPos)}, because a row of identical
 * machines at one pitch beats against itself instead of sounding like separate machines.
 *
 * <p>{@link #clear()} is called by the loader registration files on disconnect / logout, and
 * automatically when the client level changes.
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

    /** The two loops reported for one machine position, owned by one block entity. */
    private record MachineLoops(BlockEntity owner, SoundEvent primaryEvent, SoundEvent secondaryEvent) {
    }

    /** Halts and drops all tracked loops (call on client disconnect or level change). */
    public static void clear() {
        MachineSoundPool.clear();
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
        if (soundManager() == null || machine == null || selection == null) {
            return;
        }
        pruneStopped();
        BlockPos pos = machine.getBlockPos().immutable();
        SoundEvent wantPrimary = selection.primary() && primary != null ? primary.event() : null;
        SoundEvent wantSecondary = selection.secondary() && secondary != null ? secondary.event() : null;
        MachineLoops loops = MACHINES.get(pos);
        if (loops == null && wantPrimary == null && wantSecondary == null) {
            return;
        }
        boolean unchanged = loops != null
                && loops.owner() == machine
                && loops.primaryEvent() == wantPrimary
                && loops.secondaryEvent() == wantSecondary;
        if (!unchanged) {
            MachineSoundPool.stop(machine);
            if (wantPrimary == null && wantSecondary == null) {
                MACHINES.remove(pos);
            } else {
                MACHINES.put(pos, new MachineLoops(machine, wantPrimary, wantSecondary));
            }
        }
        float pitch = posPitch(pos);
        if (wantPrimary != null) {
            MachineSoundPool.update(machine, wantPrimary, SoundSource.BLOCKS, primary.volume(), pitch);
        }
        if (wantSecondary != null) {
            MachineSoundPool.update(machine, wantSecondary, SoundSource.BLOCKS, secondary.volume(), pitch);
        }
        applyMixAttenuation();
    }

    /**
     * Keeps the shared factory mix gain in step with the number of sounded machine loops. Block
     * loops themselves are attenuated per channel by {@link MachineSoundPool}; the gain is used by
     * the animation sound keyframes so they stay in balance with the loops.
     */
    private static void applyMixAttenuation() {
        int count = 0;
        for (MachineLoops loops : MACHINES.values()) {
            if (loops.primaryEvent() != null) {
                count++;
            }
            if (loops.secondaryEvent() != null) {
                count++;
            }
        }
        if (count == 0) {
            latestMixGain = 1.0F;
            MachineVisualState.setFactoryMixGain(1.0F);
            return;
        }
        float gain = LoopAttenuationLogic.gainForActiveLoops(count);
        latestMixGain = gain;
        MachineVisualState.setFactoryMixGain(gain);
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

    /** Drops the bookkeeping of machines that were removed or unloaded, and stopped entities. */
    private static void pruneStopped() {
        MACHINES.entrySet().removeIf(entry -> {
            MachineLoops loops = entry.getValue();
            BlockEntity owner = loops.owner();
            boolean gone = owner.isRemoved()
                    || owner.getLevel() == null
                    || !owner.getLevel().isLoaded(entry.getKey())
                    || owner.getLevel().getBlockEntity(entry.getKey()) != owner;
            if (gone) {
                MachineSoundPool.stop(owner);
            }
            return gone;
        });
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
}
