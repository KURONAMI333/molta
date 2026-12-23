package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.block.SlagDrainBlock;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Overflow disposal block entity for excess items and fluids.
 * Only accepts input while armed ({@link SlagDrainBlock#ARMED} or redstone signal),
 * and always rejects container-bearing items (shulker boxes, crates, backpacks)
 * so players cannot accidentally destroy stored gear.
 */
public class SlagDrainBlockEntity extends BlockEntity {
    private static final int PARTICLE_COOLDOWN_TICKS = 8;

    private final MoltaItemHandler externalItemHandler = new DisposalItemHandler();
    private final MoltaFluidHandler externalFluidHandler = new DisposalFluidHandler();

    private boolean disposedRecently;
    private int particleCooldown;

    public SlagDrainBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SLAG_DRAIN.get(), pos, state);
    }

    public MoltaItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public boolean isEffectivelyArmed() {
        if (level == null) {
            return false;
        }
        BlockState state = getBlockState();
        return (state.hasProperty(SlagDrainBlock.ARMED) && state.getValue(SlagDrainBlock.ARMED))
                || level.hasNeighborSignal(worldPosition);
    }

    public static final TagKey<Item> SLAG_DRAIN_PROTECTED = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Molta.MODID, "slag_drain_protected"));

    public static boolean isProtectedContainer(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.is(SLAG_DRAIN_PROTECTED)) {
            return true;
        }
        if (stack.getItem() instanceof BlockItem blockItem
                && (blockItem.getBlock() instanceof ShulkerBoxBlock
                        || blockItem.getBlock() instanceof MetalCrateBlock)) {
            return true;
        }
        if (stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
            return true;
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        return bundle != null && !bundle.isEmpty();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (particleCooldown > 0) {
            particleCooldown--;
        }
        if (disposedRecently && particleCooldown <= 0) {
            disposedRecently = false;
            particleCooldown = PARTICLE_COOLDOWN_TICKS;
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5,
                    2, 0.2, 0.05, 0.2, 0.02);
            serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.02, worldPosition.getZ() + 0.5,
                    2, 0.18, 0.04, 0.18, 0.02);
        }
    }

    private final class DisposalItemHandler implements MoltaItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isEffectivelyArmed() || isProtectedContainer(stack)) {
                return stack;
            }
            if (!simulate) {
                disposedRecently = true;
            }
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.isEmpty() && isEffectivelyArmed() && !isProtectedContainer(stack);
        }

        @Override
        public Object captureSnapshot() {
            return disposedRecently;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof Boolean b) {
                disposedRecently = b;
            }
        }

        @Override
        public void onFinalCommit() {
            // Disposal is stateless; particle flag already synced via snapshot.
        }
    }

    private final class DisposalFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return 10000;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && !stack.isEmpty() && isEffectivelyArmed();
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isEffectivelyArmed()) {
                return 0;
            }
            if (action == FluidAction.EXECUTE) {
                disposedRecently = true;
            }
            return resource.getAmount();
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
            return disposedRecently;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof Boolean b) {
                disposedRecently = b;
            }
        }

        @Override
        public void onFinalCommit() {
            // Disposal is stateless; particle flag already synced via snapshot.
        }
    }
}
