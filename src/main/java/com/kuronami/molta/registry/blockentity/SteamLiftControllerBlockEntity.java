package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.entity.LiftCabinEntity;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.keyframe.event.builtin.AutoPlayingSoundKeyframeHandler;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Steam lift controller block entity: a 4,000 mB fill-only steam tank, a
 * vertical rail scan (max 64 blocks) in its own column, up to 16 call-button
 * floors adjacent to that column, and ownership of the single lift cabin.
 * Steam is consumed at 4 mB/t only while the cabin is moving.
 */
public class SteamLiftControllerBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int STEAM_CAPACITY_MB = 4000;
    public static final int STEAM_PER_TICK = 4;
    public static final int MAX_RAIL_SPAN = 64;
    public static final int MAX_FLOORS = 16;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final FluidTank steamTank = new FluidTank(STEAM_CAPACITY_MB,
            stack -> SteamLiftControllerBlockEntity.isSteam(stack));
    private final IFluidHandler externalFluidHandler = new FillOnlyHandler();

    private double targetY;
    private boolean moving;
    private boolean lastSyncedMoving;

    public SteamLiftControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_LIFT_CONTROLLER.get(), pos, state);
        this.targetY = pos.getY();
    }

    static boolean isSteam(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid.is(STEAM_TAG);
    }

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public double getTargetY() {
        return targetY;
    }

    public boolean isMovingNow() {
        return moving;
    }

    /** Sends the cabin to floor {@code floorY} (absolute block Y). */
    public void requestFloor(double floorY) {
        this.targetY = floorY;
        setChanged();
        LiftCabinEntity cabin = findCabin();
        if (cabin != null) {
            cabin.setTargetY(floorY);
        }
    }

    @Override
    public boolean isActive() {
        return moving;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, steamTank.getFluidAmount() / (float) STEAM_CAPACITY_MB));
    }

    @Override
    public IFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel)) {
            return;
        }
        List<Integer> railYs = scanRailYs();
        LiftCabinEntity cabin = findCabin();
        if (cabin == null && !railYs.isEmpty()) {
            cabin = spawnCabin(railYs.get(0));
        }
        boolean nowMoving = false;
        if (cabin != null) {
            cabin.setTargetY(targetY);
            nowMoving = Math.abs(cabin.getY() - targetY) > 0.001;
            if (nowMoving) {
                if (steamTank.getFluidAmount() >= STEAM_PER_TICK) {
                    steamTank.drain(STEAM_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
                    setChanged();
                } else {
                    // Out of steam: hold position until refuelled.
                    cabin.setTargetY(cabin.getY());
                    targetY = cabin.getY();
                    nowMoving = false;
                }
            }
        }
        moving = nowMoving;
        if (moving != lastSyncedMoving) {
            lastSyncedMoving = moving;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private List<Integer> scanRailYs() {
        List<Integer> ys = new ArrayList<>();
        for (int dy = -MAX_RAIL_SPAN; dy <= MAX_RAIL_SPAN; dy++) {
            if (ys.size() >= MAX_RAIL_SPAN) {
                break;
            }
            BlockPos pos = worldPosition.offset(0, dy, 0);
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (level.getBlockState(pos).getBlock() == ModBlocks.STEAM_LIFT_RAIL.get()
                    || level.getBlockState(pos).getBlock() == ModBlocks.STEAM_LIFT_CONTROLLER.get()) {
                ys.add(pos.getY());
            }
        }
        ys.sort(Integer::compareTo);
        return ys;
    }

    /** Call-button floor Ys adjacent to the rail column (max 16). */
    public List<Integer> scanFloorYs() {
        List<Integer> floors = new ArrayList<>();
        for (int railY : scanRailYs()) {
            BlockPos railPos = new BlockPos(worldPosition.getX(), railY, worldPosition.getZ());
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = railPos.relative(dir);
                if (!level.isLoaded(neighbor)) {
                    continue;
                }
                if (level.getBlockState(neighbor).getBlock() == ModBlocks.STEAM_LIFT_CALL_BUTTON.get()
                        && !floors.contains(railY)) {
                    floors.add(railY);
                }
            }
            if (floors.size() >= MAX_FLOORS) {
                break;
            }
        }
        return floors;
    }

    /** Discards the cabin owned by this controller, if one is present. */
    public void removeOwnedCabin() {
        LiftCabinEntity cabin = findCabin();
        if (cabin != null) {
            cabin.discard();
        }
    }

    @Nullable
    private LiftCabinEntity findCabin() {
        AABB box = new AABB(worldPosition.getX() - 1.0, worldPosition.getY() - MAX_RAIL_SPAN - 1.0,
                worldPosition.getZ() - 1.0,
                worldPosition.getX() + 2.0, worldPosition.getY() + MAX_RAIL_SPAN + 2.0,
                worldPosition.getZ() + 2.0);
        List<LiftCabinEntity> cabins = level.getEntitiesOfClass(LiftCabinEntity.class, box);
        return cabins.isEmpty() ? null : cabins.get(0);
    }

    @Nullable
    private LiftCabinEntity spawnCabin(double y) {
        LiftCabinEntity cabin = ModEntities.LIFT_CABIN.get().create(level);
        if (cabin == null) {
            return null;
        }
        cabin.moveTo(worldPosition.getX() + 0.5, y, worldPosition.getZ() + 0.5);
        cabin.setTargetY(y);
        level.addFreshEntity(cabin);
        return cabin;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SteamLiftControllerBlockEntity> controller =
                new AnimationController<>(this, "controller", 0, this::handleAnimation);
        controller.setSoundKeyframeHandler(new AutoPlayingSoundKeyframeHandler<>());
        controllers.add(controller);
    }

    private PlayState handleAnimation(AnimationState<SteamLiftControllerBlockEntity> state) {
        if (moving) {
            return state.setAndContinue(RawAnimation.begin()
                    .thenLoop("animation.steam_lift_controller.work"));
        }
        return state.setAndContinue(RawAnimation.begin()
                .thenLoop("animation.steam_lift_controller.idle"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.putDouble("TargetY", targetY);
        tag.putBoolean("Moving", moving);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("TargetY")) {
            targetY = tag.getDouble("TargetY");
        }
        moving = tag.getBoolean("Moving");
        lastSyncedMoving = moving;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>
            getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Fill-only steam view: external machines can push steam in, never pull it out. */
    private final class FillOnlyHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? steamTank.getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return STEAM_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && isSteam(stack);
        }

        @Override
        public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
            if (resource.isEmpty() || !isSteam(resource)) {
                return 0;
            }
            int filled = steamTank.fill(resource, action);
            if (filled > 0 && action == IFluidHandler.FluidAction.EXECUTE) {
                setChanged();
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, IFluidHandler.FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, IFluidHandler.FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
