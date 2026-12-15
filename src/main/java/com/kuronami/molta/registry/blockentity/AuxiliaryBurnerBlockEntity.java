package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.registry.block.AuxiliaryBurnerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.menu.AuxiliaryBurnerMenu;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

public class AuxiliaryBurnerBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getBurnTime(RecipeType.SMELTING) > 0;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final ItemStackHandler containerOutput = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final IItemHandler boilerItemHandler =
            BoilerFuelHelper.createExternalHandler(inventory, containerOutput);

    private int burnTime;
    private int burnDuration;
    private boolean active;
    private boolean lastActiveSync;

    private final MachineAnimation<AuxiliaryBurnerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0);

    public AuxiliaryBurnerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUXILIARY_BURNER.get(), pos, state);
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ItemStackHandler getContainerOutput() {
        return containerOutput;
    }

    public boolean isLit() {
        return burnTime > 0;
    }

    public int getBurnTime() {
        return burnTime;
    }

    public int getBurnDuration() {
        return burnDuration;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        return burnDuration > 0 ? (float) burnTime / (float) burnDuration : 0.0F;
    }

    @Override
    public IItemHandler externalItemHandler() {
        return boilerItemHandler;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        dropContents(level, pos);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < containerOutput.getSlots(); i++) {
            ItemStack stack = containerOutput.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                containerOutput.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new AuxiliaryBurnerMenu(windowId, playerInventory, AuxiliaryBurnerBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (burnTime <= 0) {
            tryIgnite();
        }
        if (burnTime > 0) {
            burnTime--;
            setChanged();
        }
        active = burnTime > 0;
        if (active != lastActiveSync) {
            lastActiveSync = active;
            com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void tryIgnite() {
        ItemStack fuel = inventory.getStackInSlot(0);
        if (fuel.isEmpty()) {
            return;
        }
        int duration = fuel.getBurnTime(RecipeType.SMELTING);
        if (duration <= 0) {
            return;
        }
        BoilerFuelHelper.consumeOneFuel(level, worldPosition, inventory, containerOutput);
        burnTime = duration;
        burnDuration = duration;
        setChanged();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<AuxiliaryBurnerBlockEntity> animation() {
        return animation;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("ContainerOutput", containerOutput.serializeNBT(provider));
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnDuration", burnDuration);
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("ContainerOutput")) {
            containerOutput.deserializeNBT(provider, tag.getCompound("ContainerOutput"));
        }
        burnTime = tag.getInt("BurnTime");
        burnDuration = tag.getInt("BurnDuration");
        active = tag.getBoolean("Active");
        lastActiveSync = active;
        animation.loadDeployTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @javax.annotation.Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
