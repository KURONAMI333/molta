package com.kuronami.molta.registry.blockentity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.BlastDoorPartBlock;
import com.kuronami.molta.registry.block.HeavyBlastDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtils;

import javax.annotation.Nullable;

/**
 * Heavy blast door controller (3x3x1). {@code OPEN} and {@code AUTO_MODE} live
 * in the block state; this entity owns the open/close guard, the proximity
 * auto mode, proxy synchronisation, the slide sound and the door animation.
 */
public class HeavyBlastDoorBlockEntity extends BlockEntity implements GeoBlockEntity {
    private static final int TRANSITION_TICKS = 12;
    private static final double PLAYER_NEAR_RANGE = 3.5;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private int tickCount;
    @Nullable
    private Boolean lastOpenSeen;
    private long transitionEndTick = -1L;

    public HeavyBlastDoorBlockEntity(BlockPos pos, BlockState state) {
        super(com.kuronami.molta.registry.ModBlockEntities.HEAVY_BLAST_DOOR.get(), pos, state);
    }

    public boolean isOpen() {
        BlockState state = getBlockState();
        return state.is(ModBlocks.HEAVY_BLAST_DOOR.get())
                && state.getValue(HeavyBlastDoorBlock.OPEN);
    }

    public boolean isAutoMode() {
        BlockState state = getBlockState();
        return state.is(ModBlocks.HEAVY_BLAST_DOOR.get())
                && state.getValue(HeavyBlastDoorBlock.AUTO_MODE);
    }

    /**
     * Requests a new open state. Closing is refused (returns {@code false}, the
     * door stays open) while any living entity stands inside the doorway volume.
     */
    public boolean setOpen(boolean open) {
        if (level == null || level.isClientSide) {
            return false;
        }
        BlockState state = getBlockState();
        if (!state.is(ModBlocks.HEAVY_BLAST_DOOR.get())) {
            return false;
        }
        if (state.getValue(HeavyBlastDoorBlock.OPEN) == open) {
            return true;
        }
        if (!open && hasLivingEntityInDoorway()) {
            return false;
        }
        level.setBlock(worldPosition, state.setValue(HeavyBlastDoorBlock.OPEN, open), Block.UPDATE_ALL);
        syncPartsOpenState(open);
        MoltaSoundCues.playBlastDoorSlide(level, worldPosition, SoundSource.BLOCKS, 0.50F, 1.0F);
        setChanged();
        return true;
    }

    public boolean toggleManually() {
        return setOpen(!isOpen());
    }

    /** Hammer toggle of {@code AUTO_MODE} on the controller state. */
    public boolean toggleAutoMode() {
        if (level == null) {
            return false;
        }
        BlockState state = getBlockState();
        if (!state.is(ModBlocks.HEAVY_BLAST_DOOR.get())) {
            return false;
        }
        boolean next = !state.getValue(HeavyBlastDoorBlock.AUTO_MODE);
        level.setBlock(worldPosition, state.setValue(HeavyBlastDoorBlock.AUTO_MODE, next), Block.UPDATE_ALL);
        setChanged();
        return true;
    }

    private boolean lastRedstonePowered;

    /**
     * Redstone edge handling, called from the blocks' {@code neighborChanged}:
     * only a signal change acts (rising opens, falling closes subject to the
     * close guard), so unrelated neighbour updates never fight a manual toggle.
     */
    public void onRedstoneUpdate(boolean powered) {
        if (powered == lastRedstonePowered) {
            return;
        }
        lastRedstonePowered = powered;
        setOpen(powered);
    }

    /** True when any of the nine door cells receives a redstone signal. */
    public boolean anyCellPowered() {
        if (level == null) {
            return false;
        }
        BlockState state = getBlockState();
        if (!state.is(ModBlocks.HEAVY_BLAST_DOOR.get())) {
            return false;
        }
        for (BlockPos cellPos : com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, state.getValue(HeavyBlastDoorBlock.FACING), HeavyBlastDoorBlock.FOOTPRINT)) {
            if (level.hasNeighborSignal(cellPos)) {
                return true;
            }
        }
        return false;
    }

    public void serverTick() {
        if (level == null || level.isClientSide) {
            return;
        }
        tickCount++;
        if (tickCount % 5 != 0) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.is(ModBlocks.HEAVY_BLAST_DOOR.get()) || !state.getValue(HeavyBlastDoorBlock.AUTO_MODE)) {
            return;
        }
        boolean open = state.getValue(HeavyBlastDoorBlock.OPEN);
        if (!open) {
            if (isPlayerNearDoor()) {
                setOpen(true);
            }
        } else if (!isPlayerNearDoor() && !anyCellPowered()) {
            setOpen(false);
        }
    }

    /** The 3x3x1 doorway volume plus 0.5 mB of headroom front and back. */
    public AABB doorwayAabb() {
        Direction facing = getBlockState().getValue(HeavyBlastDoorBlock.FACING);
        int minX = worldPosition.getX();
        int minY = worldPosition.getY();
        int minZ = worldPosition.getZ();
        int maxX = worldPosition.getX();
        int maxY = worldPosition.getY();
        int maxZ = worldPosition.getZ();
        for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(facing)) {
            minX = Math.min(minX, worldPosition.getX() + offset.getX());
            minY = Math.min(minY, worldPosition.getY() + offset.getY());
            minZ = Math.min(minZ, worldPosition.getZ() + offset.getZ());
            maxX = Math.max(maxX, worldPosition.getX() + offset.getX());
            maxY = Math.max(maxY, worldPosition.getY() + offset.getY());
            maxZ = Math.max(maxZ, worldPosition.getZ() + offset.getZ());
        }
        if (facing.getAxis() == Direction.Axis.X) {
            return new AABB(minX - 0.5, minY, minZ, maxX + 1.5, maxY + 1, maxZ + 1);
        }
        return new AABB(minX, minY, minZ - 0.5, maxX + 1, maxY + 1, maxZ + 1.5);
    }

    public boolean hasLivingEntityInDoorway() {
        if (level == null) {
            return false;
        }
        return !level.getEntitiesOfClass(LivingEntity.class, doorwayAabb(),
                entity -> !entity.isSpectator() && entity.isAlive()).isEmpty();
    }

    /**
     * True when an authorized entity (a non-spectator player, a vehicle carrying
     * one, or an active friendly Molta automaton/bot) is within 3.5 m of the door.
     */
    public boolean isPlayerNearDoor() {
        if (level == null) {
            return false;
        }
        AABB area = doorwayAabb().inflate(PLAYER_NEAR_RANGE);
        return !level.getEntitiesOfClass(Entity.class, area,
                HeavyBlastDoorBlockEntity::isAuthorizedForAutoOpen).isEmpty();
    }

    private static boolean isAuthorizedForAutoOpen(Entity entity) {
        if (entity instanceof Player player) {
            return !player.isSpectator() && player.isAlive();
        }
        if (entity instanceof com.kuronami.molta.entity.SteamAutomatonEntity automaton) {
            return automaton.isAlive() && !automaton.isDormant();
        }
        if (entity instanceof com.kuronami.molta.entity.HarvesterBotEntity
                || entity instanceof com.kuronami.molta.entity.ScavengerBotEntity) {
            return entity.isAlive();
        }
        for (Entity passenger : entity.getPassengers()) {
            if (isAuthorizedForAutoOpen(passenger)) {
                return true;
            }
        }
        return false;
    }

    /** Copies the controller {@code OPEN} value onto every proxy part, without the close guard. */
    public void syncPartsOpenState() {
        syncPartsOpenState(isOpen());
    }

    private void syncPartsOpenState(boolean open) {
        if (level == null) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.is(ModBlocks.HEAVY_BLAST_DOOR.get())) {
            return;
        }
        Direction facing = state.getValue(HeavyBlastDoorBlock.FACING);
        for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(facing)) {
            BlockPos partPos = worldPosition.offset(offset);
            BlockState partState = level.getBlockState(partPos);
            if (partState.is(ModBlocks.BLAST_DOOR_PART.get())
                    && MachineFootprint.masterPos(partPos, partState).equals(worldPosition)
                    && partState.getValue(BlastDoorPartBlock.OPEN) != open) {
                level.setBlock(partPos, partState.setValue(BlastDoorPartBlock.OPEN, open), Block.UPDATE_ALL);
            }
        }
    }

    private PlayState handleAnimation(AnimationState<HeavyBlastDoorBlockEntity> state) {
        boolean open = isOpen();
        long tick = (long) RenderUtils.getCurrentTick();
        if (lastOpenSeen == null) {
            lastOpenSeen = open;
        }
        if (open != lastOpenSeen) {
            lastOpenSeen = open;
            transitionEndTick = tick + TRANSITION_TICKS;
        }
        if (tick < transitionEndTick) {
            return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(
                    open ? "animation.heavy_blast_door.open" : "animation.heavy_blast_door.close"));
        }
        return state.setAndContinue(RawAnimation.begin().thenLoop(
                open ? "animation.heavy_blast_door.opened" : "animation.heavy_blast_door.closed"));
    }

    @Override
    public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<HeavyBlastDoorBlockEntity> controller =
                new AnimationController<>(this, "door", 0, this::handleAnimation);
        controller.setSoundKeyframeHandler(event -> {
            if (level != null && level.isClientSide) {
                ResourceLocation id = ResourceLocation.tryParse(event.getKeyframeData().getSound());
                if (id != null) {
                    SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
                    if (sound != null) {
                        level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, sound, SoundSource.BLOCKS, 1.0F, 1.0F, false);
                    }
                }
            }
        });
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : HeavyBlastDoorBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
