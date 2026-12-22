package com.kuronami.molta.machine.client.sound;

/**
 * Which machine loops run for a given active flag and boost stage.
 *
 * <p>A stopped machine is silent. A working machine always plays the work loop and adds the
 * second (boost) loop from stage 1 up. This is the whole rule, kept free of Minecraft types so it can
 * be tested on its own.
 */
public record MachineLoopSelection(boolean primary, boolean secondary) {

    /** The loops a machine should play while {@code active} at {@code stage}. */
    public static MachineLoopSelection of(boolean active, int stage) {
        if (!active) {
            return new MachineLoopSelection(false, false);
        }
        return new MachineLoopSelection(true, stage >= 1);
    }

    /** A single-loop machine: only the primary loop, while {@code active}. */
    public static MachineLoopSelection single(boolean active) {
        return new MachineLoopSelection(active, false);
    }
}
