package com.kuronami.molta.registry.blockentity;

import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamPlacerBlock;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Steam placer: spends {@value #STEAM_COST_MB} mB of steam to place a buffered
 * {@link BlockItem} directly in front of its facing. Pauses while redstone-powered.
 */
public class SteamPlacerBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int CAPACITY_MB = 4000;
    public static final int STEAM_COST_MB = 25;
    public static final int BUFFER_SLOTS = 9;
    public static final int PLACE_INTERVAL_TICKS = 15;
    private static final int BLOCKED_COOLDOWN_TICKS = 20;
    private static final int ACTIVE_PULSE_TICKS = 10;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "steam"));
    private static final GameProfile FAKE_PROFILE = new GameProfile(
            UUID.nameUUIDFromBytes("molta-steam-placer".getBytes(StandardCharsets.UTF_8)), "Molta");

    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB, SteamPlacerBlockEntity::isSteamFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaItemInventory inventory = new MoltaItemInventory(BUFFER_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final MoltaFluidHandler externalFluidHandler = new FillOnlyFluidHandler();
    private final MoltaItemHandler externalItemHandler = new InsertOnlyItemHandler();

    private final MachineAnimation<SteamPlacerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    private boolean active;
    private boolean lastSyncedActive;
    private int activePulseTicks;
    private int tickCount;
    private int blockedCooldown;
    @Nullable
    private Player fakePlayer;

    public SteamPlacerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_PLACER.get(), pos, state);
    }

    public static boolean isSteamFluid(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || stack.is(STEAM_TAG);
    }

    public MoltaFluidTank getSteamTank() {
        return tank;
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public MoltaItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    public boolean isActive() {
        return active;
    }

    public int getComparatorSignal() {
        int filled = 0;
        int totalCap = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            int max = stack.isEmpty() ? 64 : stack.getMaxStackSize();
            totalCap += max;
            filled += stack.getCount();
        }
        if (filled <= 0 || totalCap <= 0) {
            return 0;
        }
        return Math.min(15, 1 + (filled * 14) / totalCap);
    }

    /** Drops buffered items at {@code pos}; called when the block is broken. */
    public void dropMachineContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                net.minecraft.world.entity.item.ItemEntity entity = new net.minecraft.world.entity.item.ItemEntity(
                        level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!MachineFootprint.isCascadeSuppressed() && !HammerPickupHelper.isSuppressingDrop(pos)) {
            dropMachineContents(level, pos);
        }
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (activePulseTicks > 0) {
            activePulseTicks--;
        }
        if (blockedCooldown > 0) {
            blockedCooldown--;
        }
        if (blockedCooldown <= 0 && tickCount % PLACE_INTERVAL_TICKS == 0
                && !serverLevel.hasNeighborSignal(worldPosition)
                && tank.getFluidAmount() >= STEAM_COST_MB) {
            tryPlaceNextBlock(serverLevel);
        }
        active = activePulseTicks > 0;
        if (active != lastSyncedActive) {
            lastSyncedActive = active;
            setChanged();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void tryPlaceNextBlock(ServerLevel serverLevel) {
        Direction facing = getBlockState().getValue(SteamPlacerBlock.FACING);
        BlockPos targetPos = worldPosition.relative(facing);
        if (!serverLevel.isLoaded(targetPos)) {
            return;
        }
        BlockState existing = serverLevel.getBlockState(targetPos);
        if (!existing.isAir() && !existing.canBeReplaced()) {
            return;
        }
        int slot = findFirstBlockItemSlot();
        if (slot < 0) {
            return;
        }
        ItemStack buffered = inventory.getStackInSlot(slot);
        if (!isPlaceableBlockItem(buffered)) {
            return;
        }
        BlockItem blockItem = (BlockItem) buffered.getItem();
        Player fake = fakePlayer(serverLevel);
        orientFakePlayer(fake, facing);
        Direction clickFace = facing == Direction.DOWN ? Direction.UP : facing.getOpposite();
        BlockState placedAgainst = serverLevel.getBlockState(targetPos.relative(clickFace.getOpposite()));
        if (!MoltaPlatform.get().canPlaceBlock(serverLevel, fake, targetPos, clickFace, placedAgainst)) {
            blockedCooldown = BLOCKED_COOLDOWN_TICKS;
            return;
        }
        ItemStack single = buffered.copyWithCount(1);
        fake.setItemSlot(EquipmentSlot.MAINHAND, single);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(targetPos), clickFace, targetPos, false);
        BlockPlaceContext placeCtx = new BlockPlaceContext(fake, InteractionHand.MAIN_HAND, single, hit);
        InteractionResult result = blockItem.place(placeCtx);
        fake.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (result.consumesAction()) {
            buffered.shrink(1);
            inventory.setStackInSlot(slot, buffered.isEmpty() ? ItemStack.EMPTY : buffered);
            tank.drain(STEAM_COST_MB, MoltaFluidHandler.FluidAction.EXECUTE);
            activePulseTicks = ACTIVE_PULSE_TICKS;
            serverLevel.playSound(null, targetPos, ModSounds.DEPLOY_EXTEND.get(),
                    SoundSource.BLOCKS, 0.45F, 1.15F);
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                    targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5,
                    4, 0.2, 0.2, 0.2, 0.02);
            setChanged();
        } else {
            blockedCooldown = BLOCKED_COOLDOWN_TICKS;
        }
    }

    private static boolean isPlaceableBlockItem(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getItem() instanceof BlockItem
                && !(stack.getItem() instanceof net.minecraft.world.item.SolidBucketItem);
    }

    private void orientFakePlayer(Player fake, Direction facing) {
        float yaw = switch (facing) {
            case NORTH -> 180.0F;
            case SOUTH -> 0.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            case UP, DOWN -> 0.0F;
        };
        float pitch = switch (facing) {
            case UP -> -90.0F;
            case DOWN -> 90.0F;
            default -> 0.0F;
        };
        fake.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        fake.setYRot(yaw);
        fake.setXRot(pitch);
        fake.yRotO = yaw;
        fake.xRotO = pitch;
        fake.setYHeadRot(yaw);
    }

    private int findFirstBlockItemSlot() {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (isPlaceableBlockItem(stack)) {
                return i;
            }
        }
        return -1;
    }

    private Player fakePlayer(ServerLevel serverLevel) {
        if (fakePlayer == null || fakePlayer.level() != serverLevel) {
            fakePlayer = MoltaPlatform.get().getFakePlayer(serverLevel, FAKE_PROFILE);
        }
        return fakePlayer;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        inventory.save(tag.child("Inventory"));
        tank.save(tag.child("SteamTank"));
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("Inventory").ifPresent(inventory::load);
        tag.child("SteamTank").ifPresent(tank::load);
        active = tag.getBooleanOr("Active", false);
        lastSyncedActive = active;
        if (tag.getBooleanOr("Deployed", false)) {
            CompoundTag deployedTag = new CompoundTag();
            deployedTag.putBoolean("Deployed", true);
            animation.loadDeployTag(deployedTag);
        }
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    /** Fill-only external view: pipes push steam in, never pull it out. */
    private final class FillOnlyFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? SteamPlacerBlockEntity.this.tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && isSteamFluid(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isSteamFluid(resource)) {
                return 0;
            }
            return SteamPlacerBlockEntity.this.tank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return tank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            tank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            tank.onFinalCommit();
        }
    }

    /** Insert-only external view: pipes and hoppers feed BlockItems to place. */
    private final class InsertOnlyItemHandler implements MoltaItemHandler {
        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isPlaceableBlockItem(stack)) {
                return stack;
            }
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isPlaceableBlockItem(stack);
        }

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(inventory);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, inventory);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(inventory);
        }
    }
}
