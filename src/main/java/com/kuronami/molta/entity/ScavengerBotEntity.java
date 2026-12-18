package com.kuronami.molta.entity;

import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Small scavenger bot deployed by a {@link SteamScavengerDockBlockEntity}.
 * It gathers dropped items within 14 blocks of its dock, spending 10 mB of
 * dock steam per pickup, carries up to 4 stacks, and returns to the dock to
 * deposit them. It also returns when the cargo is full, no target remains,
 * or the dock cannot accept more items.
 */
public class ScavengerBotEntity extends PathfinderMob implements GeoEntity {
    public static final int CARGO_SLOTS = 4;
    public static final int STEAM_COST_MB = 10;
    public static final double SEARCH_RADIUS = 14.0D;
    public static final int PICKUP_ANIM_TICKS = 8;
    public static final int SEARCH_INTERVAL = 5;
    public static final int STUCK_LIMIT_TICKS = 200;
    public static final double MAX_DOCK_DISTANCE_SQ = 24.0D * 24.0D;
    private static final double PICKUP_RANGE_SQ = 1.5D * 1.5D;
    private static final double DOCK_REACH_SQ = 2.2D * 2.2D;
    private static final double STUCK_PROGRESS_SQ = 0.5D * 0.5D;

    private static final EntityDataAccessor<Integer> PICKUP_TICKS =
            SynchedEntityData.defineId(ScavengerBotEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.scavenger_bot.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("animation.scavenger_bot.walk");
    private static final RawAnimation PICKUP_ANIM = RawAnimation.begin().thenPlay("animation.scavenger_bot.pickup");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ItemStackHandler cargo = new ItemStackHandler(CARGO_SLOTS);
    @Nullable
    private BlockPos dockPos;
    @Nullable
    private ItemEntity targetItem;
    private boolean docked;
    private boolean returning;
    private int searchCooldown;
    private int navRefresh;
    private int stuckTicks;
    @Nullable
    private Vec3 stuckAnchor;

    public ScavengerBotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PICKUP_TICKS, 0);
    }

    @Nullable
    public BlockPos getDockPos() {
        return dockPos;
    }

    public void setDockPos(@Nullable BlockPos pos) {
        this.dockPos = pos == null ? null : pos.immutable();
    }

    public ItemStackHandler getCargo() {
        return cargo;
    }

    /** True while the bot is parked on its dock bay. */
    public boolean isDocked() {
        return docked;
    }

    /** Parks the bot on the dock bay with gravity off and facing the dock yaw. */
    public void snapToDock(SteamScavengerDockBlockEntity dock) {
        docked = true;
        getNavigation().stop();
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        Vec3 parking = dock.getParkingPos();
        setPos(parking.x, parking.y, parking.z);
        float yaw = dock.getParkingYaw();
        setYRot(yaw);
        yRotO = yaw;
        yBodyRot = yaw;
        yBodyRotO = yaw;
        yHeadRot = yaw;
        yHeadRotO = yaw;
        fallDistance = 0.0F;
    }

    /** Releases the bot from the bay; steps out in front when that block is passable. */
    private void undock(SteamScavengerDockBlockEntity dock) {
        if (!docked) {
            return;
        }
        docked = false;
        setNoGravity(false);
        Level level = level();
        if (level == null) {
            return;
        }
        BlockPos front = dock.getBlockPos().relative(dock.getFacing());
        if (level.getBlockState(front).getCollisionShape(level, front).isEmpty()) {
            Vec3 launch = dock.getLaunchPos();
            setPos(launch.x, launch.y, launch.z);
            fallDistance = 0.0F;
        }
    }

    public int getPickupTicks() {
        return entityData.get(PICKUP_TICKS);
    }

    private void setPickupTicks(int ticks) {
        entityData.set(PICKUP_TICKS, Math.max(0, ticks));
    }

    /** True while the bot is carrying items, chasing a target, or returning home. */
    public boolean isWorking() {
        return returning || hasCargo() || targetItem != null;
    }

    public boolean hasCargo() {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            if (!cargo.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private boolean hasCargoSpace() {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < Math.min(cargo.getSlotLimit(slot), stack.getMaxStackSize())) {
                return true;
            }
        }
        return false;
    }

    private boolean cargoFull() {
        return !hasCargoSpace();
    }

    private boolean canStorePartially(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(cargo, stack.copy(), true);
        return remainder.getCount() < stack.getCount();
    }

    @Nullable
    private SteamScavengerDockBlockEntity resolveDock() {
        if (dockPos == null || level() == null || !level().isLoaded(dockPos)) {
            return null;
        }
        return level().getBlockEntity(dockPos) instanceof SteamScavengerDockBlockEntity dock ? dock : null;
    }

    private boolean isAtDock(SteamScavengerDockBlockEntity dock) {
        if (dock == null) {
            return false;
        }
        return distanceToSqr(dock.getParkingPos()) <= DOCK_REACH_SQ;
    }

    /** Drops any remaining cargo at the bot's feet and clears it. */
    public void dropCargo() {
        if (level() == null || level().isClientSide) {
            return;
        }
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemEntity entity = new ItemEntity(level(), getX(), getY() + 0.5D, getZ(), stack.copy());
            entity.setDefaultPickUpDelay();
            level().addFreshEntity(entity);
            cargo.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (getPickupTicks() > 0) {
            setPickupTicks(getPickupTicks() - 1);
        }
        SteamScavengerDockBlockEntity dock = resolveDock();
        if (dock == null) {
            if (dockPos != null && !level().isLoaded(dockPos)) {
                // Chunk is unloaded: hold position instead of destroying the cargo.
                return;
            }
            dropCargo();
            discard();
            return;
        }
        if (dock.getBotUuid() != null && !dock.getBotUuid().equals(getUUID())) {
            // A newer bot owns this dock (duplicate spawn across a chunk boundary):
            // hand the cargo back and retire quietly.
            dock.depositCargoFrom(cargo);
            dropCargo();
            discard();
            return;
        }
        if (dockPos == null) {
            dropCargo();
            discard();
            return;
        }
        if (distanceToSqr(dock.getParkingPos()) > MAX_DOCK_DISTANCE_SQ) {
            teleportHome(dock);
        }
        if (hasCargo() && (cargoFull() || !dock.hasInventoryRoom())) {
            returning = true;
        }
        if (returning) {
            tickReturning(serverLevel, dock);
        } else {
            tickSeeking(serverLevel, dock);
        }
    }

    private void tickSeeking(ServerLevel level, SteamScavengerDockBlockEntity dock) {
        if (hasCargo() && dock.getSteamAmount() < STEAM_COST_MB) {
            returning = true;
            return;
        }
        if (targetItem != null && !isTargetValid(dock, targetItem)) {
            targetItem = null;
        }
        if (targetItem == null) {
            if (searchCooldown > 0) {
                searchCooldown--;
                getNavigation().stop();
                if (docked) {
                    snapToDock(dock);
                }
                return;
            }
            searchCooldown = SEARCH_INTERVAL;
            targetItem = findNearestItem(level, dock);
            if (targetItem == null) {
                if (hasCargo() || !isAtDock(dock)) {
                    returning = true;
                } else {
                    getNavigation().stop();
                    if (docked) {
                        snapToDock(dock);
                    }
                }
                return;
            }
        }
        if (!hasCargo() && (dock.getSteamAmount() < STEAM_COST_MB || !dock.hasInventoryRoom())) {
            targetItem = null;
            if (isAtDock(dock)) {
                getNavigation().stop();
                if (docked) {
                    snapToDock(dock);
                }
            } else {
                returning = true;
            }
            return;
        }
        if (!hasCargoSpace()) {
            targetItem = null;
            returning = true;
            return;
        }
        if (docked) {
            undock(dock);
        }
        if (distanceToSqr(targetItem) <= PICKUP_RANGE_SQ) {
            getNavigation().stop();
            tryPickup(level, dock);
            return;
        }
        navRefresh--;
        if (navRefresh <= 0 || getNavigation().isDone()) {
            getNavigation().moveTo(targetItem, 1.0D);
            navRefresh = 10;
        }
        getLookControl().setLookAt(targetItem, 30.0F, 30.0F);
        trackStuck(dock);
    }

    private void tickReturning(ServerLevel level, SteamScavengerDockBlockEntity dock) {
        targetItem = null;
        if (docked || isAtDock(dock)) {
            getNavigation().stop();
            if (hasCargo() && (dock.hasInventoryRoom() || tickCount % 20 == 0)) {
                dock.depositCargoFrom(cargo);
            }
            if (!hasCargo()) {
                returning = false;
                searchCooldown = 0;
            }
            snapToDock(dock);
            resetStuck();
            return;
        }
        navRefresh--;
        if (navRefresh <= 0 || getNavigation().isDone()) {
            Vec3 parking = dock.getParkingPos();
            getNavigation().moveTo(parking.x, parking.y, parking.z, 1.0D);
            navRefresh = 10;
        }
        trackStuck(dock);
    }

    private boolean isTargetValid(SteamScavengerDockBlockEntity dock, ItemEntity item) {
        return item.isAlive() && !item.isRemoved() && !item.getItem().isEmpty() && !item.hasPickUpDelay()
                && dock.canAcceptItem(item.getItem()) && canStorePartially(item.getItem());
    }

    @Nullable
    private ItemEntity findNearestItem(ServerLevel level, SteamScavengerDockBlockEntity dock) {
        if (dockPos == null) {
            return null;
        }
        AABB area = new AABB(dockPos).inflate(SEARCH_RADIUS);
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, area, item -> isTargetValid(dock, item));
        ItemEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (ItemEntity item : items) {
            double dist = distanceToSqr(item);
            if (dist < best) {
                best = dist;
                nearest = item;
            }
        }
        return nearest;
    }

    private void tryPickup(ServerLevel level, SteamScavengerDockBlockEntity dock) {
        ItemEntity item = targetItem;
        targetItem = null;
        if (item == null || !isTargetValid(dock, item)) {
            return;
        }
        ItemStack stack = item.getItem();
        ItemStack simulated = ItemHandlerHelper.insertItemStacked(cargo, stack.copy(), true);
        int canTake = stack.getCount() - simulated.getCount();
        if (canTake <= 0) {
            return;
        }
        if (!dock.consumeSteam(STEAM_COST_MB)) {
            if (hasCargo()) {
                returning = true;
            }
            return;
        }
        ItemStack offer = stack.copyWithCount(canTake);
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(cargo, offer, false);
        int inserted = canTake - remainder.getCount();
        if (inserted <= 0) {
            return;
        }
        ItemStack left = stack.copyWithCount(stack.getCount() - inserted);
        if (left.isEmpty()) {
            item.discard();
        } else {
            item.setItem(left);
        }
        setPickupTicks(PICKUP_ANIM_TICKS);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.4F,
                0.9F + level.getRandom().nextFloat() * 0.2F);
        resetStuck();
        searchCooldown = SEARCH_INTERVAL;
        if (cargoFull() || !dock.hasInventoryRoom()) {
            returning = true;
        }
    }

    private void trackStuck(SteamScavengerDockBlockEntity dock) {
        if (stuckAnchor == null || distanceToSqr(stuckAnchor) > STUCK_PROGRESS_SQ) {
            stuckAnchor = position();
            stuckTicks = 0;
            return;
        }
        stuckTicks++;
        if (stuckTicks >= STUCK_LIMIT_TICKS) {
            teleportHome(dock);
            resetStuck();
        }
    }

    private void resetStuck() {
        stuckTicks = 0;
        stuckAnchor = null;
    }

    private void teleportHome(SteamScavengerDockBlockEntity dock) {
        getNavigation().stop();
        targetItem = null;
        navRefresh = 0;
        snapToDock(dock);
        resetStuck();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (dockPos != null) {
            tag.putBoolean("HasDock", true);
            tag.putInt("DockX", dockPos.getX());
            tag.putInt("DockY", dockPos.getY());
            tag.putInt("DockZ", dockPos.getZ());
        }
        tag.putBoolean("Returning", returning);
        tag.putBoolean("Docked", docked);
        if (level() != null) {
            tag.put("Cargo", cargo.serializeNBT(level().registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("HasDock")) {
            dockPos = new BlockPos(tag.getInt("DockX"), tag.getInt("DockY"), tag.getInt("DockZ"));
        } else {
            dockPos = null;
        }
        returning = tag.getBoolean("Returning");
        docked = tag.getBoolean("Docked");
        setNoGravity(docked);
        if (tag.contains("Cargo") && level() != null) {
            cargo.deserializeNBT(level().registryAccess(), tag.getCompound("Cargo"));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 4, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<ScavengerBotEntity> state) {
        if (getPickupTicks() > 0) {
            return state.setAndContinue(PICKUP_ANIM);
        }
        if (state.isMoving()) {
            return state.setAndContinue(WALK_ANIM);
        }
        return state.setAndContinue(IDLE_ANIM);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
