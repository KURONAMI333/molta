package com.kuronami.molta.entity;

import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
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
import java.util.Objects;
import java.util.Optional;

/**
 * Crop-only farm bot deployed by a {@code steam_harvester_dock}. The dock
 * assigns the target block; the bot walks to it, harvests it through the
 * dock (which pays the steam cost, replants the seed and returns the
 * drops), carries the produce back and empties it into the dock buffer.
 *
 * <p>Only mature crops are ever touched: fully grown {@code CropBlock},
 * nether wart at age 3 and sweet berry bushes at age 3. Logs, leaves,
 * saplings and every other block are left alone. The bot is invulnerable,
 * never despawns on its own, never tramples farmland and returns to its
 * dock when it gets more than 20 blocks away or stuck.
 */
public class HarvesterBotEntity extends PathfinderMob implements GeoEntity {
    public static final int CARGO_SLOTS = 9;
    /** Reach around a crop block centre, in blocks squared. */
    private static final double HARVEST_REACH_SQ = 1.5D * 1.5D;
    private static final double DOCK_DEPOSIT_REACH_SQ = 2.0D * 2.0D;
    private static final double LEASH_DISTANCE_SQ = 20.0D * 20.0D;
    private static final int STUCK_LIMIT_TICKS = 100;
    private static final int HARVEST_ANIM_TICKS = 10;
    private static final int PATH_RETRY_TICKS = 20;

    private static final EntityDataAccessor<Optional<BlockPos>> DOCK_POS =
            SynchedEntityData.defineId(HarvesterBotEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> HARVEST_ANIM =
            SynchedEntityData.defineId(HarvesterBotEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.harvester_bot.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.harvester_bot.walk");
    private static final RawAnimation HARVEST = RawAnimation.begin().thenPlay("animation.harvester_bot.harvest");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ItemStackHandler cargo = new ItemStackHandler(CARGO_SLOTS);

    @Nullable
    private BlockPos harvestTarget;
    private boolean docked;
    private int stuckTicks;
    private int pathRetryTicks;
    private double lastProgressX;
    private double lastProgressZ;

    public HarvesterBotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(false);
        this.lastProgressX = getX();
        this.lastProgressZ = getZ();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DOCK_POS, Optional.empty());
        builder.define(HARVEST_ANIM, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    // -- dock link -----------------------------------------------------------

    @Nullable
    public BlockPos getDockPos() {
        return entityData.get(DOCK_POS).orElse(null);
    }

    public void setDockPos(@Nullable BlockPos dockPos) {
        entityData.set(DOCK_POS, Optional.ofNullable(dockPos));
    }

    /** True while the bot is parked on its dock bay. */
    public boolean isDocked() {
        return docked;
    }

    /** Parks the bot on the dock bay with gravity off and facing the dock yaw. */
    public void snapToDock(SteamHarvesterDockBlockEntity dock) {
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
    private void undock(SteamHarvesterDockBlockEntity dock) {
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

    @Nullable
    public BlockPos getHarvestTarget() {
        return harvestTarget;
    }

    /** Called by the dock: the crop block to work on, or {@code null} to go home. */
    public void setHarvestTarget(@Nullable BlockPos target) {
        if (!Objects.equals(this.harvestTarget, target)) {
            this.harvestTarget = target == null ? null : target.immutable();
            this.stuckTicks = 0;
            this.pathRetryTicks = 0;
            this.getNavigation().stop();
        }
    }

    private boolean isCargoEmpty() {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            if (!cargo.getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** True while at least one cargo slot can still take produce. */
    public boolean hasCargoSpace() {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                return true;
            }
            if (stack.getCount() < Math.min(stack.getMaxStackSize(), cargo.getSlotLimit(slot))) {
                return true;
            }
        }
        return false;
    }

    /** Moves as much of the cargo as fits into {@code target}; keeps the remainder. */
    public void insertCargoInto(IItemHandler target) {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = ItemHandlerHelper.insertItem(target, stack, false);
            cargo.setStackInSlot(slot, remainder);
        }
    }

    /** Spills whatever is left in the cargo into the world. */
    public void dropCargo() {
        if (level().isClientSide()) {
            return;
        }
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemEntity entity = new ItemEntity(level(), getX(), getY() + 0.25D, getZ(), stack.copy());
            entity.setDefaultPickUpDelay();
            level().addFreshEntity(entity);
            cargo.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    // -- work loop -----------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        int anim = entityData.get(HARVEST_ANIM);
        if (anim > 0) {
            entityData.set(HARVEST_ANIM, anim - 1);
        }
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos dockPos = getDockPos();
        if (dockPos == null) {
            dropCargo();
            discard();
            return;
        }
        if (!serverLevel.isLoaded(dockPos)) {
            // Chunk is unloaded: hold position instead of destroying the cargo.
            return;
        }
        if (!(serverLevel.getBlockEntity(dockPos) instanceof SteamHarvesterDockBlockEntity dock)) {
            // The dock is gone: drop the load and stop working.
            dropCargo();
            discard();
            return;
        }
        if (dock.getBotUuid() != null && !dock.getBotUuid().equals(getUUID())) {
            // A newer bot owns this dock (duplicate spawn across a chunk boundary):
            // hand the cargo back and retire quietly.
            insertCargoInto(dock.getInventory());
            dropCargo();
            discard();
            return;
        }
        if (distanceToSqr(dock.getParkingPos()) > LEASH_DISTANCE_SQ) {
            returnToDock(dockPos);
            return;
        }
        if (harvestTarget != null) {
            if (docked) {
                undock(dock);
            }
            tickHarvest(serverLevel, dock, harvestTarget);
        } else {
            tickReturn(dock);
        }
        trackStuck(dockPos);
    }

    private void tickHarvest(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock, BlockPos target) {
        // Never touch anything that is not a mature crop: no logs, leaves or saplings.
        if (!serverLevel.isLoaded(target)
                || !SteamHarvesterDockBlockEntity.isHarvestable(serverLevel.getBlockState(target))) {
            setHarvestTarget(null);
            return;
        }
        Vec3 cropCenter = Vec3.atCenterOf(target);
        if (distanceToSqr(cropCenter) > HARVEST_REACH_SQ) {
            moveTowards(cropCenter);
            return;
        }
        getNavigation().stop();
        List<ItemStack> drops = dock.harvestAt(serverLevel, target);
        setHarvestTarget(null);
        if (drops == null) {
            return;
        }
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) {
                continue;
            }
            ItemStack remainder = ItemHandlerHelper.insertItem(cargo, drop.copy(), false);
            if (!remainder.isEmpty()) {
                ItemEntity entity = new ItemEntity(serverLevel, cropCenter.x, cropCenter.y, cropCenter.z, remainder);
                entity.setDefaultPickUpDelay();
                serverLevel.addFreshEntity(entity);
            }
        }
        entityData.set(HARVEST_ANIM, HARVEST_ANIM_TICKS);
    }

    private void tickReturn(SteamHarvesterDockBlockEntity dock) {
        Vec3 parking = dock.getParkingPos();
        if (isCargoEmpty()) {
            if (docked || distanceToSqr(parking) <= DOCK_DEPOSIT_REACH_SQ) {
                getNavigation().stop();
                snapToDock(dock);
                return;
            }
            moveTowards(parking);
            return;
        }
        if (docked || distanceToSqr(parking) <= DOCK_DEPOSIT_REACH_SQ) {
            getNavigation().stop();
            if (hasRoomIn(dock.getInventory()) || tickCount % 20 == 0) {
                insertCargoInto(dock.getInventory());
            }
            snapToDock(dock);
        } else {
            moveTowards(parking);
        }
    }

    /** True when at least part of the cargo fits into {@code target} right now. */
    private boolean hasRoomIn(IItemHandler target) {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = ItemHandlerHelper.insertItem(target, stack.copy(), true);
            if (remainder.getCount() < stack.getCount()) {
                return true;
            }
        }
        return false;
    }

    private void moveTowards(Vec3 destination) {
        if (pathRetryTicks > 0) {
            pathRetryTicks--;
            return;
        }
        if (!getNavigation().isInProgress()
                && !getNavigation().moveTo(destination.x, destination.y, destination.z, 1.0D)) {
            pathRetryTicks = PATH_RETRY_TICKS;
        }
    }

    /** Teleports home with the cargo intact when a path cannot be finished. */
    private void trackStuck(BlockPos dockPos) {
        if (!getNavigation().isInProgress()) {
            stuckTicks = 0;
            lastProgressX = getX();
            lastProgressZ = getZ();
            return;
        }
        if (tickCount % 20 != 0) {
            return;
        }
        double dx = getX() - lastProgressX;
        double dz = getZ() - lastProgressZ;
        stuckTicks = dx * dx + dz * dz < 0.04D ? stuckTicks + 20 : 0;
        lastProgressX = getX();
        lastProgressZ = getZ();
        if (stuckTicks >= STUCK_LIMIT_TICKS) {
            returnToDock(dockPos);
        }
    }

    private void returnToDock(BlockPos dockPos) {
        getNavigation().stop();
        setHarvestTarget(null);
        if (level() instanceof ServerLevel serverLevel
                && serverLevel.getBlockEntity(dockPos) instanceof SteamHarvesterDockBlockEntity dock) {
            snapToDock(dock);
        } else {
            teleportTo(dockPos.getX() + 0.5D, dockPos.getY() + 0.1875D, dockPos.getZ() + 0.5D);
        }
        stuckTicks = 0;
        pathRetryTicks = 0;
        lastProgressX = getX();
        lastProgressZ = getZ();
    }

    // -- survival ------------------------------------------------------------

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    /** Farm rule: the bot never turns farmland back into dirt. */
    @Override
    public boolean canTrample(BlockState state, BlockPos pos, float fallDistance) {
        return false;
    }

    @Override
    public void checkDespawn() {
        // The dock owns this bot's lifetime; it recalls it when broken.
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    // -- persistence ---------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        BlockPos dockPos = getDockPos();
        if (dockPos != null) {
            tag.putInt("DockX", dockPos.getX());
            tag.putInt("DockY", dockPos.getY());
            tag.putInt("DockZ", dockPos.getZ());
        }
        if (harvestTarget != null) {
            tag.putInt("TargetX", harvestTarget.getX());
            tag.putInt("TargetY", harvestTarget.getY());
            tag.putInt("TargetZ", harvestTarget.getZ());
        }
        tag.put("Cargo", cargo.serializeNBT(registryAccess()));
        tag.putBoolean("Docked", docked);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DockX")) {
            setDockPos(new BlockPos(tag.getInt("DockX"), tag.getInt("DockY"), tag.getInt("DockZ")));
        } else {
            setDockPos(null);
        }
        if (tag.contains("TargetX")) {
            harvestTarget = new BlockPos(tag.getInt("TargetX"), tag.getInt("TargetY"), tag.getInt("TargetZ"));
        }
        if (tag.contains("Cargo")) {
            cargo.deserializeNBT(registryAccess(), tag.getCompound("Cargo"));
        }
        docked = tag.getBoolean("Docked");
        setNoGravity(docked);
        lastProgressX = getX();
        lastProgressZ = getZ();
    }

    // -- GeckoLib ------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 0, this::predicate));
    }

    private PlayState predicate(AnimationState<HarvesterBotEntity> state) {
        if (entityData.get(HARVEST_ANIM) > 0) {
            return state.setAndContinue(HARVEST);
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
