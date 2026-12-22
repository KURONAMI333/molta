package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.menu.LargeBronzeVaultMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;

/**
 * Large Bronze Vault monument controller: 540 item slots (54 visible slots x
 * 10 pages) owned by one 3x3x3 placement. Every one of the 27 cells exposes
 * the slot handler through {@link IMoltaMachine#externalItemHandler()}, so
 * hoppers and item pipes can insert or extract on any face. Right-clicking a
 * cell opens {@link LargeBronzeVaultMenu} with page switching.
 */
public class LargeBronzeVaultBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity, MenuProvider {
    public static final int PAGE_COUNT = 10;
    public static final int SLOTS_PER_PAGE = 54;
    public static final int TOTAL_SLOTS = PAGE_COUNT * SLOTS_PER_PAGE;

    /** Ticks the work animation keeps playing after the last slot change. */
    private static final int ACTIVITY_PULSE_TICKS = 40;

    private final MoltaItemInventory inventory = new MoltaItemInventory(TOTAL_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.has(DataComponents.BLOCK_ENTITY_DATA)
                    && stack.getItem().canFitInsideContainerItems();
        }

        @Override
        protected void onContentsChanged(int slot) {
            pulseTicks = ACTIVITY_PULSE_TICKS;
            setChanged();
        }
    };

    private final MachineAnimation<LargeBronzeVaultBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::animationStage);

    private int pulseTicks;

    public LargeBronzeVaultBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LARGE_BRONZE_VAULT.get(), pos, state);
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public int getUsedSlots() {
        int used = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    public int comparatorOutput() {
        int used = getUsedSlots();
        if (used <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(15, (int) Math.round(15.0 * used / TOTAL_SLOTS)));
    }

    @Override
    public boolean isActive() {
        return pulseTicks > 0;
    }

    private int animationStage() {
        return 0;
    }

    @Override
    public float fillRatio() {
        return (float) getUsedSlots() / TOTAL_SLOTS;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
        return inventory;
    }

    @Override
    public void openMenu(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, this, worldPosition);
        }
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    stack.copy());
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (IMoltaMachine.shouldDropOnRemoval(pos)) {
            dropMachineContents(level, pos);
        }
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
        return new LargeBronzeVaultMenu(windowId, playerInventory, this);
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    // ------------------------------------------------------------------
    // Ticking and sync
    // ------------------------------------------------------------------

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (pulseTicks > 0) {
            pulseTicks--;
        }
        if (serverLevel.getGameTime() % 20L == 0L) {
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        setChanged();
    }

    // ------------------------------------------------------------------
    // Persistence / client sync
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.save(output.child("Inventory"));
        output.putInt("Pulse", pulseTicks);
        output.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::load);
        pulseTicks = input.getIntOr("Pulse", 0);
        loadDeployTag(input);
    }

    private void loadDeployTag(ValueInput input) {
        if (input.getBooleanOr(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, false)) {
            CompoundTag deployTag = new CompoundTag();
            deployTag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, true);
            animation.loadDeployTag(deployTag);
        }
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Pulse", pulseTicks);
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ------------------------------------------------------------------
    // Animation
    // ------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }
}
