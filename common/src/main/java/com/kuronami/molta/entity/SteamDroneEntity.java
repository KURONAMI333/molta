package com.kuronami.molta.entity;

import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Steam delivery drone launched by a {@link SteamDronePortBlockEntity}.
 * Climbs above the route, cruises horizontally to the target port, descends
 * to deliver cargo and then returns to its origin port with any leftover
 * cargo. Every position and cargo is persisted in NBT so a chunk reload
 * mid-flight never loses items or fluid.
 */
public class SteamDroneEntity extends Entity implements GeoEntity {

    public static final int MAX_CARGO_STACKS = 9;
    public static final int MAX_CARGO_FLUID_MB = 4000;
    public static final double CRUISE_SPEED = 0.65;
    public static final double CLIMB_SPEED = 0.25;
    public static final double LAND_SPEED = 0.25;
    public static final double CRUISE_HEIGHT_OFFSET = 7.5;
    /** Landing/spawn height above the port block base, just over the pad surface. */
    public static final double LANDING_Y_OFFSET = 10.6 / 16.0;
    public static final double CRUISE_ARRIVE_DISTANCE = 0.7;
    public static final int MAX_FLIGHT_TICKS = 3600;

    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(SteamDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE_ANIM =
            RawAnimation.begin().thenLoop("animation.steam_drone.idle");
    private static final RawAnimation FLY_ANIM =
            RawAnimation.begin().thenLoop("animation.steam_drone.fly");

    public enum FlightPhase {
        TAKEOFF,
        CRUISE,
        LAND,
        RETURN_TAKEOFF,
        RETURN_CRUISE,
        RETURN_LAND
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private BlockPos originPos = BlockPos.ZERO;
    private BlockPos targetPos = BlockPos.ZERO;
    private List<ItemStack> cargoItems = new ArrayList<>();
    private MoltaFluidStack cargoFluid = MoltaFluidStack.EMPTY;
    private FlightPhase phase = FlightPhase.TAKEOFF;
    private int flightAgeTicks;
    private boolean returnLanded;
    private int returnRetryTicks;

    public SteamDroneEntity(EntityType<? extends SteamDroneEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Nullable
    public static SteamDroneEntity spawnForFlight(ServerLevel serverLevel, BlockPos originPos, BlockPos targetPos,
            List<ItemStack> cargoItems, MoltaFluidStack cargoFluid) {
        if (originPos == null || targetPos == null) {
            return null;
        }
        SteamDroneEntity drone = ModEntities.STEAM_DRONE.get().create(serverLevel);
        if (drone == null) {
            return null;
        }
        drone.originPos = originPos.immutable();
        drone.targetPos = targetPos.immutable();
        drone.cargoItems = new ArrayList<>();
        if (cargoItems != null) {
            for (ItemStack stack : cargoItems) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (drone.cargoItems.size() >= MAX_CARGO_STACKS) {
                    break;
                }
                drone.cargoItems.add(stack.copy());
            }
        }
        MoltaFluidStack fluidCopy = cargoFluid == null || cargoFluid.isEmpty()
                ? MoltaFluidStack.EMPTY : cargoFluid.copy();
        if (!fluidCopy.isEmpty() && fluidCopy.getAmount() > MAX_CARGO_FLUID_MB) {
            fluidCopy.setAmount(MAX_CARGO_FLUID_MB);
        }
        drone.cargoFluid = fluidCopy;
        drone.phase = FlightPhase.TAKEOFF;
        drone.flightAgeTicks = 0;
        Vec3 spawnPad = landingCenter(serverLevel, originPos);
        drone.setPos(spawnPad.x, spawnPad.y + LANDING_Y_OFFSET, spawnPad.z);
        if (!serverLevel.addFreshEntity(drone)) {
            return null;
        }
        return drone;
    }

    /**
     * Center of a port's 2x1x2 landing pad in world coordinates. Falls back to
     * the controller cell center when no steam drone port stands at {@code portPos}.
     */
    private static Vec3 landingCenter(ServerLevel serverLevel, BlockPos portPos) {
        double x = portPos.getX() + 0.5;
        double z = portPos.getZ() + 0.5;
        if (serverLevel.isLoaded(portPos)) {
            BlockState state = serverLevel.getBlockState(portPos);
            if (state.getBlock() instanceof SteamDronePortBlock) {
                Direction facing = state.getValue(SteamDronePortBlock.FACING);
                Direction rightDir = facing.getClockWise();
                Direction backDir = facing.getOpposite();
                x = portPos.getX() + 0.5 + 0.5 * rightDir.getStepX() + 0.5 * backDir.getStepX();
                z = portPos.getZ() + 0.5 + 0.5 * rightDir.getStepZ() + 0.5 * backDir.getStepZ();
            }
        }
        return new Vec3(x, portPos.getY(), z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FLYING, false);
    }

    public boolean isFlying() {
        return entityData.get(FLYING);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    public FlightPhase getFlightPhase() {
        return phase;
    }

    public BlockPos getOriginPos() {
        return originPos;
    }

    public BlockPos getTargetPos() {
        return targetPos;
    }

    public List<ItemStack> getCargoItems() {
        return cargoItems;
    }

    public MoltaFluidStack getCargoFluid() {
        return cargoFluid;
    }

    private double cruiseY() {
        return Math.max(originPos.getY(), targetPos.getY()) + CRUISE_HEIGHT_OFFSET;
    }

    private static boolean isAirbornePhase(FlightPhase phase) {
        return phase == FlightPhase.TAKEOFF || phase == FlightPhase.CRUISE
                || phase == FlightPhase.RETURN_TAKEOFF || phase == FlightPhase.RETURN_CRUISE;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            spawnClientTrail();
            return;
        }
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        flightAgeTicks++;
        if (flightAgeTicks > MAX_FLIGHT_TICKS) {
            abortToOrigin(serverLevel);
            return;
        }
        switch (phase) {
            case TAKEOFF -> tickClimb(FlightPhase.CRUISE);
            case CRUISE -> tickCruise(serverLevel, targetPos, FlightPhase.LAND);
            case LAND -> tickLand(serverLevel);
            case RETURN_TAKEOFF -> tickClimb(FlightPhase.RETURN_CRUISE);
            case RETURN_CRUISE -> tickCruise(serverLevel, originPos, FlightPhase.RETURN_LAND);
            case RETURN_LAND -> tickReturnLand(serverLevel);
        }
        boolean flyingNow = isAirbornePhase(phase);
        if (isFlying() != flyingNow) {
            entityData.set(FLYING, flyingNow);
        }
    }

    private void tickClimb(FlightPhase nextPhase) {
        double top = cruiseY();
        double nextY = getY() + CLIMB_SPEED;
        if (nextY >= top) {
            setPos(getX(), top, getZ());
            phase = nextPhase;
        } else {
            setPos(getX(), nextY, getZ());
        }
    }

    private void tickCruise(ServerLevel serverLevel, BlockPos destination, FlightPhase nextPhase) {
        Vec3 center = landingCenter(serverLevel, destination);
        double targetX = center.x;
        double targetZ = center.z;
        double dx = targetX - getX();
        double dz = targetZ - getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal <= CRUISE_ARRIVE_DISTANCE) {
            setPos(targetX, cruiseY(), targetZ);
            phase = nextPhase;
            return;
        }
        double step = Math.min(CRUISE_SPEED, horizontal);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        setPos(getX() + dx / horizontal * step, cruiseY(), getZ() + dz / horizontal * step);
    }

    private void tickLand(ServerLevel serverLevel) {
        if (!serverLevel.isLoaded(targetPos)) {
            // Chunk not loaded: hold in place instead of reading a missing block entity.
            return;
        }
        Vec3 pad = landingCenter(serverLevel, targetPos);
        double landingX = pad.x;
        double landingY = targetPos.getY() + LANDING_Y_OFFSET;
        double landingZ = pad.z;
        double nextY = getY() - LAND_SPEED;
        if (nextY <= landingY + 1.0e-4) {
            setPos(landingX, landingY, landingZ);
            deliverToTarget(serverLevel);
        } else {
            setPos(landingX, nextY, landingZ);
        }
    }

    private void deliverToTarget(ServerLevel serverLevel) {
        if (serverLevel.getBlockEntity(targetPos) instanceof SteamDronePortBlockEntity target) {
            List<ItemStack> leftoverItems = target.receiveItems(cargoItems);
            cargoItems = leftoverItems == null ? new ArrayList<>() : new ArrayList<>(leftoverItems);
            MoltaFluidStack leftoverFluid = target.receiveFluid(cargoFluid);
            cargoFluid = leftoverFluid == null ? MoltaFluidStack.EMPTY : leftoverFluid;
        }
        phase = FlightPhase.RETURN_TAKEOFF;
    }

    private void tickReturnLand(ServerLevel serverLevel) {
        if (!serverLevel.isLoaded(originPos)) {
            // Chunk not loaded: hold in place instead of reading a missing block entity.
            return;
        }
        Vec3 pad = landingCenter(serverLevel, originPos);
        double landingX = pad.x;
        double landingY = originPos.getY() + LANDING_Y_OFFSET;
        double landingZ = pad.z;
        if (!returnLanded) {
            double nextY = getY() - LAND_SPEED;
            if (nextY <= landingY + 1.0e-4) {
                setPos(landingX, landingY, landingZ);
                returnLanded = true;
            } else {
                setPos(landingX, nextY, landingZ);
            }
        }
        if (returnLanded) {
            finishReturnLanding(serverLevel);
        }
    }

    private void finishReturnLanding(ServerLevel serverLevel) {
        if (!(serverLevel.getBlockEntity(originPos) instanceof SteamDronePortBlockEntity origin)) {
            // The origin port is gone: nothing can receive the cargo, so drop it.
            dropRemainingCargo();
            cargoFluid = MoltaFluidStack.EMPTY;
            discard();
            return;
        }
        returnRetryTicks++;
        boolean attempt = returnRetryTicks == 1 || returnRetryTicks % 20 == 0;
        if (attempt) {
            List<ItemStack> leftoverItems = origin.receiveItems(cargoItems);
            cargoItems = leftoverItems == null ? new ArrayList<>() : new ArrayList<>(leftoverItems);
            MoltaFluidStack leftoverFluid = origin.receiveFluid(cargoFluid);
            cargoFluid = leftoverFluid == null ? MoltaFluidStack.EMPTY : leftoverFluid;
        }
        if (cargoItems.isEmpty() && cargoFluid.isEmpty()) {
            origin.clearActiveDrone(getUUID());
            discard();
            return;
        }
        // The port cannot take everything yet: hover above the pad and retry every 20 ticks.
        Vec3 pad = landingCenter(serverLevel, originPos);
        setPos(pad.x, originPos.getY() + 1.6, pad.z);
    }

    private void abortToOrigin(ServerLevel serverLevel) {
        Vec3 pad = landingCenter(serverLevel, originPos);
        setPos(pad.x, originPos.getY() + LANDING_Y_OFFSET, pad.z);
        finishReturnLanding(serverLevel);
    }

    private void dropRemainingCargo() {
        for (ItemStack stack : cargoItems) {
            if (stack != null && !stack.isEmpty()) {
                spawnAtLocation(stack, 0.5F);
            }
        }
        cargoItems.clear();
    }

    private void spawnClientTrail() {
        if (!isFlying() || tickCount % 3 != 0) {
            return;
        }
        RandomSource random = level().getRandom();
        level().addParticle(ModParticles.STEAM_WISP.get(),
                getX() + (random.nextDouble() - 0.5) * 0.3,
                getY() - 0.15,
                getZ() + (random.nextDouble() - 0.5) * 0.3,
                0.0, -0.01, 0.0);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("OriginPos", originPos.asLong());
        tag.putLong("TargetPos", targetPos.asLong());
        tag.putString("Phase", phase.name());
        tag.putInt("FlightAge", flightAgeTicks);
        ListTag itemsTag = new ListTag();
        for (ItemStack stack : cargoItems) {
            if (stack != null && !stack.isEmpty()) {
                itemsTag.add(stack.save(registryAccess()));
            }
        }
        tag.put("CargoItems", itemsTag);
        tag.put("CargoFluid", cargoFluid.saveOptional(registryAccess()));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("OriginPos")) {
            originPos = BlockPos.of(tag.getLong("OriginPos"));
        }
        if (tag.contains("TargetPos")) {
            targetPos = BlockPos.of(tag.getLong("TargetPos"));
        }
        phase = FlightPhase.TAKEOFF;
        if (tag.contains("Phase")) {
            try {
                phase = FlightPhase.valueOf(tag.getString("Phase"));
            } catch (IllegalArgumentException ignored) {
                phase = FlightPhase.TAKEOFF;
            }
        }
        flightAgeTicks = tag.getInt("FlightAge");
        cargoItems = new ArrayList<>();
        ListTag itemsTag = tag.getList("CargoItems", Tag.TAG_COMPOUND);
        for (int i = 0; i < itemsTag.size() && cargoItems.size() < MAX_CARGO_STACKS; i++) {
            ItemStack stack = ItemStack.parse(registryAccess(), itemsTag.getCompound(i))
                    .orElse(ItemStack.EMPTY);
            if (!stack.isEmpty()) {
                cargoItems.add(stack);
            }
        }
        cargoFluid = tag.contains("CargoFluid")
                ? MoltaFluidStack.parseOptional(registryAccess(), tag.getCompound("CargoFluid"))
                : MoltaFluidStack.EMPTY;
        if (!cargoFluid.isEmpty() && cargoFluid.getAmount() > MAX_CARGO_FLUID_MB) {
            cargoFluid.setAmount(MAX_CARGO_FLUID_MB);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 2,
                state -> state.setAndContinue(isFlying() ? FLY_ANIM : IDLE_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
