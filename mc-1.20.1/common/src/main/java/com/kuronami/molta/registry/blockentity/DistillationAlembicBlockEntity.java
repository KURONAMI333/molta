package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.DistillingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.DistillationAlembicBlock;
import com.kuronami.molta.registry.menu.DistillationAlembicMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Distillation alembic: two item inputs plus a fluid tank input produce a
 * fluid tank output, an item output, or both at 48 mB/t of superheated steam.
 * The input fluid tank is fill-only from outside (never drained); the output
 * tank is drain-only and auto-pushes its fluid to adjacent handlers.
 *
 * <p>Inventory: slot 0/1 inputs, slots 2-3 upgrade modules, slot 4 item output.
 */
public class DistillationAlembicBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 48;
    public static final int BASE_TICKS = 120;
    public static final int TANK_CAPACITY_MB = 4000;
    public static final int PUSH_MB_PER_TICK = 200;

    public static final int OUTPUT_SLOT = 5;
    private static final int[] OUTPUT_SLOTS = {OUTPUT_SLOT};
    private static final int[] MODULE_SLOTS = {2, 3, 4};

    private final MachineAnimation<DistillationAlembicBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank inputFluidTank = new MoltaFluidTank(TANK_CAPACITY_MB,
            stack -> !stack.isEmpty() && !isSteam(stack) && stack.getFluid() != ModFluids.SUPERHEATED_STEAM.get());
    private final MoltaFluidTank outputTank = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !stack.isEmpty());
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();
    private final Map<String, BlockFluidCache> pushCaches = new HashMap<>();

    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public DistillationAlembicBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISTILLATION_ALEMBIC.get(), pos, state, 6);
    }

    @Override
    protected boolean isSteamTankFluid(MoltaFluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot == OUTPUT_SLOT) {
            return false;
        }
        if (slot >= 2) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        return true;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == 0 || slot == 1;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT_SLOT;
    }

    @Override
    protected int[] outputSlots() {
        return OUTPUT_SLOTS;
    }

    @Override
    protected int[] moduleSlots() {
        return MODULE_SLOTS;
    }

    @Override
    public SteamPressureLogic.Profile pressureProfile() {
        return SteamPressureLogic.Profile.PRECISION;
    }

    @Override
    public int baseSteamPerTick() {
        return BASE_STEAM_PER_TICK;
    }

    @Override
    protected MachineFootprint footprint() {
        return DistillationAlembicBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(DistillationAlembicBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public MoltaFluidTank getInputFluidTank() {
        return inputFluidTank;
    }

    public MoltaFluidTank getOutputTank() {
        return outputTank;
    }

    public int getInputFluidAmount() {
        return inputFluidTank.getFluidAmount();
    }

    public int getOutputAmount() {
        return outputTank.getFluidAmount();
    }

    @Override
    protected int progressValue() {
        return progress;
    }

    @Override
    protected int effectiveTicksValue() {
        return effectiveTicks;
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return combinedFluidHandler;
    }

    private boolean canHoldItemOutput(ItemStack out) {
        if (out.isEmpty()) {
            return true;
        }
        ItemStack current = inventory.getStackInSlot(OUTPUT_SLOT);
        int limit = Math.min(out.getMaxStackSize(), inventory.getSlotLimit(OUTPUT_SLOT));
        if (current.isEmpty()) {
            return out.getCount() <= limit;
        }
        return ItemStack.isSameItemSameTags(current, out) && current.getCount() + out.getCount() <= limit;
    }

    private boolean canHoldOutput(MoltaFluidStack out) {
        if (out.isEmpty()) {
            return true;
        }
        MoltaFluidStack current = outputTank.getFluidInTank(0);
        if (current.isEmpty()) {
            return out.getAmount() <= TANK_CAPACITY_MB;
        }
        return current.isFluidEqual(out) && current.getAmount() + out.getAmount() <= TANK_CAPACITY_MB;
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        pushOutputs(serverTickLevel());
        ItemStack itemA = inventory.getStackInSlot(0);
        ItemStack itemB = inventory.getStackInSlot(1);
        DistillingRecipeInput recipeInput = new DistillingRecipeInput(
                itemA.copy(), itemB.copy(), inputFluidTank.getFluidInTank(0).copy());
        DistillingRecipe recipe = null;
        for (DistillingRecipe holder : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.DISTILLING.get())) {
            if (holder.matches(recipeInput, level)) {
                recipe = holder;
                break;
            }
        }
        if (recipe == null) {
            progress = 0;
            effectiveTicks = BASE_TICKS;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        int batch = availableBatches(0, Math.max(1, recipe.getInputACount()));
        if (recipe.getInputBCount() > 0) {
            batch = Math.min(batch, availableBatches(1, recipe.getInputBCount()));
        }
        int fluidPer = recipe.getInputFluid().getAmount();
        if (fluidPer > 0) {
            batch = Math.min(batch, inputFluidTank.getFluidAmount() / fluidPer);
        }
        MoltaFluidStack batchOutput = scaledFluid(recipe.getOutputFluid(), batch);
        ItemStack batchResult = scaled(recipe.getResult(), batch);
        if (batch <= 0 || !canHoldOutput(batchOutput) || !canHoldItemOutput(batchResult)) {
            setActive(false);
            return;
        }
        if (!passesRecipePressure(recipe.minBar(), recipe.maxBar())) {
            setActive(false);
            return;
        }
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            if (!batchOutput.isEmpty()) {
                int filled = outputTank.fill(batchOutput, MoltaFluidHandler.FluidAction.EXECUTE);
                if (filled < batchOutput.getAmount()) {
                    progress = effectiveTicks;
                    setActive(false);
                    return;
                }
            }
            if (!batchResult.isEmpty()) {
                ItemStack current = inventory.getStackInSlot(OUTPUT_SLOT);
                if (current.isEmpty()) {
                    inventory.setStackInSlot(OUTPUT_SLOT, batchResult.copy());
                } else {
                    current.grow(batchResult.getCount());
                }
            }
            consumeFromSlot(0, recipe.getInputACount() * batch);
            if (recipe.getInputBCount() > 0) {
                consumeFromSlot(1, recipe.getInputBCount() * batch);
            }
            drainTank(inputFluidTank, recipe.getInputFluid().getAmount() * batch);
            progress = 0;
            setChanged();
        }
    }

    private ServerLevel serverTickLevel() {
        return level instanceof ServerLevel serverLevel ? serverLevel : null;
    }

    private void drainTank(MoltaFluidTank tank, int amount) {
        if (amount > 0) {
            tank.drain(new MoltaFluidStack(tank.getFluidInTank(0).getFluid(), amount), MoltaFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** Pushes up to {@link #PUSH_MB_PER_TICK} mB of output fluid to adjacent fluid handlers. */
    private void pushOutputs(@Nullable ServerLevel serverLevel) {
        if (serverLevel == null || outputTank.getFluidAmount() <= 0) {
            return;
        }
        int remaining = Math.min(PUSH_MB_PER_TICK, outputTank.getFluidAmount());
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, machineFacing(), footprint());
        var cellSet = new java.util.HashSet<>(cells);
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    return;
                }
                BlockPos neighborPos = cell.relative(dir);
                if (cellSet.contains(neighborPos)) {
                    continue;
                }
                String key = neighborPos.toString() + "|" + dir.getOpposite().getSerializedName();
                BlockFluidCache cache = pushCaches.computeIfAbsent(key,
                        k -> MoltaTransfer.get().createFluidCache( serverLevel,
                                neighborPos, dir.getOpposite()));
                MoltaFluidHandler dest = cache.getCapability();
                if (dest == null || dest == combinedFluidHandler) {
                    continue;
                }
                MoltaFluidStack offer = outputTank.getFluidInTank(0).copy();
                offer.setAmount(remaining);
                int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
                if (accepted <= 0) {
                    continue;
                }
                offer.setAmount(accepted);
                int moved = dest.fill(offer, MoltaFluidHandler.FluidAction.EXECUTE);
                if (moved > 0) {
                    outputTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                    remaining -= moved;
                    setChanged();
                }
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
                return new DistillationAlembicMenu(windowId, playerInventory, DistillationAlembicBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<DistillationAlembicBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.put("InputFluidTank", inputFluidTank.writeToNBT(new CompoundTag()));
        tag.put("OutputTank", outputTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("InputFluidTank")) {
            inputFluidTank.readFromNBT(tag.getCompound("InputFluidTank"));
        }
        if (tag.contains("OutputTank")) {
            outputTank.readFromNBT(tag.getCompound("OutputTank"));
        }
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: superheated steam (fill-only). Tank 1: input fluid (fill-only). Tank 2: output (drain-only). */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> inputFluidTank.getFluidInTank(0);
                case 2 -> outputTank.getFluidInTank(0);
                default -> MoltaFluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return switch (tank) {
                case 0 -> isSteamTankFluid(stack);
                case 1 -> !stack.isEmpty() && !isSteamTankFluid(stack) && stack.getFluid() != ModFluids.SUPERHEATED_STEAM.get()
                        && !isSteam(stack);
                default -> false;
            };
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            if (isSteamTankFluid(resource)) {
                return steamTank.fill(resource, action);
            }
            if (isSteam(resource)) {
                return 0;
            }
            return inputFluidTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || isSteamTankFluid(resource) || isSteam(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            return outputTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return outputTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, inputFluidTank, outputTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, inputFluidTank, outputTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, inputFluidTank, outputTank);
        }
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
            for (Vec3i offset : DistillationAlembicBlock.FOOTPRINT.worldOffsets(dir)) {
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
