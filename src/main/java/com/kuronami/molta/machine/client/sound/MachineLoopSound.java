package com.kuronami.molta.machine.client.sound;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * One looping sound of a working machine (or of a moving entity that follows the same rules).
 *
 * <p>The instance tracks its owner: a block entity while the block entity still sits at its
 * position, or an entity while it is alive. Once the owner is gone the loop stops itself, so the
 * caller only has to start the loop again when the machine restarts. The volume is set by the
 * caller and stored per loop kind.
 *
 * <p>The loop never cuts in or out: it climbs from {@link #FADE_IN_START_VOLUME} to its target
 * over {@link #FADE_IN_TICKS} and falls to silence over {@link #FADE_OUT_TICKS}. A stop request
 * first waits out {@link #STOP_HYSTERESIS_TICKS} quiet ticks, so a machine that pauses for a
 * moment keeps its loop instead of restarting it.
 */
public final class MachineLoopSound extends AbstractTickableSoundInstance {

    /** Ticks the volume takes to climb from the start volume to its target. */
    private static final int FADE_IN_TICKS = 6;

    /** Ticks the volume takes to fall to silence once the loop is no longer wanted. */
    private static final int FADE_OUT_TICKS = 10;

    /** Volume a loop starts at, so the first ticks rise instead of clicking on. */
    private static final float FADE_IN_START_VOLUME = 0.02F;

    /** Quiet ticks a loop keeps sounding after the synced state stops wanting it. */
    private static final int STOP_HYSTERESIS_TICKS = 40;

    private final BlockEntity blockEntity;
    private final Entity entity;
    private final float targetVolume;

    /** Mix gain from {@link MachineLoopSounds} (1 / sqrt(active loops), 0 when too far). */
    private float externalGain = 1.0F;

    /** False while the synced state no longer wants this loop. */
    private boolean wanted = true;
    private int quietTicks;
    private int fadeTicksLeft;
    private float fadeStep;
    private boolean fadingOut;

    private MachineLoopSound(SoundEvent event, SoundSource source, float volume, float pitch,
            BlockEntity blockEntity, Entity entity) {
        super(event, source, RandomSource.create());
        this.blockEntity = blockEntity;
        this.entity = entity;
        this.looping = true;
        this.targetVolume = volume;
        this.volume = Math.min(FADE_IN_START_VOLUME, volume);
        this.pitch = pitch;
        beginFadeIn();
        moveToOwner();
    }

    /** A loop anchored to the centre of {@code blockEntity}'s block. */
    public static MachineLoopSound forBlock(SoundEvent event, BlockEntity blockEntity,
            float volume, float pitch) {
        return new MachineLoopSound(event, SoundSource.BLOCKS, volume, pitch, blockEntity, null);
    }

    /** A loop that follows {@code entity}, in the neutral category. */
    public static MachineLoopSound forEntity(SoundEvent event, Entity entity,
            float volume, float pitch) {
        return forEntity(event, entity, SoundSource.NEUTRAL, volume, pitch);
    }

    /** A loop that follows {@code entity} in the given category. */
    public static MachineLoopSound forEntity(SoundEvent event, Entity entity, SoundSource source,
            float volume, float pitch) {
        return new MachineLoopSound(event, source, volume, pitch, null, entity);
    }

    /** True while the synced state wants this loop and it is not fading out. */
    public boolean isSounding() {
        return wanted && !fadingOut && !isStopped();
    }

    /**
     * Mix gain applied on top of the loop's own volume. Distant loops in a big
     * factory get 0, the nearest ones share {@code 1 / sqrt(N)}.
     */
    public void applyExternalGain(float gain) {
        float clamped = Math.max(0.0F, Math.min(1.0F, gain));
        if (Math.abs(clamped - externalGain) < 1.0E-3F) {
            return;
        }
        externalGain = clamped;
        retarget();
    }

    private float effectiveTargetVolume() {
        return targetVolume * externalGain;
    }

    /**
     * The synced state no longer wants this loop. It keeps sounding for the hysteresis window
     * and then fades out; {@link #revive()} inside that window keeps it running untouched.
     */
    public void requestQuiet() {
        this.wanted = false;
    }

    /** Starts the fade-out now, skipping the hysteresis window. */
    public void requestFadeOut() {
        this.wanted = false;
        this.quietTicks = STOP_HYSTERESIS_TICKS;
        beginFadeOut();
    }

    /** The synced state wants this loop again: cancel a running fade-out and climb back. */
    public void revive() {
        this.wanted = true;
        this.quietTicks = 0;
        if (isStopped()) {
            return;
        }
        if (fadingOut) {
            beginFadeIn();
        }
    }

    /** Stops the loop now; the sound manager drops it on its next tick. */
    public void halt() {
        stop();
    }

    /** Whether the loop is falling to silence and will stop itself. */
    public boolean isFadingOut() {
        return fadingOut;
    }

    /** Whether this loop was started for {@code owner} and not for a replaced block entity. */
    public boolean isOwnedBy(BlockEntity owner) {
        return blockEntity == owner;
    }

    /** Whether this loop was started for {@code owner} and not for a replaced entity. */
    public boolean isOwnedBy(Entity owner) {
        return entity == owner;
    }

    @Override
    public void tick() {
        if (!ownerPresent()) {
            halt();
            return;
        }
        moveToOwner();
        if (!wanted) {
            quietTicks++;
            if (quietTicks >= STOP_HYSTERESIS_TICKS) {
                beginFadeOut();
            }
        }
        advanceFade();
    }

    private void beginFadeIn() {
        fadingOut = false;
        retarget();
    }

    /** Fades towards the current target (loop volume times the external mix gain). */
    private void retarget() {
        if (fadingOut) {
            return;
        }
        float target = effectiveTargetVolume();
        if (Math.abs(this.volume - target) < 1.0E-3F) {
            this.volume = target;
            fadeTicksLeft = 0;
            return;
        }
        fadeTicksLeft = FADE_IN_TICKS;
        fadeStep = (target - this.volume) / FADE_IN_TICKS;
    }

    private void beginFadeOut() {
        if (fadingOut) {
            return;
        }
        fadingOut = true;
        fadeTicksLeft = FADE_OUT_TICKS;
        fadeStep = -this.volume / FADE_OUT_TICKS;
    }

    private void advanceFade() {
        if (fadeTicksLeft <= 0) {
            return;
        }
        fadeTicksLeft--;
        this.volume = Math.max(0.0F, this.volume + fadeStep);
        if (fadeTicksLeft > 0) {
            return;
        }
        if (fadingOut) {
            this.volume = 0.0F;
            stop();
        } else {
            this.volume = effectiveTargetVolume();
        }
    }

    private boolean ownerPresent() {
        if (entity != null) {
            return entity.isAlive() && !entity.isRemoved();
        }
        Level level = blockEntity.getLevel();
        if (level == null) {
            return false;
        }
        return level.getBlockEntity(blockEntity.getBlockPos()) == blockEntity;
    }

    private void moveToOwner() {
        if (entity != null) {
            this.x = entity.getX();
            this.y = entity.getY() + 0.5D;
            this.z = entity.getZ();
            return;
        }
        BlockPos pos = blockEntity.getBlockPos();
        this.x = pos.getX() + 0.5D;
        this.y = pos.getY() + 0.5D;
        this.z = pos.getZ() + 0.5D;
    }
}
