package com.kuronami.molta.entity;

import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.transfer.MoltaItemInventory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    public static final int CARGO_RETURN_USED_SLOTS = 6;
    public static final int CARGO_RETURN_TOTAL_ITEMS = 48;
    public static final int CARGO_PATROL_WAIT_TICKS = 100;
    public static final int IDLE_PATROL_TICKS = 240;
    public static final int PATROL_RESCAN_INTERVAL = 15;
    public static final int PATROL_RADIUS = 7;
    public static final int BLOCKED_CROP_COOLDOWN_TICKS = 400;
    /** Reach around a crop block centre, in blocks squared. */
    private static final double HARVEST_REACH_SQ = 1.5D * 1.5D;
    private static final double DOCK_APPROACH_REACH_SQ = 0.95D * 0.95D;
    private static final double DOCK_PARKING_REACH_SQ = 1.45D * 1.45D;
    private static final double DOCK_SLIDE_STEP = 0.14D;
    private static final float DOCK_YAW_LERP = 0.3F;
    private static final double LEASH_DISTANCE_SQ = 20.0D * 20.0D;
    private static final int STUCK_LIMIT_TICKS = 100;
    private static final int HARVEST_ANIM_TICKS = 10;
    private static final int PATH_RETRY_TICKS = 20;
    private static final double PATROL_SPEED = 0.75D;

    private static final EntityDataAccessor<Optional<BlockPos>> DOCK_POS =
            SynchedEntityData.defineId(HarvesterBotEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> HARVEST_ANIM =
            SynchedEntityData.defineId(HarvesterBotEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.harvester_bot.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.harvester_bot.walk");
    private static final RawAnimation HARVEST = RawAnimation.begin().thenPlay("animation.harvester_bot.harvest");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final BotMoveControl botMoveControl = new BotMoveControl(this);
    private final MoltaItemInventory cargo = new MoltaItemInventory(CARGO_SLOTS);
    private final Map<BlockPos, Long> blockedCrops = new HashMap<>();

    @Nullable
    private BlockPos harvestTarget;
    private boolean docked;
    private boolean docking;
    private boolean undocking;
    private boolean returning;
    private int patrolTicks;
    private int stuckTicks;
    private int pathRetryTicks;
    @Nullable
    private Vec3 wanderTarget;
    private int wanderTimer;
    private double lastProgressX;
    private double lastProgressZ;

    public HarvesterBotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.moveControl = this.botMoveControl;
        this.setPersistenceRequired();
        this.setCanPickUpLoot(false);
        this.lastProgressX = getX();
        this.lastProgressZ = getZ();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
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
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return !docked && !docking && !undocking && super.canUse();
            }
        });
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

    /** True while the bot is heading back to its dock to unload or park. */
    public boolean isReturning() {
        return returning;
    }

    /** True while the entity's vanilla {@code jumping} flag is currently raised. */
    public boolean isJumpingFlag() {
        return this.jumping;
    }

    /** Parks the bot on the dock bay with gravity off and facing the dock yaw. */
    public void snapToDock(SteamHarvesterDockBlockEntity dock) {
        docking = false;
        undocking = false;
        docked = true;
        botMoveControl.cancel();
        setZza(0.0F);
        setXxa(0.0F);
        setSpeed(0.0F);
        setOnGround(true);
        getJumpControl().tick();
        setJumping(false);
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

    /** Starts sliding the bot out of the bay toward the launch cell so it clears the dock hitbox smoothly. */
    private void undock(SteamHarvesterDockBlockEntity dock) {
        if (!docked) {
            docking = false;
            return;
        }
        docking = false;
        docked = false;
        botMoveControl.cancel();
        setZza(0.0F);
        setXxa(0.0F);
        setSpeed(0.0F);
        Level level = level();
        BlockPos front = dock.getBlockPos().relative(dock.getFacing());
        if (level != null && level.isLoaded(front)
                && level.getBlockState(front).getCollisionShape(level, front).isEmpty()) {
            undocking = true;
            setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
        } else {
            undocking = false;
            setNoGravity(false);
        }
    }

    /** Slides straight out to {@code dock.getLaunchPos()} at {@link #DOCK_SLIDE_STEP} blocks/tick; true once clear. */
    private boolean tickUndocking(SteamHarvesterDockBlockEntity dock) {
        getNavigation().stop();
        botMoveControl.cancel();
        setZza(0.0F);
        setXxa(0.0F);
        setSpeed(0.0F);
        setNoGravity(true);
        getJumpControl().tick();
        setJumping(false);
        setDeltaMovement(Vec3.ZERO);
        Level level = level();
        BlockPos front = dock.getBlockPos().relative(dock.getFacing());
        if (level == null || !level.isLoaded(front)
                || !level.getBlockState(front).getCollisionShape(level, front).isEmpty()) {
            snapToDock(dock);
            return false;
        }
        Vec3 launch = dock.getLaunchPos();
        Vec3 current = position();
        Vec3 delta = launch.subtract(current);
        double distance = delta.length();
        setYRot(Mth.rotLerp(DOCK_YAW_LERP, getYRot(), dock.getParkingYaw()));
        if (distance <= DOCK_SLIDE_STEP) {
            setPos(launch.x, launch.y, launch.z);
            undocking = false;
            setNoGravity(false);
            fallDistance = 0.0F;
            return true;
        }
        Vec3 next = current.add(delta.normalize().scale(DOCK_SLIDE_STEP));
        setPos(next.x, next.y, next.z);
        fallDistance = 0.0F;
        return false;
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

    private int usedCargoSlots() {
        int used = 0;
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            if (!cargo.getStackInSlot(slot).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    private int totalCargoItems() {
        int total = 0;
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            total += cargo.getStackInSlot(slot).getCount();
        }
        return total;
    }

    /** True once the load is worth a trip back to the dock. */
    private boolean shouldReturnForCargo() {
        return usedCargoSlots() >= CARGO_RETURN_USED_SLOTS || totalCargoItems() >= CARGO_RETURN_TOTAL_ITEMS;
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
    public void insertCargoInto(MoltaItemHandler target) {
        for (int slot = 0; slot < cargo.getSlots(); slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = MoltaTransfer.insertItem(target, stack, false);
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
        if (returning) {
            undocking = false;
            if (!docked && !docking) {
                setNoGravity(false);
            }
            tickReturn(serverLevel, dock);
        } else if (harvestTarget != null) {
            if (docked) {
                undock(dock);
            }
            if (undocking && !tickUndocking(dock)) {
                return;
            }
            tickHarvest(serverLevel, dock, harvestTarget);
        } else if (undocking) {
            tickUndocking(dock);
        } else {
            tickPatrol(serverLevel, dock);
        }
        trackStuck(dockPos);
    }

    /** True while {@code pos} recently failed to harvest (e.g. protected claim) and is cooling down. */
    public boolean isCropBlocked(BlockPos pos, long gameTime) {
        Long until = blockedCrops.get(pos);
        if (until == null) {
            return false;
        }
        if (gameTime >= until) {
            blockedCrops.remove(pos);
            return false;
        }
        return true;
    }

    private void markCropBlocked(BlockPos pos, long gameTime) {
        blockedCrops.put(pos.immutable(), gameTime + BLOCKED_CROP_COOLDOWN_TICKS);
    }

    @Nullable
    private BlockPos findNextCrop(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock) {
        long now = serverLevel.getGameTime();
        blockedCrops.entrySet().removeIf(entry -> now >= entry.getValue());
        return dock.findNearestHarvestable(serverLevel, position(), pos -> !isCropBlocked(pos, now));
    }

    private void tickHarvest(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock, BlockPos target) {
        // Never touch anything that is not a mature crop: no logs, leaves or saplings.
        if (!serverLevel.isLoaded(target)
                || !dock.isHarvestable(serverLevel, target)
                || isCropBlocked(target, serverLevel.getGameTime())) {
            setHarvestTarget(findNextCrop(serverLevel, dock));
            if (harvestTarget == null) {
                patrolTicks = 0;
            }
            return;
        }
        Vec3 cropCenter = Vec3.atCenterOf(target);
        if (distanceToSqr(cropCenter) > HARVEST_REACH_SQ) {
            moveTowards(cropCenter);
            return;
        }
        getNavigation().stop();
        List<ItemStack> drops = dock.harvestAt(serverLevel, target);
        if (drops == null) {
            if (dock.getSteamAmount() < SteamHarvesterDockBlockEntity.HARVEST_STEAM_MB) {
                setHarvestTarget(null);
                returning = true;
            } else {
                markCropBlocked(target, serverLevel.getGameTime());
                setHarvestTarget(findNextCrop(serverLevel, dock));
                if (harvestTarget == null) {
                    patrolTicks = 0;
                }
            }
            return;
        }
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) {
                continue;
            }
            ItemStack remainder = MoltaTransfer.insertItem(cargo, drop.copy(), false);
            if (!remainder.isEmpty()) {
                ItemEntity entity = new ItemEntity(serverLevel, cropCenter.x, cropCenter.y, cropCenter.z, remainder);
                entity.setDefaultPickUpDelay();
                serverLevel.addFreshEntity(entity);
            }
        }
        entityData.set(HARVEST_ANIM, HARVEST_ANIM_TICKS);
        if (!hasCargoSpace() || shouldReturnForCargo()
                || dock.getSteamAmount() < SteamHarvesterDockBlockEntity.HARVEST_STEAM_MB) {
            harvestTarget = null;
            returning = true;
            patrolTicks = 0;
            wanderTarget = null;
            return;
        }
        BlockPos next = findNextCrop(serverLevel, dock);
        if (next != null) {
            setHarvestTarget(next);
        } else {
            setHarvestTarget(null);
            patrolTicks = 0;
            wanderTarget = null;
            wanderTimer = 0;
        }
    }

    private void tickReturn(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock) {
        setHarvestTarget(null);
        wanderTarget = null;
        Vec3 parking = dock.getParkingPos();
        boolean arrived = false;
        if (!docked) {
            if (!docking) {
                Vec3 approach = dockApproachPos(dock);
                if (distanceToSqr(approach) > DOCK_APPROACH_REACH_SQ
                        && distanceToSqr(parking) > DOCK_PARKING_REACH_SQ) {
                    moveTowardsExact(approach);
                    return;
                }
                docking = true;
                getNavigation().stop();
            }
            if (!tickDocking(dock, parking)) {
                return;
            }
            arrived = true;
        }
        getNavigation().stop();
        if (!isCargoEmpty() && (arrived || tickCount % 20 == 0)) {
            insertCargoInto(dock.getInventory());
        }
        if (!isCargoEmpty()) {
            snapToDock(dock);
            return;
        }
        returning = false;
        patrolTicks = 0;
        wanderTarget = null;
        wanderTimer = 0;
        BlockPos next = dock.getSteamAmount() >= SteamHarvesterDockBlockEntity.HARVEST_STEAM_MB
                && hasCargoSpace() ? findNextCrop(serverLevel, dock) : null;
        if (next != null) {
            setHarvestTarget(next);
            return;
        }
        snapToDock(dock);
    }

    /** Dock-front entry point to walk to; falls back to the bay when the front cell is blocked. */
    private Vec3 dockApproachPos(SteamHarvesterDockBlockEntity dock) {
        Level level = level();
        BlockPos front = dock.getBlockPos().relative(dock.getFacing());
        if (level != null && level.isLoaded(front)
                && level.getBlockState(front).getCollisionShape(level, front).isEmpty()
                && level.getBlockState(front.below()).isFaceSturdy(level, front.below(), Direction.UP)) {
            return Vec3.atBottomCenterOf(front);
        }
        return dock.getParkingPos();
    }

    /** Slides straight onto the bay at most {@link #DOCK_SLIDE_STEP} blocks per tick; true once seated. */
    private boolean tickDocking(SteamHarvesterDockBlockEntity dock, Vec3 parking) {
        getNavigation().stop();
        botMoveControl.cancel();
        setZza(0.0F);
        setXxa(0.0F);
        setSpeed(0.0F);
        setNoGravity(true);
        getJumpControl().tick();
        setJumping(false);
        setDeltaMovement(Vec3.ZERO);
        Vec3 current = position();
        Vec3 delta = parking.subtract(current);
        double distance = delta.length();
        setYRot(Mth.rotLerp(DOCK_YAW_LERP, getYRot(), dock.getParkingYaw()));
        if (distance <= DOCK_SLIDE_STEP) {
            docking = false;
            snapToDock(dock);
            return true;
        }
        Vec3 next = current.add(delta.normalize().scale(DOCK_SLIDE_STEP));
        setPos(next.x, next.y, next.z);
        fallDistance = 0.0F;
        return false;
    }

    /** Wanders slowly near the dock while no crop is ready, then heads home when done or loaded. */
    private void tickPatrol(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock) {
        if (docked) {
            if (!isCargoEmpty()) {
                returning = true;
                return;
            }
            // Already parked on the pedestal: keep it seated and still until the dock assigns work.
            snapToDock(dock);
            patrolTicks = 0;
            wanderTarget = null;
            wanderTimer = 0;
            return;
        }
        boolean lowSteam = dock.getSteamAmount() < SteamHarvesterDockBlockEntity.HARVEST_STEAM_MB;
        if (!isCargoEmpty()) {
            if (lowSteam || shouldReturnForCargo() || !hasCargoSpace()) {
                returning = true;
                getNavigation().stop();
                return;
            }
        }
        patrolTicks++;
        if (patrolTicks % PATROL_RESCAN_INTERVAL == 0 && !lowSteam && hasCargoSpace()) {
            BlockPos next = findNextCrop(serverLevel, dock);
            if (next != null) {
                patrolTicks = 0;
                wanderTarget = null;
                wanderTimer = 0;
                setHarvestTarget(next);
                return;
            }
        }
        if (!isCargoEmpty()) {
            if (patrolTicks >= CARGO_PATROL_WAIT_TICKS) {
                returning = true;
                getNavigation().stop();
                return;
            }
        } else if (patrolTicks >= IDLE_PATROL_TICKS) {
            returning = true;
            getNavigation().stop();
            return;
        }
        wander(serverLevel, dock);
    }

    private void wander(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock) {
        wanderTimer--;
        if (wanderTarget == null || wanderTimer <= 0 || distanceToSqr(wanderTarget) <= 1.0D) {
            wanderTarget = pickWanderTarget(serverLevel, dock);
            wanderTimer = 30 + getRandom().nextInt(41);
            if (wanderTarget == null) {
                getNavigation().stop();
                return;
            }
            if (!getNavigation().moveTo(wanderTarget.x, wanderTarget.y, wanderTarget.z, PATROL_SPEED)) {
                wanderTarget = null;
                wanderTimer = 20;
            }
        }
    }

    /** Picks a walkable spot within {@link #PATROL_RADIUS} of the dock, preferring farmland or crops. */
    @Nullable
    private Vec3 pickWanderTarget(ServerLevel serverLevel, SteamHarvesterDockBlockEntity dock) {
        BlockPos center = dock.getBlockPos();
        Vec3 fallback = null;
        for (int attempt = 0; attempt < 32; attempt++) {
            int dx = getRandom().nextInt(PATROL_RADIUS * 2 + 1) - PATROL_RADIUS;
            int dz = getRandom().nextInt(PATROL_RADIUS * 2 + 1) - PATROL_RADIUS;
            if (dx * dx + dz * dz > PATROL_RADIUS * PATROL_RADIUS) {
                continue;
            }
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos feet = center.offset(dx, dy, dz);
                if (!serverLevel.isLoaded(feet)) {
                    continue;
                }
                BlockPos below = feet.below();
                BlockState ground = serverLevel.getBlockState(below);
                if (ground.isAir() || !ground.getFluidState().isEmpty()) {
                    continue;
                }
                if (!ground.isFaceSturdy(serverLevel, below, Direction.UP)) {
                    continue;
                }
                BlockState feetState = serverLevel.getBlockState(feet);
                BlockState headState = serverLevel.getBlockState(feet.above());
                if (!feetState.getCollisionShape(serverLevel, feet).isEmpty()
                        || !headState.getCollisionShape(serverLevel, feet.above()).isEmpty()) {
                    continue;
                }
                if (!feetState.getFluidState().isEmpty() || !headState.getFluidState().isEmpty()) {
                    continue;
                }
                Vec3 candidate = new Vec3(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
                boolean nearCrop = ground.is(Blocks.FARMLAND)
                        || feetState.getBlock() instanceof CropBlock
                        || feetState.getBlock() instanceof NetherWartBlock
                        || feetState.getBlock() instanceof SweetBerryBushBlock
                        || feetState.is(Blocks.COCOA)
                        || feetState.is(Blocks.SUGAR_CANE)
                        || feetState.is(Blocks.BAMBOO);
                if (nearCrop) {
                    return candidate;
                }
                if (fallback == null) {
                    fallback = candidate;
                }
            }
        }
        return fallback;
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

    /** Navigates with accuracy 0 so the bot enters the dock-front cell instead of stopping 1 block short. */
    private void moveTowardsExact(Vec3 destination) {
        if (pathRetryTicks > 0) {
            pathRetryTicks--;
            return;
        }
        if (getNavigation().isInProgress()) {
            return;
        }
        Path path = getNavigation().createPath(BlockPos.containing(destination), 0);
        if (path != null && getNavigation().moveTo(path, 1.0D)) {
            return;
        }
        if (!getNavigation().moveTo(destination.x, destination.y, destination.z, 1.0D)) {
            pathRetryTicks = PATH_RETRY_TICKS;
        }
    }

    /** Teleports home with the cargo intact when a path cannot be finished. */
    private void trackStuck(BlockPos dockPos) {
        if (docked || docking || undocking) {
            stuckTicks = 0;
            lastProgressX = getX();
            lastProgressZ = getZ();
            return;
        }
        if (!getNavigation().isInProgress() && !returning) {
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
        docking = false;
        undocking = false;
        getNavigation().stop();
        setHarvestTarget(null);
        returning = !isCargoEmpty();
        patrolTicks = 0;
        wanderTarget = null;
        wanderTimer = 0;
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
    // NeoForge IEntityExtension hook (no @Override for pure-vanilla common compile).
    public boolean canTrample(BlockState state, BlockPos pos, float fallDistance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return !docked && !docking && !undocking;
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
        tag.putBoolean("Returning", returning);
        tag.putInt("PatrolTicks", patrolTicks);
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
        docking = false;
        undocking = false;
        returning = tag.getBoolean("Returning");
        patrolTicks = tag.getInt("PatrolTicks");
        if (returning) {
            harvestTarget = null;
        }
        setNoGravity(docked);
        lastProgressX = getX();
        lastProgressZ = getZ();
    }

    /** MoveControl that can cancel a pending jump (JUMPING) so a docked bot never keeps driving forward. */
    private static final class BotMoveControl extends MoveControl {
        BotMoveControl(HarvesterBotEntity mob) {
            super(mob);
        }

        public void cancel() {
            this.operation = MoveControl.Operation.WAIT;
            this.speedModifier = 0.0D;
            this.mob.setSpeed(0.0F);
            this.mob.setZza(0.0F);
            this.mob.setXxa(0.0F);
        }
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
