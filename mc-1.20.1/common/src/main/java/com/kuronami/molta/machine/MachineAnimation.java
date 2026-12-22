package com.kuronami.molta.machine;

import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.sound.SoundKit;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.keyframe.event.ParticleKeyframeEvent;
import software.bernie.geckolib.core.keyframe.event.SoundKeyframeEvent;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtils;

/**
 * Per-instance animation controller for a machine block entity.
 *
 * <p>Manages the four visual phases (deploy/idle/work/overclock) with their corresponding
 * animations. The deploy animation plays once and holds on the last frame; the other three
 * loop. The work and overclock phases use the boost stage to scale their speed.
 *
 * <p>Animation names are built from the machine id passed to the constructor:
 * {@code animation.<id>.deploy}, {@code animation.<id>.idle}, {@code animation.<id>.work},
 * {@code animation.<id>.overclock}. Pass the block entity type's registry path (see
 * {@link #machineIdOf(BlockEntity)}), or any stable id your animation file uses.
 *
 * <p>The deploy start tick is recorded on the first render call of a freshly placed machine.
 * A machine read back from saved data or from a chunk receives {@link #markDeployed()} from its
 * block entity, so the deploy animation plays on placement only and a reload goes straight to
 * idle or work.
 *
 * <p>Usage: hold one instance in the block entity and delegate both GeckoLib hooks to it:
 * <pre>{@code
 * private final MachineAnimation<MyMachineBlockEntity> animation =
 *         new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::stage);
 *
 * @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
 *     animation.registerControllers(controllers);
 * }
 * @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
 *     return animation.getCache();
 * }
 * }</pre>
 */
public class MachineAnimation<T extends BlockEntity & GeoAnimatable> {

    /** Length of the one-shot deploy animation in ticks for a compact machine (1 second). */
    public static final int DEPLOY_TICKS = 28;

    /** Blend between idle, work and overclock so a speed change does not jump. */
    private static final int PHASE_BLEND_TICKS = 3;

    /** Particle keyframe effect that marks the strike frame of the press machines. */
    public static final String FORGE_IMPACT_BURST = "forge_impact_burst";

    /** Forge-spark particles spawned on a strike. */
    private static final int IMPACT_SPARK_COUNT = 8;

    /** Steam-jet particles spawned on a strike. */
    private static final int IMPACT_STEAM_COUNT = 3;

    private final T owner;
    private final AnimatableInstanceCache cache;
    private final String machineId;
    private final BooleanSupplier activeSupplier;
    private final IntSupplier stageSupplier;
    private final int deployTicks;

    private long deployStartTick = -1L;
    private boolean deployFinished = false;
    private long lastSoundKeyframeTick = Long.MIN_VALUE;
    private final DeploySyncGate syncGate;

    /**
     * Tracks whether a freshly placed server block entity has finished its deploy window so
     * immediate sync packets ({@code getUpdateTag}) do not carry {@code Deployed=true} and
     * cut off the client's deploy animation and sound keyframes.
     */
    public static final class DeploySyncGate {
        public static final String TAG_DEPLOYED = "Deployed";
        private static final long GRACE_EXTRA_TICKS = 12L;

        private final long graceTicks;
        private long placedTick = -1L;
        private boolean deployedOnServer = false;

        public DeploySyncGate() {
            this(DEPLOY_TICKS);
        }

        public DeploySyncGate(int deployTicks) {
            this.graceTicks = Math.max(1, deployTicks) + GRACE_EXTRA_TICKS;
        }

        /** Records placement time when the block entity enters a server level. */
        public void onLoad(@Nullable Level level) {
            if (level != null && !level.isClientSide && placedTick < 0L) {
                placedTick = level.getGameTime();
            }
        }

        /** Call from {@code loadAdditional} when the NBT carries {@code Deployed=true}. */
        public void onLoadedDeployed(@Nullable Level level) {
            if (level == null || !level.isClientSide) {
                deployedOnServer = true;
            }
        }

        /** Strips {@code Deployed} from a client-bound update tag while the machine is still deploying. */
        public void filterUpdateTag(CompoundTag tag, @Nullable Level level) {
            if (deployedOnServer) {
                return;
            }
            if (level == null) {
                tag.remove(TAG_DEPLOYED);
                return;
            }
            if (!shouldSyncDeployed(level.getGameTime())) {
                tag.remove(TAG_DEPLOYED);
            }
        }

        boolean shouldSyncDeployed(long gameTime) {
            if (deployedOnServer) {
                return true;
            }
            if (placedTick < 0L) {
                placedTick = gameTime;
                return false;
            }
            if (gameTime - placedTick >= graceTicks) {
                deployedOnServer = true;
                return true;
            }
            return false;
        }
    }

    /**
     * Creates the animation holder for a machine block entity.
     *
     * @param owner           the animatable block entity
     * @param machineId       id used in animation names, e.g. {@code my_machine}
     * @param activeSupplier  true while the machine is processing
     * @param stageSupplier   the boost stage (0 = normal speed, 1+ = boosted)
     */
    public MachineAnimation(T owner, String machineId, BooleanSupplier activeSupplier,
            IntSupplier stageSupplier) {
        this(owner, machineId, activeSupplier, stageSupplier, DEPLOY_TICKS);
    }

    /** Creates the animation holder with an explicit deploy duration in ticks. */
    public MachineAnimation(T owner, String machineId, BooleanSupplier activeSupplier,
            IntSupplier stageSupplier, int deployTicks) {
        this.owner = owner;
        this.machineId = machineId;
        this.activeSupplier = activeSupplier;
        this.stageSupplier = stageSupplier;
        this.deployTicks = Math.max(1, deployTicks);
        this.syncGate = new DeploySyncGate(this.deployTicks);
        this.cache = GeckoLibUtil.createInstanceCache(owner);
    }

    /** Records server placement time for update-tag deploy filtering. */
    public void onServerLoad() {
        syncGate.onLoad(owner.getLevel());
    }

    /** Loads the {@code Deployed} NBT flag, marking the animation skipped on real reloads only. */
    public void loadDeployTag(CompoundTag tag) {
        if (tag.getBoolean(DeploySyncGate.TAG_DEPLOYED)) {
            syncGate.onLoadedDeployed(owner.getLevel());
            markDeployed();
        }
    }

    /** Removes {@code Deployed} from sync update tags while a freshly placed machine is still deploying. */
    public void filterUpdateTag(CompoundTag tag) {
        syncGate.filterUpdateTag(tag, owner.getLevel());
    }

    /** The registry path of a block entity type, usable as the machine id. */
    public static String machineIdOf(BlockEntity blockEntity) {
        return machineIdOf(blockEntity.getType());
    }

    /** The registry path of a block entity type, usable as the machine id. */
    public static String machineIdOf(BlockEntityType<?> type) {
        return BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).getPath();
    }

    /** Returns the GeckoLib instance cache for this animatable. */
    public AnimatableInstanceCache getCache() {
        return cache;
    }

    /** The machine id used in animation names (e.g. {@code my_machine}). */
    public String machineId() {
        return machineId;
    }

    /** Current visual state computed from the supplier functions. */
    public MachineVisualState.Phase currentPhase() {
        return MachineVisualState.select(deployFinished, activeSupplier.getAsBoolean(),
                stageSupplier.getAsInt());
    }

    /** Whether the one-shot deploy animation has finished. */
    public boolean isDeployFinished() {
        return deployFinished;
    }

    /**
     * Skips the one-shot deploy animation. Called when the block entity came from saved data or
     * a chunk reload, where the deploy played at placement time long before.
     */
    public void markDeployed() {
        this.deployFinished = true;
        this.deployStartTick = 0L;
    }

    /** True when the machine is processing (for other client code). */
    public boolean isActive() {
        return activeSupplier.getAsBoolean();
    }

    /** The current boost stage (for other code that needs the speed multiplier). */
    public int stage() {
        return stageSupplier.getAsInt();
    }

    /** The animation name for the current phase, e.g. {@code animation.my_machine.work}. */
    public String animationNameForCurrentPhase() {
        return MachineVisualState.animationName(machineId, currentPhase());
    }

    /**
     * Animation speed multiplier for the current phase: 1.0 for deploy and idle, the stage
     * multiplier for work and overclock.
     */
    public double speedForCurrentPhase() {
        MachineVisualState.Phase phase = currentPhase();
        if (phase == MachineVisualState.Phase.WORK) {
            return MachineVisualState.speedForStage(stageSupplier.getAsInt());
        }
        if (phase == MachineVisualState.Phase.OVERCLOCK) {
            return MachineVisualState.speedForStage(stageSupplier.getAsInt())
                    * MachineVisualState.OVERCLOCK_CLIP_COMPENSATION;
        }
        return 1.0;
    }

    /**
     * Animation state handler called by GeckoLib each frame. Picks the animation for the
     * current visual phase. The deploy animation holds its last frame; idle, work and overclock
     * loop.
     */
    private PlayState handleAnimation(AnimationState<T> state) {
        long currentTick = (long) RenderUtils.getCurrentTick();

        // Record the deploy start tick on the first render pass.
        if (deployStartTick < 0) {
            deployStartTick = currentTick;
        }

        // The deploy animation has finished after deployTicks.
        if (!deployFinished && currentTick >= deployStartTick + deployTicks) {
            deployFinished = true;
        }

        String animName = animationNameForCurrentPhase();
        if (currentPhase() == MachineVisualState.Phase.DEPLOY) {
            // No blend into the deploy: blending started from the rest pose (the finished
            // machine), so a fresh machine showed fully built, snapped to its stowed first frame
            // and only then unfolded ("complete -> shrink -> unfold").
            state.getController().transitionLength(0);
            return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(animName));
        }
        state.getController().transitionLength(PHASE_BLEND_TICKS);
        return state.setAndContinue(RawAnimation.begin().thenLoop(animName));
    }

    /**
     * Handles a particle keyframe. The {@code forge_impact_burst} keyframe placed on the
     * strike frame of the press machines spawns forge sparks and a steam jet at the
     * workpiece face, on the client where the animation is playing.
     */
    private void handleParticleKeyframe(ParticleKeyframeEvent<T> event) {
        if (!FORGE_IMPACT_BURST.equals(event.getKeyframeData().getEffect())) {
            return;
        }
        Level level = owner.getLevel();
        if (level == null || !level.isClientSide) {
            return;
        }
        BlockPos pos = owner.getBlockPos();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.85;
        double z = pos.getZ() + 0.5;
        RandomSource random = level.getRandom();
        // Sparks fly out to the four sides and slightly upward.
        for (int i = 0; i < IMPACT_SPARK_COUNT; i++) {
            double angle = (2.0 * Math.PI * i / IMPACT_SPARK_COUNT)
                    + (random.nextDouble() - 0.5) * 0.5;
            double speed = 0.10 + random.nextDouble() * 0.08;
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            double vy = 0.06 + random.nextDouble() * 0.10;
            level.addParticle(ModParticles.FORGE_SPARK.get(), x, y, z, vx, vy, vz);
        }
        // Steam jets shoot out to the sides and upward.
        double[][] steamVelocities = {
                {-0.16, 0.10, 0.0},
                {0.16, 0.10, 0.0},
                {0.0, 0.22, 0.0}};
        for (int i = 0; i < IMPACT_STEAM_COUNT; i++) {
            double[] velocity = steamVelocities[i % steamVelocities.length];
            double jitter = 0.02;
            level.addParticle(ModParticles.STEAM_JET.get(), x, y, z,
                    velocity[0] + (random.nextDouble() - 0.5) * jitter,
                    velocity[1] + random.nextDouble() * jitter,
                    velocity[2] + (random.nextDouble() - 0.5) * jitter);
        }
    }

    /**
     * Plays animation sound keyframes at balanced factory volumes with a
     * per-machine cooldown instead of GeckoLib's full-volume (1.0F) default.
     */
    private void handleSoundKeyframe(SoundKeyframeEvent<T> event) {
        Level level = owner.getLevel();
        if (level == null || !level.isClientSide) {
            return;
        }
        String effect = event.getKeyframeData().getSound();
        if (effect == null || effect.isEmpty()) {
            return;
        }
        MachineVisualState.Phase phase = currentPhase();
        int cooldown = MachineVisualState.soundKeyframeCooldownTicks(phase, effect);
        long now = level.getGameTime();
        if (cooldown > 0 && now - lastSoundKeyframeTick < cooldown) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(effect);
        if (id == null) {
            return;
        }
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        if (sound == null) {
            return;
        }
        lastSoundKeyframeTick = now;
        float volume = MachineVisualState.soundKeyframeVolume(phase, effect);
        if (phase != MachineVisualState.Phase.DEPLOY) {
            volume *= MachineVisualState.factoryMixGain();
        }
        BlockPos pos = owner.getBlockPos();
        SoundKit.playLocal(level, pos, sound, SoundSource.BLOCKS, volume, 1.0F,
                SoundKit.SPREAD_MECHANISM);
        SoundEvent layer = companionLayerFor(effect);
        if (layer != null) {
            SoundKit.playLocal(level, pos, layer, SoundSource.BLOCKS, volume, 1.0F,
                    SoundKit.SPREAD_MECHANISM);
        }
    }

    private static @Nullable SoundEvent companionLayerFor(String effect) {
        return switch (effect) {
            case "molta:deploy_extend" -> ModSounds.DEPLOY_EXTEND_LAYER.get();
            case "molta:deploy_lock" -> ModSounds.DEPLOY_LOCK_LAYER.get();
            case "molta:bellows_puff" -> ModSounds.BELLOWS_PUFF_LAYER.get();
            case "molta:valve_turn" -> ModSounds.VALVE_TURN_LAYER.get();
            case "molta:automaton_shovel" -> ModSounds.AUTOMATON_SHOVEL_LAYER.get();
            case "molta:automaton_charge" -> ModSounds.AUTOMATON_CHARGE_LAYER.get();
            default -> null;
        };
    }

    /**
     * Registers the animation controller with GeckoLib. Called from the block entity's
     * {@code registerControllers}.
     */
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<T> controller =
                new AnimationController<>(owner, "machine", 0, this::handleAnimation);
        controller.setAnimationSpeedHandler(animatable -> speedForCurrentPhase());
        controller.setSoundKeyframeHandler(this::handleSoundKeyframe);
        controller.setParticleKeyframeHandler(this::handleParticleKeyframe);
        controllers.add(controller);
    }
}
