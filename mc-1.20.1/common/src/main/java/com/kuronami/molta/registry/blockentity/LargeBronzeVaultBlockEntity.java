package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import com.kuronami.molta.registry.block.LargeBronzeVaultBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.menu.LargeBronzeVaultMenu;
import net.minecraft.core.BlockPos;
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
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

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
            return MoltaItemData.getBlockEntityData(stack) == null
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putInt("Pulse", pulseTicks);
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        pulseTicks = tag.getInt("Pulse");
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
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

    @Override
    public double getBoneResetTime() {
        return 0.0;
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
            for (Vec3i offset : LargeBronzeVaultBlock.FOOTPRINT.worldOffsets(dir)) {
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
