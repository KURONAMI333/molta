package com.kuronami.molta.entity;

import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamBuggyItem;
import com.kuronami.molta.logic.BuggyPhysicsLogic;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.NonNullList;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.lang.reflect.Field;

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
public class SteamBuggyEntity extends VehicleEntity implements ContainerEntity, GeoEntity {

    private static final EntityDataAccessor<Integer> STEAM_PCT =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LIT =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BOOSTING =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SUPERCHARGED =
            SynchedEntityData.defineId(SteamBuggyEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int CARGO_SLOTS = 27;

    /** The vanilla {@code jumping} field has no public getter in 1.21.1. */
    private static final Field JUMPING_FIELD = findJumpingField();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final NonNullList<ItemStack> items = NonNullList.withSize(CARGO_SLOTS, ItemStack.EMPTY);

    private int steamMb;
    private int reserveMb;
    private int hornCooldown;
    private boolean supercharged;
    private float wheelDeg;
    private float prevWheelDeg;
    private double prevX;
    private double prevZ;
    private ResourceKey<LootTable> lootTable;
    private long lootTableSeed;

    public SteamBuggyEntity(net.minecraft.world.entity.EntityType<SteamBuggyEntity> type, Level level) {
        super(type, level);
        this.prevX = getX();
        this.prevZ = getZ();
    }

    private static Field findJumpingField() {
        try {
            Field field = LivingEntity.class.getDeclaredField("jumping");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("LivingEntity.jumping not found", e);
        }
    }

    /** True while the player holds the jump key (read on both sides). */
    public static boolean isJumpKeyDown(Player player) {
        try {
            return JUMPING_FIELD.getBoolean(player);
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STEAM_PCT, 0);
        builder.define(LIT, false);
        builder.define(BOOSTING, false);
        builder.define(SUPERCHARGED, false);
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
    public boolean canAddPassenger(Entity entity) {
        return entity instanceof Player && getPassengers().size() < 2;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getDriver();
    }

    @Override
    public float maxUpStep() {
        return 1.0F;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        float xOffset = 0.0F;
        if (getPassengers().size() > 1) {
            xOffset = getPassengers().indexOf(entity) == 0 ? -0.35F : 0.35F;
        }
        return new Vec3(xOffset, BuggyPhysicsLogic.SEAT_Y, 0.0)
                .yRot(-getYRot() * ((float) Math.PI / 180.0F));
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

    @Override
    protected Item getDropItem() {
        return ModItems.STEAM_BUGGY.get();
    }

    // -- tick / movement -----------------------------------------------------

    @Override
    public boolean fireImmune() {
        return isSupercharged();
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (isSupercharged() && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            return false;
        }
        return super.hurt(source, amount);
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
        level().playSound(null, blockPosition(), ModSounds.WHISTLE_BLAST.get(),
                SoundSource.BLOCKS, 1.15F, 0.72F);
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
        Player driver = getDriver();
        boolean boosting = driver != null && driver.zza > 0.0F && isJumpKeyDown(driver);

        if (!level().isClientSide) {
            tickServerSteam(driver, boosting);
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
        float forward = clampInput(driver.zza);
        float strafe = clampInput(driver.xxa);
        boolean brake = driver.isShiftKeyDown();
        boolean hasSteam = getSteamPct() > 0;

        double target = brake || !hasSteam ? 0.0
                : BuggyPhysicsLogic.targetSpeed(forward, boosting, isSupercharged());

        if (strafe != 0.0F && forward != 0.0F) {
            setYRot(getYRot() - strafe * 2.2F);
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
        setDeltaMovement(look.x * newForward, vy, look.z * newForward);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) {
            setDeltaMovement(look.x * newForward, 0.0, look.z * newForward);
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

    // -- interaction ---------------------------------------------------------

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;

        if (held.is(ModItems.BUGGY_SUPERCHARGER.get()) && !isSupercharged()) {
            if (!client) {
                setSupercharged(true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                level().playSound(null, blockPosition(), ModSounds.DEPLOY_LOCK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.sidedSuccess(client);
        }

        if (player.isShiftKeyDown()) {
            if (held.getItem() instanceof SmithingHammerItem) {
                if (!client) {
                    pickUp(player);
                }
                return InteractionResult.sidedSuccess(client);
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
            if (BuggyPhysicsLogic.BOILER_CAPACITY_MB - steamMb < BuggyPhysicsLogic.STEAM_BUCKET_MB) {
                return InteractionResult.PASS;
            }
            if (!client) {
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
            return InteractionResult.sidedSuccess(client);
        }

        if (canAddPassenger(player) && player.startRiding(this)) {
            return InteractionResult.sidedSuccess(client);
        }
        return InteractionResult.PASS;
    }

    /**
     * Safe pickup: cargo is dropped to the ground first and cleared, then
     * the buggy item (carrying steam and supercharged state) is dropped and
     * the entity discarded. Clearing before discard keeps
     * {@link #remove(RemovalReason)} from dropping the cargo a second time.
     */
    private void pickUp(Player player) {
        for (int slot = 0; slot < CARGO_SLOTS; slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                spawnAtLocation(stack.copy());
                items.set(slot, ItemStack.EMPTY);
            }
        }
        ItemStack buggyItem = new ItemStack(ModItems.STEAM_BUGGY.get());
        SteamBuggyItem.setSteam(buggyItem, steamMb);
        SteamBuggyItem.setSupercharged(buggyItem, supercharged);
        spawnAtLocation(buggyItem);
        discard();
    }

    /**
     * Drops the cargo only when the reason destroys the buggy. Unloading a
     * chunk or discarding must never spill the hold.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (isRemoved()) {
            return;
        }
        if (!level().isClientSide && reason.shouldDestroy() && !isChestVehicleEmpty()) {
            Containers.dropContents(level(), this, this);
            clearItemStacks();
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
    public ResourceKey<LootTable> getLootTable() {
        return lootTable;
    }

    @Override
    public void setLootTable(@Nullable ResourceKey<LootTable> lootTable) {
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
        addChestVehicleSaveData(tag, registryAccess());
        tag.putInt("SteamMb", steamMb);
        tag.putInt("ReserveMb", reserveMb);
        tag.putBoolean("Supercharged", supercharged);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        readChestVehicleSaveData(tag, registryAccess());
        steamMb = BuggyPhysicsLogic.clampBoiler(tag.getInt("SteamMb"));
        reserveMb = BuggyPhysicsLogic.clampReserve(tag.getInt("ReserveMb"));
        supercharged = tag.getBoolean("Supercharged");
        entityData.set(SUPERCHARGED, supercharged);
        entityData.set(STEAM_PCT, BuggyPhysicsLogic.steamPercent(steamMb));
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
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
