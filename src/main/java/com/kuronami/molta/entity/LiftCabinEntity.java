package com.kuronami.molta.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Steam lift cabin: players ride it as entity passengers (max 2) while it
 * travels vertically toward its target Y at 0.25 blocks per tick. Every tick
 * resets passengers' fall distance so riders never accumulate fall damage
 * and never trigger the flight kick on servers with allow-flight=false.
 */
public class LiftCabinEntity extends Entity implements GeoEntity {

    private static final EntityDataAccessor<Float> TARGET_Y =
            SynchedEntityData.defineId(LiftCabinEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> MOVING =
            SynchedEntityData.defineId(LiftCabinEntity.class, EntityDataSerializers.BOOLEAN);

    public static final double SPEED_PER_TICK = 0.25;
    public static final int MAX_PASSENGERS = 2;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public LiftCabinEntity(EntityType<LiftCabinEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TARGET_Y, (float) getY());
        builder.define(MOVING, false);
    }

    public double getTargetY() {
        return entityData.get(TARGET_Y);
    }

    public void setTargetY(double targetY) {
        entityData.set(TARGET_Y, (float) targetY);
    }

    public boolean isMoving() {
        return entityData.get(MOVING);
    }

    @Override
    public boolean canAddPassenger(Entity entity) {
        return entity instanceof Player && getPassengers().size() < MAX_PASSENGERS;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        boolean client = level().isClientSide;
        if (canAddPassenger(player) && player.startRiding(this)) {
            return InteractionResult.sidedSuccess(client);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void tick() {
        super.tick();
        double targetY = getTargetY();
        double dy = targetY - getY();
        boolean moving = Math.abs(dy) > 0.001;
        entityData.set(MOVING, moving);
        if (moving) {
            double step = Math.max(-SPEED_PER_TICK, Math.min(SPEED_PER_TICK, dy));
            move(MoverType.SELF, new Vec3(0.0, step, 0.0));
        }
        for (Entity passenger : getPassengers()) {
            passenger.resetFallDistance();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("TargetY", getTargetY());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("TargetY")) {
            setTargetY(tag.getDouble("TargetY"));
        }
    }

    @Override
    public void registerControllers(
            software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<LiftCabinEntity> controller =
                new AnimationController<>(this, "controller", 0, state -> {
                    if (isMoving()) {
                        return state.setAndContinue(
                                RawAnimation.begin().thenLoop("animation.steam_lift_cabin.move"));
                    }
                    return state.setAndContinue(
                            RawAnimation.begin().thenLoop("animation.steam_lift_cabin.idle"));
                });
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
