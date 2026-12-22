package com.kuronami.molta.entity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.item.SeismicSonarHammerItem;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamBuggyItem;
import com.kuronami.molta.logic.BuggyModuleLogic;
import com.kuronami.molta.logic.BuggyPhysicsLogic;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Dwarven steam buggy: a two-seat vehicle with a built-in steam boiler, a
 * coal reserve that feeds it, and a 27-slot cargo hold. Only players may
 * ride (two at most); the seat sits low enough that a rider's eyes stay
 * below a two-block-high ceiling.
 *
 * <p>The controlling player moves the buggy on the client side only
 * ({@link #isControlledByLocalInstance()}); fuel, steam and cargo stay
 * server authoritative. Driver input is read from the {@code Player}
 * fields ({@code xxa} / {@code zza} / {@code jumping} / shift) on both
 * sides — the server receives the same fields through the vanilla input
 * packet.
 */
public class SteamBuggyEntity extends Entity implements ContainerEntity, GeoEntity, PlayerRideableJumping {

    private static final EntityDataAccessor<Integer> DATA_ID_HURT =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ID_HURTDIR =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ID_DAMAGE =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> STEAM_PCT =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LIT =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BOOSTING =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SUPERCHARGED =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_DRILL =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_TANK =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_SONAR =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DRILL_ACTIVE =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int CARGO_SLOTS = 27;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final NonNullList<ItemStack> items = NonNullList.withSize(CARGO_SLOTS, ItemStack.EMPTY);
    private final MoltaFluidTank tank = new MoltaFluidTank(BuggyModuleLogic.TANK_MODULE_CAPACITY_MB);

    private int steamMb;
    private int reserveMb;
    private int hornCooldown;
    private int jumpCooldown;
    /** Client mirror of the jump cooldown so the local jump bar matches the server. */
    private int clientJumpCooldown;
    /** Jump charge released on the client, applied by {@link #controlMovement}. */
    private int pendingJumpPower;
    private int sonarTimer;
    private boolean boostInput;
    private boolean supercharged;
    private float wheelDeg;
    private float prevWheelDeg;
    private double prevX;
    private double prevZ;
    @Nullable
    private ResourceLocation lootTable;
    private long lootTableSeed;

    public SteamBuggyEntity(net.minecraft.world.entity.EntityType<SteamBuggyEntity> type, Level level) {
        super(type, level);
        this.prevX = getX();
        this.prevZ = getZ();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_ID_HURT, 0);
        entityData.define(DATA_ID_HURTDIR, 1);
        entityData.define(DATA_ID_DAMAGE, 0.0F);
        entityData.define(STEAM_PCT, 0);
        entityData.define(LIT, false);
        entityData.define(BOOSTING, false);
        entityData.define(SUPERCHARGED, false);
        entityData.define(HAS_DRILL, false);
        entityData.define(HAS_TANK, false);
        entityData.define(HAS_SONAR, false);
        entityData.define(DRILL_ACTIVE, false);
    }

    // -- state accessors -----------------------------------------------------

    /** Boiler steam in mB (server authoritative). */
    public int getSteamMb() {
        return steamMb;
    }

    /** Sets the boiler charge, clamped to the boiler capacity. */
    public void setSteamMb(int steamMb) {
        this.steamMb = BuggyPhysicsLogic.clampBoiler(steamMb);
    }

    /** Reserve fuel in mB (server authoritative). */
    public int getReserveMb() {
        return reserveMb;
    }

    /** Adds one coal's worth of reserve fuel. Returns reserve after adding. */
    public int addCoalFuel() {
        reserveMb = BuggyPhysicsLogic.addCoalToReserve(reserveMb);
        return reserveMb;
    }

    /** Synced boiler charge percent, 0..100. */
    public int getSteamPct() {
        return entityData.get(STEAM_PCT);
    }

    /** Synced: the engine is burning fuel or consuming steam right now. */
    public boolean isLit() {
        return entityData.get(LIT);
    }

    /** Synced: the driver is boosting. */
    public boolean isBoosting() {
        return entityData.get(BOOSTING);
    }

    /** Synced supercharged state, as carried on the buggy item. */
    public boolean isSupercharged() {
        return entityData.get(SUPERCHARGED);
    }

    /** Sets the supercharged state (persisted and synced). */
    public void setSupercharged(boolean supercharged) {
        this.supercharged = supercharged;
        entityData.set(SUPERCHARGED, supercharged);
    }

    /** Synced: the front tunnel drill module is attached. */
    public boolean hasDrill() {
        return entityData.get(HAS_DRILL);
    }

    /** Synced: the fluid tank module is attached. */
    public boolean hasTank() {
        return entityData.get(HAS_TANK);
    }

    /** Synced: the sonar tower module is attached. */
    public boolean hasSonar() {
        return entityData.get(HAS_SONAR);
    }

    /** Synced: the tunnel drill is spinning. */
    public boolean isDrillActive() {
        return entityData.get(DRILL_ACTIVE);
    }

    /** The 64,000 mB fluid tank carried by the tank module. */
    public MoltaFluidTank getTank() {
        return tank;
    }

    /** Tank fluid capability, exposed only while the tank module is attached. */
    @Nullable
    public MoltaFluidHandler getTankFluidHandler() {
        return hasTank() ? tank : null;
    }

    /** Driver's boost key state (client mirror / server authoritative). */
    public void setBoostInput(boolean boostInput) {
        this.boostInput = boostInput;
    }

    /** Driver's boost key state. */
    public boolean isBoostInput() {
        return boostInput;
    }

    /** Remaining jump cooldown in ticks. */
    @Override
    public int getJumpCooldown() {
        return Math.max(jumpCooldown, clientJumpCooldown);
    }

    /** Current wheel angle in degrees. */
    public float getWheelDeg() {
        return wheelDeg;
    }

    /** Wheel angle at the previous tick, for render interpolation. */
    public float getPrevWheelDeg() {
        return prevWheelDeg;
    }

    /** The first riding player, or {@code null} when no player rides. */
    @Nullable
    public Player getDriver() {
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    // -- riding --------------------------------------------------------------

    @Override
    protected boolean canAddPassenger(Entity entity) {
        return entity instanceof Player && getPassengers().isEmpty();
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return getDriver();
    }

    @Override
    public float maxUpStep() {
        return 1.0F;
    }

    @Override
    public double getPassengersRidingOffset() {
        return BuggyPhysicsLogic.SEAT_Y;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        super.positionRider(passenger, callback);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    protected Item getDropItem() {
        return ModItems.STEAM_BUGGY.get();
    }

    // -- tick / movement -----------------------------------------------------

    @Override
    public boolean fireImmune() {
        return isSupercharged();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isSupercharged() && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            return false;
        }
        if (level().isClientSide || isRemoved()) {
            return true;
        }
        if (isInvulnerableTo(source)) {
            return false;
        }
        setHurtDir(-getHurtDir());
        setHurtTime(10);
        markHurt();
        setDamage(getDamage() + amount * 10.0F);
        gameEvent(GameEvent.ENTITY_DAMAGE, source.getEntity());
        boolean creative = source.getEntity() instanceof Player player
                && player.getAbilities().instabuild;
        if (creative || !(getDamage() > 40.0F)) {
            if (creative) {
                discard();
            }
        } else {
            destroy(source);
        }
        return true;
    }

    public void setHurtTime(int hurtTime) {
        entityData.set(DATA_ID_HURT, hurtTime);
    }

    public void setHurtDir(int hurtDir) {
        entityData.set(DATA_ID_HURTDIR, hurtDir);
    }

    public void setDamage(float damage) {
        entityData.set(DATA_ID_DAMAGE, damage);
    }

    public float getDamage() {
        return entityData.get(DATA_ID_DAMAGE);
    }

    public int getHurtTime() {
        return entityData.get(DATA_ID_HURT);
    }

    public int getHurtDir() {
        return entityData.get(DATA_ID_HURTDIR);
    }

    @Override
    public void animateHurt(float yaw) {
        setHurtDir((int) yaw);
        setHurtTime(10);
        setDamage(getDamage() * 2.0F);
    }

    public void destroy(Item dropItem) {
        kill();
        if (level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            ItemStack itemstack = new ItemStack(dropItem);
            if (getCustomName() != null) {
                itemstack.setHoverName(getCustomName());
            }
            spawnAtLocation(itemstack);
        }
    }

    protected void destroy(DamageSource source) {
        destroy(getDropItem());
    }

    /** Sounds the brass whistle horn: 40 mB of steam, 20 tick cooldown. Server-side only. */
    public boolean soundHorn() {
        if (level().isClientSide() || hornCooldown > 0) {
            return false;
        }
        Player driver = getDriver();
        boolean creative = driver != null && driver.getAbilities().instabuild;
        if (!creative) {
            if (steamMb < 40) {
                return false;
            }
            steamMb = BuggyPhysicsLogic.consumeSteam(steamMb, 40);
        }
        hornCooldown = 20;
        MoltaSoundCues.playWhistleBlast(level(), blockPosition(), SoundSource.BLOCKS, 0.65F, 0.72F);
        if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            Vec3 rear = position().add(getLookAngle().scale(-0.7));
            double x = rear.x;
            double y = getY() + 1.0;
            double z = rear.z;
            serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 6,
                    0.05, 0.15, 0.05, 0.03);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y, z, 8,
                    0.15, 0.1, 0.15, 0.04);
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (hornCooldown > 0) {
            hornCooldown--;
        }
        if (jumpCooldown > 0) {
            jumpCooldown--;
        }
        if (clientJumpCooldown > 0) {
            clientJumpCooldown--;
        }
        Player driver = getDriver();
        boolean boosting = driver != null && driver.zza > 0.0F && boostInput;

        if (!level().isClientSide) {
            if (driver == null) {
                boostInput = false;
            }
            tickServerSteam(driver, boosting);
            tickDrill(driver);
            tickSonar(driver);
        }
        if (isControlledByLocalInstance()) {
            controlMovement(driver, boosting);
        }
        if (!level().isClientSide && getControllingPassenger() == null && !isNoGravity() && !onGround()) {
            Vec3 delta = getDeltaMovement();
            double vy = isSupercharged() && isInLava()
                    ? Math.max(delta.y, 0.0D)
                    : Math.max(delta.y - 0.06D, -3.92D);
            setDeltaMovement(delta.x, vy, delta.z);
            move(MoverType.SELF, getDeltaMovement());
            if (onGround()) {
                setDeltaMovement(delta.x, 0.0D, delta.z);
            }
        }
        updateWheelAngle();
        tickClientExhaust();
    }

    private void tickClientExhaust() {
        if (!level().isClientSide()) {
            return;
        }
        double speed = getDeltaMovement().horizontalDistance();
        boolean moving = speed > 1.0E-3;
        boolean boosting = isBoosting() || isSupercharged();
        if (!moving && !isLit()) {
            return;
        }
        Vec3 look = getLookAngle();
        Vec3 rear = position().add(look.scale(-0.7));
        double x = rear.x;
        double y = getY() + 1.0;
        double z = rear.z;
        if (boosting) {
            if (tickCount % 2 != 0) {
                return;
            }
            double back = -0.12D;
            level().addParticle(ModParticles.STEAM_JET.get(), x, y, z,
                    look.x * back, 0.09, look.z * back);
            level().addParticle(ModParticles.STEAM_JET.get(), x, y + 0.08, z,
                    look.x * back, 0.07, look.z * back);
            level().addParticle(ParticleTypes.SMOKE, x, y + 0.12, z,
                    look.x * back, 0.08, look.z * back);
            return;
        }
        if (moving) {
            // Speed-proportional: faster travel puffs more often and harder.
            int interval = speed > 0.5 ? 2 : 3;
            if (tickCount % interval != 0) {
                return;
            }
            double up = speed > 0.5 ? 0.07 : 0.04;
            level().addParticle(ModParticles.STEAM_JET.get(), x, y, z,
                    look.x * -0.05, up, look.z * -0.05);
            if (speed > 0.5) {
                level().addParticle(ParticleTypes.SMOKE, x, y + 0.08, z,
                        look.x * -0.05, up, look.z * -0.05);
            }
            return;
        }
        // Idling: one small puff every 12 ticks.
        if (tickCount % 12 == 0) {
            level().addParticle(ModParticles.STEAM_WISP.get(), x, y, z, 0.0, 0.03, 0.0);
        }
    }

    private void tickServerSteam(@Nullable Player driver, boolean boosting) {
        int converted = BuggyPhysicsLogic.fuelConversionPerTick(reserveMb, steamMb);
        reserveMb -= converted;
        steamMb += converted;

        boolean driving = driver != null && driver.zza != 0.0F;
        boolean burning = converted > 0;
        boolean nowBoosting = false;
        if (driving && steamMb > 0) {
            int cost = BuggyPhysicsLogic.steamCostPerTick(driver.zza, boosting);
            steamMb = BuggyPhysicsLogic.consumeSteam(steamMb, cost);
            burning = true;
            nowBoosting = boosting && driver.zza > 0.0F;
        }

        entityData.set(STEAM_PCT, BuggyPhysicsLogic.steamPercent(steamMb));
        entityData.set(LIT, burning);
        entityData.set(BOOSTING, nowBoosting);
        entityData.set(SUPERCHARGED, supercharged);
    }

    private void controlMovement(@Nullable Player driver, boolean boosting) {
        if (driver == null) {
            return;
        }
        boolean drilling = isDrillActive();
        if (drilling) {
            setYRot(BuggyModuleLogic.snapYawToCardinal(getYRot()));
        }
        float forward = clampInput(driver.zza);
        float strafe = clampInput(driver.xxa);
        boolean brake = driver.isShiftKeyDown();
        boolean hasSteam = getSteamPct() > 0;

        double target = brake || !hasSteam ? 0.0
                : BuggyPhysicsLogic.targetSpeed(forward, boosting, isSupercharged());
        if (drilling) {
            target = Math.max(-BuggyModuleLogic.DRILL_MAX_SPEED_BPT,
                    Math.min(BuggyModuleLogic.DRILL_MAX_SPEED_BPT, target));
        }

        if (!drilling) {
            float yawDelta = BuggyPhysicsLogic.steerYawDelta(forward, strafe);
            if (yawDelta != 0.0F) {
                setYRot(getYRot() + yawDelta);
            }
        }

        Vec3 look = Vec3.directionFromRotation(0.0F, getYRot());
        Vec3 delta = getDeltaMovement();
        double currentForward = delta.x * look.x + delta.z * look.z;
        double newForward = BuggyPhysicsLogic.approachSpeed(currentForward, target);

        double vy = delta.y;
        if (onGround()) {
            vy = 0.0;
        } else if (isSupercharged() && isInLava()) {
            vy = Math.max(vy, 0.0D);
        } else {
            vy -= 0.06;
        }
        boolean jumped = false;
        if (onGround() && pendingJumpPower > 0) {
            // Vanilla-horse style: the local player releases the charge and the
            // controlled instance applies the impulse itself.
            vy = BuggyModuleLogic.computeJumpVerticalVelocity(pendingJumpPower);
            newForward += BuggyModuleLogic.computeJumpForwardBoost(pendingJumpPower);
            pendingJumpPower = 0;
            clientJumpCooldown = BuggyModuleLogic.JUMP_COOLDOWN_TICKS;
            hasImpulse = true;
            setOnGround(false);
            jumped = true;
        }
        setDeltaMovement(look.x * newForward, vy, look.z * newForward);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) {
            setDeltaMovement(look.x * newForward, jumped ? vy : 0.0, look.z * newForward);
        }
    }

    private static float clampInput(float value) {
        return Math.max(-1.0F, Math.min(1.0F, value));
    }

    /**
     * Advances the wheel angle from this tick's travelled distance. The
     * displacement is measured against {@code xo}/{@code zo} (the position
     * at the start of the tick), falling back to the tracked previous
     * position when the buggy was moved from outside the tick, so wheels
     * also turn correctly for other players' buggies.
     */
    private void updateWheelAngle() {
        Vec3 facing = Vec3.directionFromRotation(0.0F, getYRot());
        double dx = getX() - xo;
        double dz = getZ() - zo;
        double signed = BuggyPhysicsLogic.signedDistance(dx, dz, facing.x, facing.z);
        if (Math.abs(signed) < 1.0E-9) {
            signed = BuggyPhysicsLogic.signedDistance(getX() - prevX, getZ() - prevZ, facing.x, facing.z);
        }
        prevWheelDeg = wheelDeg;
        wheelDeg = BuggyPhysicsLogic.advanceWheelDeg(wheelDeg, signed, BuggyPhysicsLogic.WHEEL_CIRCUMFERENCE_M);
        prevX = getX();
        prevZ = getZ();
    }

    // -- steam jump (PlayerRideableJumping) ----------------------------------

    @Override
    public boolean canJump() {
        // Keep true while ridden so Minecraft's HUD never flickers between the
        // XP bar and the jump bar on bumps or during cooldown (same as AbstractHorse).
        return true;
    }

    @Override
    public void onPlayerJump(int jumpPower) {
        // Client-side charge release: the local instance stores the impulse and
        // controlMovement applies it; the server mirrors it in handleStartJump.
        if (!level().isClientSide() || jumpPower < 10 || getJumpCooldown() > 0 || !onGround()) {
            return;
        }
        pendingJumpPower = BuggyModuleLogic.clampJumpPower(jumpPower);
    }

    @Override
    public void handleStartJump(int jumpPower) {
        if (level().isClientSide() || jumpCooldown > 0 || !onGround()) {
            return;
        }
        Player driver = getDriver();
        boolean creative = driver != null && driver.getAbilities().instabuild;
        if (!creative) {
            if (steamMb < BuggyModuleLogic.JUMP_STEAM_COST_MB) {
                return;
            }
            steamMb -= BuggyModuleLogic.JUMP_STEAM_COST_MB;
        }
        jumpCooldown = BuggyModuleLogic.JUMP_COOLDOWN_TICKS;
        Vec3 look = Vec3.directionFromRotation(0.0F, getYRot());
        double forward = BuggyModuleLogic.computeJumpForwardBoost(jumpPower);
        setDeltaMovement(look.x * forward,
                BuggyModuleLogic.computeJumpVerticalVelocity(jumpPower), look.z * forward);
        hasImpulse = true;
        setOnGround(false);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), getX(), getY() + 0.1D, getZ(),
                    10, 0.3D, 0.0D, 0.3D, 0.0D);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), getX(), getY(), getZ(),
                    12, 0.2D, 0.1D, 0.2D, 0.05D);
        }
        MoltaSoundCues.playSteamPuff(level(), blockPosition(), SoundSource.NEUTRAL, 0.50F, 0.8F);
    }

    @Override
    public void handleStopJump() {
    }

    // -- tunnel drill --------------------------------------------------------

    /** Toggles the tunnel drill; refuses to start with a tank module or a full cargo hold. */
    public boolean toggleDrill(@Nullable Player player) {
        if (level().isClientSide() || !hasDrill()) {
            return false;
        }
        if (!com.kuronami.molta.config.MoltaConfig.buggyDrillEnabled()) {
            if (isDrillActive()) {
                stopDrill(false);
            }
            return false;
        }
        if (isDrillActive()) {
            entityData.set(DRILL_ACTIVE, false);
            return true;
        }
        if (hasTank() || isCargoFull()) {
            warnDrill();
            return false;
        }
        entityData.set(DRILL_ACTIVE, true);
        MoltaSoundCues.playDeployExtend(level(), blockPosition(), SoundSource.BLOCKS, 0.50F, 0.8F);
        return true;
    }

    private void warnDrill() {
        MoltaSoundCues.playReliefHiss(level(), blockPosition(), SoundSource.BLOCKS, 0.50F, 1.4F);
    }

    private void stopDrill(boolean warn) {
        entityData.set(DRILL_ACTIVE, false);
        if (warn) {
            warnDrill();
        }
    }

    private void tickDrill(@Nullable Player driver) {
        if (!isDrillActive()) {
            return;
        }
        if (!com.kuronami.molta.config.MoltaConfig.buggyDrillEnabled()) {
            stopDrill(false);
            return;
        }
        if (!hasDrill() || driver == null) {
            stopDrill(true);
            return;
        }
        if (steamMb < BuggyModuleLogic.DRILL_EXTRA_STEAM_PER_TICK) {
            stopDrill(true);
            return;
        }
        int cardinalIndex = BuggyModuleLogic.cardinalIndex(getYRot());
        for (int[] offset : BuggyModuleLogic.overheadCheckOffsets(cardinalIndex)) {
            BlockPos pos = blockPosition().offset(offset[0], offset[1], offset[2]);
            BlockState state = level().getBlockState(pos);
            if (state.getBlock() instanceof FallingBlock || !state.getFluidState().isEmpty()) {
                stopDrill(true);
                return;
            }
        }
        steamMb -= BuggyModuleLogic.DRILL_EXTRA_STEAM_PER_TICK;
        drillFace(driver, cardinalIndex);
    }

    private void drillFace(Player driver, int cardinalIndex) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ItemStack virtualPick = new ItemStack(Items.IRON_PICKAXE);
        for (int[] offset : BuggyModuleLogic.drillFaceOffsets(cardinalIndex)) {
            BlockPos pos = blockPosition().offset(offset[0], offset[1], offset[2]);
            if (!serverLevel.isLoaded(pos)) {
                continue;
            }
            BlockState state = serverLevel.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            BlockEntity blockEntity = serverLevel.getBlockEntity(pos);
            if (!BuggyModuleLogic.isBlockDrillable(state.getDestroySpeed(serverLevel, pos),
                    state.is(SteamAutomatonEntity.DRILL_BLACKLIST), blockEntity != null)) {
                continue;
            }
            if (!serverLevel.mayInteract(driver, pos)) {
                continue;
            }
            if (driver instanceof ServerPlayer serverPlayer
                    && !MoltaPlatform.get().canBreakBlock(serverLevel, serverPlayer, pos, state)) {
                continue;
            }
            List<ItemStack> drops = Block.getDrops(state, serverLevel, pos, blockEntity, driver, virtualPick);
            if (!canFitAllInCargo(drops)) {
                stopDrill(true);
                return;
            }
            if (serverLevel.destroyBlock(pos, false, driver)) {
                for (ItemStack drop : drops) {
                    insertIntoCargo(drop);
                }
                serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        6, 0.25D, 0.25D, 0.25D, 0.02D);
            }
        }
    }

    private boolean isCargoFull() {
        for (int slot = 0; slot < CARGO_SLOTS; slot++) {
            if (items.get(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Simulates inserting every drop into a copy of the hold before any block is broken. */
    private boolean canFitAllInCargo(List<ItemStack> drops) {
        List<ItemStack> simulated = new ArrayList<>(CARGO_SLOTS);
        for (int slot = 0; slot < CARGO_SLOTS; slot++) {
            simulated.add(items.get(slot).copy());
        }
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) {
                continue;
            }
            int remaining = drop.getCount();
            for (ItemStack existing : simulated) {
                if (remaining <= 0) {
                    break;
                }
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, drop)) {
                    int room = Math.min(existing.getMaxStackSize(), drop.getMaxStackSize()) - existing.getCount();
                    int moved = Math.min(room, remaining);
                    existing.grow(moved);
                    remaining -= moved;
                }
            }
            for (int slot = 0; slot < simulated.size() && remaining > 0; slot++) {
                if (simulated.get(slot).isEmpty()) {
                    ItemStack placed = drop.copyWithCount(Math.min(remaining, drop.getMaxStackSize()));
                    simulated.set(slot, placed);
                    remaining -= placed.getCount();
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private void insertIntoCargo(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < CARGO_SLOTS && !remaining.isEmpty(); slot++) {
            ItemStack existing = items.get(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, remaining)) {
                int room = Math.min(existing.getMaxStackSize(), remaining.getMaxStackSize()) - existing.getCount();
                int moved = Math.min(room, remaining.getCount());
                existing.grow(moved);
                remaining.shrink(moved);
            }
        }
        for (int slot = 0; slot < CARGO_SLOTS && !remaining.isEmpty(); slot++) {
            if (items.get(slot).isEmpty()) {
                items.set(slot, remaining.copy());
                remaining.setCount(0);
            }
        }
    }

    // -- sonar tower ---------------------------------------------------------

    private void tickSonar(@Nullable Player driver) {
        if (!hasSonar() || driver == null) {
            sonarTimer = 0;
            return;
        }
        sonarTimer++;
        if (sonarTimer < BuggyModuleLogic.SONAR_INTERVAL_TICKS) {
            return;
        }
        sonarTimer = 0;
        if (steamMb < BuggyModuleLogic.SONAR_STEAM_COST_MB) {
            return;
        }
        steamMb -= BuggyModuleLogic.SONAR_STEAM_COST_MB;
        if (driver instanceof ServerPlayer serverPlayer) {
            ModNetworking.sendSonarHighlight(serverPlayer, collectOres(), 100);
        }
        MoltaSoundCues.playSonarPing(level(), blockPosition(), SoundSource.BLOCKS, 0.55F, 1.0F);
        if (level() instanceof ServerLevel serverLevel) {
            Vec3 look = Vec3.directionFromRotation(0.0F, getYRot());
            serverLevel.sendParticles(ModParticles.EMBER_MOTE.get(),
                    getX() + look.x, getY() + 1.2D, getZ() + look.z,
                    8, 0.25D, 0.15D, 0.25D, 0.02D);
        }
    }

    /** Ore blocks within {@link BuggyModuleLogic#SONAR_RADIUS}, nearest first, capped at 256. */
    private List<BlockPos> collectOres() {
        BlockPos center = blockPosition();
        int radius = BuggyModuleLogic.SONAR_RADIUS;
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (!level().isLoaded(pos)) {
                continue;
            }
            if (level().getBlockState(pos).is(SeismicSonarHammerItem.ORES_TAG)) {
                found.add(pos.immutable());
            }
        }
        found.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(center)));
        return found.size() > 256 ? new ArrayList<>(found.subList(0, 256)) : found;
    }

    // -- interaction ---------------------------------------------------------

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;

        if (held.is(ModItems.BUGGY_DRILL_MODULE.get())) {
            if (hasDrill()) {
                return InteractionResult.PASS;
            }
            if (!client) {
                entityData.set(HAS_DRILL, true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                MoltaSoundCues.playDeployLock(level(), blockPosition(), SoundSource.BLOCKS, 0.45F, 0.8F);
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (held.is(ModItems.BUGGY_TANK_MODULE.get())) {
            if (hasTank()) {
                return InteractionResult.PASS;
            }
            if (!client) {
                dropCargoAtFeet();
                entityData.set(HAS_TANK, true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                MoltaSoundCues.playDeployLock(level(), blockPosition(), SoundSource.BLOCKS, 0.45F, 0.9F);
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (held.is(ModItems.BUGGY_SONAR_TOWER.get())) {
            if (hasSonar()) {
                return InteractionResult.PASS;
            }
            if (!client) {
                entityData.set(HAS_SONAR, true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                MoltaSoundCues.playDeployLock(level(), blockPosition(), SoundSource.BLOCKS, 0.45F, 1.1F);
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (held.is(ModItems.BUGGY_SUPERCHARGER.get()) && !isSupercharged()) {
            if (!client) {
                setSupercharged(true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                MoltaSoundCues.playDeployLock(level(), blockPosition(), SoundSource.BLOCKS, 0.45F, 1.0F);
            }
            return InteractionResult.sidedSuccess(client);
        }

        // Steam bucket: the boiler gets it first while it has room. Sneaking
        // targets the tank module instead, and a full boiler falls through.
        if (held.is(ModItems.STEAM_BUCKET.get()) && !player.isShiftKeyDown()
                && fillBoilerFromSteamBucket(player, hand, held)) {
            return InteractionResult.sidedSuccess(client);
        }

        if (hasTank() && !held.isEmpty()) {
            if (MoltaTransfer.get().interactWithFluidHandler(player, hand, tank)) {
                return InteractionResult.sidedSuccess(client);
            }
            // Client prediction: a held fluid container must not fall through
            // into a local-only ride; the server owns the tank interaction.
            if (client && (MoltaTransfer.get().findItemFluid(held) != null
                    || held.is(Items.BUCKET))) {
                return InteractionResult.SUCCESS;
            }
        }

        if (hasDrill() && !player.isShiftKeyDown() && held.getItem() instanceof SmithingHammerItem) {
            return toggleDrillFromInteraction(player, client);
        }

        if (player.isShiftKeyDown()) {
            if (held.getItem() instanceof SmithingHammerItem) {
                if (!client) {
                    pickUp(player);
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (hasTank()) {
                return InteractionResult.PASS;
            }
            if (!client) {
                player.openMenu(this);
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (held.is(Items.COAL) || held.is(Items.CHARCOAL)) {
            if (BuggyPhysicsLogic.addCoalToReserve(reserveMb)
                    == BuggyPhysicsLogic.clampReserve(reserveMb)) {
                return InteractionResult.PASS;
            }
            if (!client) {
                addCoalFuel();
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (held.is(ModItems.STEAM_BUCKET.get())) {
            // The early branch handles the boiler fill; reaching here means the
            // boiler is full, so never mount with a steam bucket in hand.
            return InteractionResult.PASS;
        }

        if (canAddPassenger(player)) {
            if (client) {
                return InteractionResult.SUCCESS;
            }
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    /**
     * Hammer right-click (or sneak + empty hand) on a drill-equipped buggy:
     * reuses {@link #toggleDrill(Player)}, adds the off hiss and shows the
     * resulting state on the action bar.
     */
    private InteractionResult toggleDrillFromInteraction(Player player, boolean client) {
        if (client) {
            return InteractionResult.SUCCESS;
        }
        if (toggleDrill(player)) {
            if (!isDrillActive()) {
                MoltaSoundCues.playReliefHiss(level(), blockPosition(), SoundSource.BLOCKS, 0.5F, 1.2F);
            }
            player.displayClientMessage(Component.translatable(
                    isDrillActive() ? "message.molta.buggy_drill_on" : "message.molta.buggy_drill_off"), true);
        }
        return InteractionResult.CONSUME;
    }

    /** Fills the boiler from a steam bucket; false while the boiler has no room. */
    private boolean fillBoilerFromSteamBucket(Player player, InteractionHand hand, ItemStack held) {
        if (BuggyPhysicsLogic.BOILER_CAPACITY_MB - steamMb < BuggyPhysicsLogic.STEAM_BUCKET_MB) {
            return false;
        }
        if (!level().isClientSide) {
            steamMb = BuggyPhysicsLogic.addBucketToBoiler(steamMb);
            if (!player.getAbilities().instabuild) {
                ItemStack empty = new ItemStack(Items.BUCKET);
                if (held.getCount() == 1) {
                    player.setItemInHand(hand, empty);
                } else {
                    held.shrink(1);
                    if (!player.getInventory().add(empty)) {
                        player.drop(empty, false);
                    }
                }
            }
        }
        return true;
    }

    /**
     * Safe pickup: modules and cargo are dropped to the ground first and
     * cleared, then the buggy item (carrying steam and supercharged state)
     * is dropped and the entity discarded. Clearing the flags before
     * discard keeps {@link #remove(RemovalReason)} from dropping the same
     * stacks a second time.
     */
    private void pickUp(Player player) {
        dropCargoAtFeet();
        // The supercharger stays installed on the item form, so pickup keeps it.
        dropModules(false);
        ItemStack buggyItem = new ItemStack(ModItems.STEAM_BUGGY.get());
        SteamBuggyItem.setSteam(buggyItem, steamMb);
        SteamBuggyItem.setSupercharged(buggyItem, supercharged);
        spawnAtLocation(buggyItem);
        discard();
    }

    private void dropCargoAtFeet() {
        for (int slot = 0; slot < CARGO_SLOTS; slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                spawnAtLocation(stack.copy());
                items.set(slot, ItemStack.EMPTY);
            }
        }
    }

    /** Drops one item per attached module and clears the module flags. */
    private void dropModules() {
        dropModules(true);
    }

    /**
     * Drops one item per attached module. With {@code dropSupercharger} the
     * supercharger is also returned to the world (destruction) and cleared;
     * pickup passes false so the buggy item keeps it.
     */
    private void dropModules(boolean dropSupercharger) {
        if (dropSupercharger && isSupercharged()) {
            spawnAtLocation(new ItemStack(ModItems.BUGGY_SUPERCHARGER.get()));
            setSupercharged(false);
        }
        if (hasDrill()) {
            spawnAtLocation(new ItemStack(ModItems.BUGGY_DRILL_MODULE.get()));
        }
        if (hasTank()) {
            spawnAtLocation(new ItemStack(ModItems.BUGGY_TANK_MODULE.get()));
        }
        if (hasSonar()) {
            spawnAtLocation(new ItemStack(ModItems.BUGGY_SONAR_TOWER.get()));
        }
        entityData.set(HAS_DRILL, false);
        entityData.set(HAS_TANK, false);
        entityData.set(HAS_SONAR, false);
        entityData.set(DRILL_ACTIVE, false);
    }

    private boolean hasModules() {
        return hasDrill() || hasTank() || hasSonar();
    }

    /**
     * Drops the cargo and modules only when the reason destroys the buggy.
     * Unloading a chunk or discarding must never spill the hold.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (isRemoved()) {
            return;
        }
        if (!level().isClientSide && reason.shouldDestroy()) {
            if (hasModules() || isSupercharged()) {
                dropModules();
            }
            if (!isChestVehicleEmpty()) {
                Containers.dropContents(level(), this, this);
                clearItemStacks();
            }
        }
        super.remove(reason);
    }

    // -- cargo container -----------------------------------------------------

    @Override
    public NonNullList<ItemStack> getItemStacks() {
        return items;
    }

    @Override
    public void clearItemStacks() {
        for (int slot = 0; slot < CARGO_SLOTS; slot++) {
            items.set(slot, ItemStack.EMPTY);
        }
    }

    @Override
    public int getContainerSize() {
        return CARGO_SLOTS;
    }

    @Override
    public ItemStack getItem(int slot) {
        return getChestVehicleItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return removeChestVehicleItem(slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return removeChestVehicleItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        setChestVehicleItem(slot, stack);
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return isChestVehicleStillValid(player);
    }

    @Override
    public void clearContent() {
        clearChestVehicleContent();
    }

    @Override
    @Nullable
    public ResourceLocation getLootTable() {
        return lootTable;
    }

    @Override
    public void setLootTable(@Nullable ResourceLocation lootTable) {
        this.lootTable = lootTable;
    }

    @Override
    public long getLootTableSeed() {
        return lootTableSeed;
    }

    @Override
    public void setLootTableSeed(long lootTableSeed) {
        this.lootTableSeed = lootTableSeed;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getType().getDescriptionId());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    // -- persistence ---------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        addChestVehicleSaveData(tag);
        tag.putInt("SteamMb", steamMb);
        tag.putInt("ReserveMb", reserveMb);
        tag.putBoolean("Supercharged", supercharged);
        tag.putBoolean("HasDrill", hasDrill());
        tag.putBoolean("HasTank", hasTank());
        tag.putBoolean("HasSonar", hasSonar());
        tag.putBoolean("DrillActive", isDrillActive());
        tag.put("FluidTank", tank.writeToNBT(new CompoundTag()));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        readChestVehicleSaveData(tag);
        steamMb = BuggyPhysicsLogic.clampBoiler(tag.getInt("SteamMb"));
        reserveMb = BuggyPhysicsLogic.clampReserve(tag.getInt("ReserveMb"));
        supercharged = tag.getBoolean("Supercharged");
        entityData.set(SUPERCHARGED, supercharged);
        entityData.set(STEAM_PCT, BuggyPhysicsLogic.steamPercent(steamMb));
        entityData.set(HAS_DRILL, tag.getBoolean("HasDrill"));
        entityData.set(HAS_TANK, tag.getBoolean("HasTank"));
        entityData.set(HAS_SONAR, tag.getBoolean("HasSonar"));
        entityData.set(DRILL_ACTIVE, tag.getBoolean("DrillActive"));
        tank.readFromNBT(tag.getCompound("FluidTank"));
    }

    // -- GeckoLib ------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SteamBuggyEntity> controller =
                new AnimationController<>(this, "controller", 0, state -> {
                    if (isBoosting()) {
                        return state.setAndContinue(RawAnimation.begin().thenLoop("animation.steam_buggy.boost"));
                    }
                    if (isLit() || getWheelDeg() != getPrevWheelDeg()) {
                        return state.setAndContinue(RawAnimation.begin().thenLoop("animation.steam_buggy.drive"));
                    }
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.steam_buggy.idle"));
                });
        controllers.add(controller);
        AnimationController<SteamBuggyEntity> drillController =
                new AnimationController<>(this, "drill_controller", 0, state -> {
                    if (isDrillActive()) {
                        return state.setAndContinue(RawAnimation.begin().thenLoop("animation.steam_buggy.drill"));
                    }
                    return PlayState.STOP;
                });
        controllers.add(drillController);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
