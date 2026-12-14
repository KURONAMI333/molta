package com.kuronami.molta.entity;

import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Dwarven steam automaton: a walking guard golem built around a steam core.
 * It patrols around its home position, engages hostile mobs on sight, and
 * never attacks players or friendly mobs. Coal repairs it; the smithing
 * hammer toggles guard/patrol and (sneaking, when player-built) recovers
 * the core.
 */
public class SteamAutomatonEntity extends PathfinderMob implements GeoEntity {

    private static final EntityDataAccessor<Boolean> GUARDING =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PLAYER_CREATED =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_ANIM_TICKS =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> HOME_POS =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    private static final int ATTACK_ANIM_DURATION = 12;
    private static final double HOME_RETURN_DISTANCE_SQ = 14.0D * 14.0D;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.steam_automaton.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.steam_automaton.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.steam_automaton.attack");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public SteamAutomatonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 20.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARDING, false);
        builder.define(PLAYER_CREATED, false);
        builder.define(ATTACK_ANIM_TICKS, 0);
        builder.define(HOME_POS, Optional.empty());
    }

    // -- synced state ---------------------------------------------------------

    /** True while standing guard near home instead of patrolling. */
    public boolean isGuarding() {
        return entityData.get(GUARDING);
    }

    public void setGuarding(boolean guarding) {
        entityData.set(GUARDING, guarding);
    }

    /** True when a player placed this automaton from a core. */
    public boolean isPlayerCreated() {
        return entityData.get(PLAYER_CREATED);
    }

    public void setPlayerCreated(boolean playerCreated) {
        entityData.set(PLAYER_CREATED, playerCreated);
    }

    /** Home position the automaton patrols around, when set. */
    public Optional<BlockPos> getHomePos() {
        return entityData.get(HOME_POS);
    }

    public void setHomePos(BlockPos homePos) {
        entityData.set(HOME_POS, Optional.ofNullable(homePos));
    }

    /** Remaining ticks of the attack animation (synced for the client). */
    public int getAttackAnimTicks() {
        return entityData.get(ATTACK_ANIM_TICKS);
    }

    // -- AI -------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(2, new MoveTowardsTargetGoal(this, 0.9D, 32.0F));
        this.goalSelector.addGoal(3, new ReturnHomeGoal(this));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isGuarding() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, SteamAutomatonEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> e instanceof Enemy));
    }

    /** Walks back home once it has drifted more than 14 blocks away. */
    private static class ReturnHomeGoal extends Goal {
        private final SteamAutomatonEntity automaton;

        ReturnHomeGoal(SteamAutomatonEntity automaton) {
            this.automaton = automaton;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (automaton.getTarget() != null) {
                return false;
            }
            Optional<BlockPos> home = automaton.getHomePos();
            if (home.isEmpty()) {
                return false;
            }
            return automaton.distanceToSqr(Vec3.atCenterOf(home.get())) > HOME_RETURN_DISTANCE_SQ;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            moveHome();
        }

        @Override
        public void tick() {
            if (automaton.getNavigation().isDone()) {
                moveHome();
            }
        }

        private void moveHome() {
            automaton.getHomePos().ifPresent(home -> {
                PathNavigation navigation = automaton.getNavigation();
                navigation.moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 1.0D);
            });
        }
    }

    // -- tick / effects ---------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            int ticks = entityData.get(ATTACK_ANIM_TICKS);
            if (ticks > 0) {
                entityData.set(ATTACK_ANIM_TICKS, ticks - 1);
            }
            return;
        }
        tickClientSteam();
    }

    /** Thin steam wisps (and the odd flame) from the two rear chimneys. */
    private void tickClientSteam() {
        if (random.nextInt(5) != 0) {
            return;
        }
        Vec3 look = getLookAngle();
        Vec3 forward = new Vec3(look.x, 0.0D, look.z);
        if (forward.lengthSqr() < 1.0E-6D) {
            forward = Vec3.directionFromRotation(0.0F, getYRot());
        }
        forward = new Vec3(forward.x, 0.0D, forward.z).normalize();
        Vec3 back = forward.scale(-0.35D);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        for (double side : new double[]{-0.22D, 0.22D}) {
            Vec3 chimney = position().add(back).add(right.scale(side)).add(0.0D, 1.45D, 0.0D);
            level().addParticle(ModParticles.STEAM_WISP.get(), chimney.x, chimney.y, chimney.z, 0.0D, 0.05D, 0.0D);
            if (random.nextInt(6) == 0) {
                level().addParticle(ParticleTypes.SMALL_FLAME, chimney.x, chimney.y, chimney.z, 0.0D, 0.06D, 0.0D);
            }
        }
    }

    // -- interaction ------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;

        if (held.is(ModItems.SMITHING_HAMMER.get())) {
            if (client) {
                return InteractionResult.sidedSuccess(true);
            }
            if (player.isShiftKeyDown() && (isPlayerCreated() || player.getAbilities().instabuild)) {
                ItemStack core = new ItemStack(ModItems.STEAM_AUTOMATON_CORE.get());
                if (!player.getInventory().add(core)) {
                    player.drop(core, false);
                }
                level().playSound(null, blockPosition(), ModSounds.VALVE_TURN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                discard();
                return InteractionResult.CONSUME;
            }
            setGuarding(!isGuarding());
            setHomePos(blockPosition());
            level().playSound(null, blockPosition(), ModSounds.VALVE_TURN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            return InteractionResult.CONSUME;
        }

        if ((held.is(Items.COAL) || held.is(Items.CHARCOAL)) && getHealth() < getMaxHealth()) {
            if (!client) {
                heal(15.0F);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                level().playSound(null, blockPosition(), ModSounds.STEAM_PUFF.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.2D, getZ(),
                            12, 0.3D, 0.3D, 0.3D, 0.05D);
                    serverLevel.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.2D, getZ(),
                            6, 0.25D, 0.25D, 0.25D, 0.05D);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }

        return super.mobInteract(player, hand);
    }

    // -- combat / survival -------------------------------------------------------

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean result = super.doHurtTarget(target);
        if (result && !level().isClientSide) {
            entityData.set(ATTACK_ANIM_TICKS, ATTACK_ANIM_DURATION);
            level().playSound(null, blockPosition(), ModSounds.HAMMER_STRIKE.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
            Vec3 away = target.position().subtract(position());
            Vec3 horizontal = new Vec3(away.x, 0.0D, away.z);
            if (horizontal.lengthSqr() > 1.0E-6D) {
                Vec3 push = horizontal.normalize().scale(0.35D);
                target.push(push.x, 0.15D, push.z);
            }
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ModParticles.STEAM_JET.get(), target.getX(), target.getY() + 1.0D, target.getZ(),
                        10, 0.25D, 0.25D, 0.25D, 0.06D);
                serverLevel.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + 1.0D, target.getZ(),
                        4, 0.2D, 0.2D, 0.2D, 0.06D);
            }
        }
        return result;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Sealed boiler body: drowning damage never applies.
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        int ingots = 2 + random.nextInt(3);
        spawnAtLocation(new ItemStack(ModItems.CAST_IRON_INGOT.get(), ingots));
        spawnAtLocation(new ItemStack(ModItems.BRONZE_GEAR.get(), 1));
    }

    // -- persistence --------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Guarding", isGuarding());
        tag.putBoolean("PlayerCreated", isPlayerCreated());
        getHomePos().ifPresent(home -> {
            tag.putBoolean("HasHome", true);
            tag.putInt("HomeX", home.getX());
            tag.putInt("HomeY", home.getY());
            tag.putInt("HomeZ", home.getZ());
        });
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setGuarding(tag.getBoolean("Guarding"));
        setPlayerCreated(tag.getBoolean("PlayerCreated"));
        if (tag.getBoolean("HasHome")) {
            setHomePos(new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ")));
        } else {
            setHomePos(null);
        }
    }

    // -- GeckoLib -------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SteamAutomatonEntity> controller =
                new AnimationController<>(this, "controller", 0, this::predicate);
        controllers.add(controller);
    }

    private software.bernie.geckolib.animation.PlayState predicate(AnimationState<SteamAutomatonEntity> state) {
        if (getAttackAnimTicks() > 0) {
            return state.setAndContinue(ATTACK);
        }
        if (state.isMoving()) {
            return state.setAndContinue(WALK);
        }
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
