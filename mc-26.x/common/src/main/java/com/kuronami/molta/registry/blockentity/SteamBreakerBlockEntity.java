package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.logic.AutomatonRoleLogic;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.block.SteamBreakerBlock;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Steam breaker: spends 10 mB/t for 20 ticks to drill the block directly in
 * front of its facing (drops are computed with a bare diamond pickaxe and
 * respect the drill blacklist / hardness ceiling). Drops are held in a
 * 9-slot buffer and pushed to adjacent item pipes or the inventory behind
 * the breaker; a full buffer stalls mining without wasting steam.
 */
public class SteamBreakerBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int CAPACITY_MB = 4000;
    public static final int STEAM_PER_TICK = 10;
    public static final int MINING_TICKS = 20;
    public static final int BUFFER_SLOTS = 9;
    public static final int PUSH_INTERVAL = 10;
    private static final int PROTECTION_COOLDOWN_TICKS = 20;
    private static final int OUTPUT_BLOCKED_COOLDOWN_TICKS = 20;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "steam"));
    private static final GameProfile FAKE_PROFILE = new GameProfile(
            UUID.nameUUIDFromBytes("molta-steam-breaker".getBytes(StandardCharsets.UTF_8)), "Molta");

    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB, SteamBreakerBlockEntity::isSteamFluid) {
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
    private final MoltaItemHandler externalItemHandler = new ExtractOnlyItemHandler();

    private final MachineAnimation<SteamBreakerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    private boolean active;
    private boolean lastSyncedActive;
    private int tickCount;
    private int miningTicks;
    private int cooldownTicks;
    private int blockedCooldown;
    @Nullable
    private BlockPos miningPos;
    @Nullable
    private Player fakePlayer;

    public SteamBreakerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_BREAKER.get(), pos, state);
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

    public int getMiningTicks() {
        return miningTicks;
    }

    /** Drops buffered items at {@code pos}; called when the block is broken. */
    public void dropMachineContents(net.minecraft.world.level.Level level, BlockPos pos) {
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
        active = false;
        Direction facing = getBlockState().getValue(SteamBreakerBlock.FACING);
        BlockPos targetPos = worldPosition.relative(facing);
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        if (blockedCooldown > 0) {
            blockedCooldown--;
        } else if (cooldownTicks <= 0 && canMine(serverLevel, targetPos)
                && tank.getFluidAmount() >= STEAM_PER_TICK) {
            if (!targetPos.equals(miningPos)) {
                miningPos = targetPos.immutable();
                miningTicks = 0;
                setChanged();
            }
            if (miningTicks + 1 < MINING_TICKS) {
                tank.drain(STEAM_PER_TICK, MoltaFluidHandler.FluidAction.EXECUTE);
                miningTicks++;
                active = true;
                setChanged();
            } else {
                tryFinishMining(serverLevel, targetPos);
            }
        } else if (miningPos != null || miningTicks != 0) {
            miningPos = null;
            miningTicks = 0;
            setChanged();
        }

        if (active != lastSyncedActive) {
            lastSyncedActive = active;
            setChanged();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (tickCount % PUSH_INTERVAL == 0) {
            pushOutputs(serverLevel, facing);
        }
    }

    private void tryFinishMining(ServerLevel serverLevel, BlockPos targetPos) {
        BlockState state = serverLevel.getBlockState(targetPos);
        Player fake = fakePlayer(serverLevel);
        fake.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        if (!MoltaPlatform.get().canBreakBlock(serverLevel, fake, targetPos, state)) {
            miningPos = null;
            miningTicks = 0;
            cooldownTicks = PROTECTION_COOLDOWN_TICKS;
            setChanged();
            return;
        }
        List<ItemStack> drops = Block.getDrops(state, serverLevel, targetPos,
                serverLevel.getBlockEntity(targetPos), fake, miningTool());
        if (!canStoreAll(drops)) {
            // Buffer full: hold progress without consuming more steam.
            blockedCooldown = OUTPUT_BLOCKED_COOLDOWN_TICKS;
            return;
        }
        tank.drain(STEAM_PER_TICK, MoltaFluidHandler.FluidAction.EXECUTE);
        active = true;
        serverLevel.removeBlock(targetPos, false);
        serverLevel.levelEvent(2001, targetPos, Block.getId(state));
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) {
                continue;
            }
            ItemStack leftover = MoltaTransfer.insertItemStacked(inventory, drop.copy(), false);
            if (!leftover.isEmpty()) {
                Block.popResource(serverLevel, targetPos, leftover);
            }
        }
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(),
                targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5,
                8, 0.3, 0.3, 0.3, 0.05);
        miningPos = null;
        miningTicks = 0;
        setChanged();
    }

    private boolean canMine(ServerLevel serverLevel, BlockPos pos) {
        if (!serverLevel.isLoaded(pos)) {
            return false;
        }
        BlockState state = serverLevel.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getBlock() instanceof MachinePartBlock) {
            return false;
        }
        boolean hasBlockEntity = state.hasBlockEntity() || serverLevel.getBlockEntity(pos) != null;
        boolean blacklisted = state.is(SteamAutomatonEntity.DRILL_BLACKLIST);
        return AutomatonRoleLogic.isMineableHardness(state.getDestroySpeed(serverLevel, pos),
                hasBlockEntity, blacklisted);
    }

    private boolean canStoreAll(List<ItemStack> drops) {
        if (drops.isEmpty()) {
            return true;
        }
        MoltaItemInventory preview = new MoltaItemInventory(BUFFER_SLOTS);
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            preview.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
        }
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) {
                continue;
            }
            ItemStack remainder = MoltaTransfer.insertItemStacked(preview, drop.copy(), false);
            if (!remainder.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private Player fakePlayer(ServerLevel serverLevel) {
        if (fakePlayer == null || fakePlayer.level() != serverLevel) {
            fakePlayer = MoltaPlatform.get().getFakePlayer(serverLevel, FAKE_PROFILE);
            fakePlayer.setItemSlot(EquipmentSlot.MAINHAND, miningTool());
        }
        return fakePlayer;
    }

    private static ItemStack miningTool() {
        return new ItemStack(Items.DIAMOND_PICKAXE);
    }

    private void pushOutputs(ServerLevel serverLevel, Direction facing) {
        boolean movedAny = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (Direction dir : Direction.values()) {
                if (remaining.isEmpty()) {
                    break;
                }
                BlockPos neighborPos = worldPosition.relative(dir);
                if (!serverLevel.isLoaded(neighborPos)) {
                    continue;
                }
                if (!(serverLevel.getBlockEntity(neighborPos) instanceof ItemPipeBlockEntity pipe)) {
                    continue;
                }
                Direction pipeSide = dir.getOpposite();
                if (pipe.connection(pipeSide) != PipeConnection.NORMAL) {
                    continue;
                }
                ItemStack simulated = pipe.pushIntoNetwork(remaining.copy(), pipeSide, true);
                int insertable = remaining.getCount() - simulated.getCount();
                if (insertable <= 0) {
                    continue;
                }
                ItemStack offer = remaining.copyWithCount(insertable);
                ItemStack left = pipe.pushIntoNetwork(offer, pipeSide, false);
                int moved = insertable - left.getCount();
                if (moved > 0) {
                    remaining.shrink(moved);
                    movedAny = true;
                }
            }
            if (!remaining.isEmpty()) {
                BlockPos backPos = worldPosition.relative(facing.getOpposite());
                if (serverLevel.isLoaded(backPos)) {
                    MoltaItemHandler back = MoltaTransfer.get().findBlockItem(serverLevel, backPos, facing);
                    if (back != null) {
                        ItemStack left = MoltaTransfer.insertItem(back, remaining.copy(), false);
                        int moved = remaining.getCount() - left.getCount();
                        if (moved > 0) {
                            remaining.shrink(moved);
                            movedAny = true;
                        }
                    }
                }
            }
            if (remaining.getCount() != stack.getCount()) {
                inventory.setStackInSlot(slot, remaining);
            }
        }
        if (movedAny) {
            setChanged();
        }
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
        tag.putInt("MiningTicks", miningTicks);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("Inventory").ifPresent(inventory::load);
        tag.child("SteamTank").ifPresent(tank::load);
        active = tag.getBooleanOr("Active", false);
        lastSyncedActive = active;
        miningTicks = tag.getIntOr("MiningTicks", 0);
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
            return tank == 0 ? SteamBreakerBlockEntity.this.tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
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
            return SteamBreakerBlockEntity.this.tank.fill(resource, action);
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

    /** Extract-only external view: pipes and hoppers pull drops, never insert. */
    private final class ExtractOnlyItemHandler implements MoltaItemHandler {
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
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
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
