package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.AlloyingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.AlloyMixerBlock;
import com.kuronami.molta.registry.menu.AlloyMixerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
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
import java.util.Optional;

/**
 * Alloy mixer: combines two molten input tanks into the output tank
 * (recipes are order-insensitive) at 16 mB/t steam. Steam and both inputs
 * are fill-only from outside; the output tank is drainable.
 */
public class AlloyMixerBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 16;
    public static final int BASE_TICKS = 60;
    public static final int TANK_CAPACITY_MB = 4000;
    public static final int FOUNDRY_SURGE_MAX_TICKS = 120;

    private static final int[] MODULE_SLOTS = {0, 1, 2};

    private final MachineAnimation<AlloyMixerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank inputA = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !isSteam(stack));
    private final MoltaFluidTank inputB = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !isSteam(stack));
    private final MoltaFluidTank outputTank = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !isSteam(stack));
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    private int foundrySurgeTicks;
    @Nullable
    private AlloyingRecipe currentRecipe;
    private int[] currentDrains = new int[] {0, 0};

    public AlloyMixerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ALLOY_MIXER.get(), pos, state, 3);
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return false;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return false;
    }

    @Override
    protected int[] outputSlots() {
        return new int[0];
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
        return AlloyMixerBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(AlloyMixerBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public MoltaFluidTank getInputA() {
        return inputA;
    }

    public MoltaFluidTank getInputB() {
        return inputB;
    }

    public MoltaFluidTank getOutputTank() {
        return outputTank;
    }

    public int getInputAAmount() {
        return inputA.getFluidAmount();
    }

    public int getInputBAmount() {
        return inputB.getFluidAmount();
    }

    public int getOutputAmount() {
        return outputTank.getFluidAmount();
    }

    public int getFoundrySurgeTicks() {
        return foundrySurgeTicks;
    }

    public void notifyFoundrySurge() {
        this.foundrySurgeTicks = FOUNDRY_SURGE_MAX_TICKS;
        setChanged();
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
        boolean surged = foundrySurgeTicks > 0;
        if (surged) {
            foundrySurgeTicks--;
            if (tickCount % 6 == 0 && level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                        worldPosition.getX() + 0.5D, worldPosition.getY() + 1.05D, worldPosition.getZ() + 0.5D,
                        2, 0.25D, 0.12D, 0.25D, 0.04D);
            }
        }
        if (level instanceof ServerLevel serverLevel) {
            pushFluidToAdjacentPipes(serverLevel, outputTank, FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK);
        }
        AlloyingRecipeInput recipeInput = new AlloyingRecipeInput(
                inputA.getFluidInTank(0).copy(), inputB.getFluidInTank(0).copy());
        AlloyingRecipe recipe = null;
        int[] drains = null;
        for (AlloyingRecipe holder : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.ALLOYING.get())) {
            int[] candidateDrains = holder.matchAmounts(recipeInput);
            if (candidateDrains != null) {
                recipe = holder;
                drains = candidateDrains;
                break;
            }
        }
        if (recipe == null) {
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        if (drains == null) {
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        currentRecipe = recipe;
        currentDrains = drains;
        int baseEffective = effectiveTicksFor(recipe.getTicks());
        effectiveTicks = surged
                ? Math.max(1, (int) Math.round(baseEffective / 1.35D))
                : baseEffective;
        int batch = batchSize();
        if (currentDrains[0] > 0) {
            batch = Math.min(batch, inputA.getFluidAmount() / currentDrains[0]);
        }
        if (currentDrains[1] > 0) {
            batch = Math.min(batch, inputB.getFluidAmount() / currentDrains[1]);
        }
        MoltaFluidStack batchOutput = scaledFluid(recipe.getOutput(), batch);
        if (batch <= 0 || !canHoldOutput(batchOutput)) {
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
            int filled = outputTank.fill(batchOutput, MoltaFluidHandler.FluidAction.EXECUTE);
            if (filled < batchOutput.getAmount()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            drainTank(inputA, currentDrains[0] * batch);
            drainTank(inputB, currentDrains[1] * batch);
            progress = 0;
            setChanged();
        }
    }

    private void drainTank(MoltaFluidTank tank, int amount) {
        if (amount > 0) {
            tank.drain(new MoltaFluidStack(tank.getFluidInTank(0).getFluid(), amount), MoltaFluidHandler.FluidAction.EXECUTE);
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
                return new AlloyMixerMenu(windowId, playerInventory, AlloyMixerBlockEntity.this);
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

    public MachineAnimation<AlloyMixerBlockEntity> animation() {
        return animation;
    }

    private static final int FLUID_SYNC_STEP_MB = 125;

    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;
    private int lastSyncedTankIdx = -1;

    private int displayFluidTankIndex() {
        if (!outputTank.getFluidInTank(0).isEmpty()) {
            return 0;
        }
        if (!inputA.getFluidInTank(0).isEmpty()) {
            return 1;
        }
        return inputB.getFluidInTank(0).isEmpty() ? -1 : 2;
    }

    /** Fluid shown inside the mixer: output first, then the two inputs. */
    public MoltaFluidStack displayFluid() {
        MoltaFluidStack out = outputTank.getFluidInTank(0);
        if (!out.isEmpty()) {
            return out;
        }
        MoltaFluidStack inA = inputA.getFluidInTank(0);
        if (!inA.isEmpty()) {
            return inA;
        }
        return inputB.getFluidInTank(0);
    }

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        int tankIdx = displayFluidTankIndex();
        MoltaFluidStack current = displayFluid();
        Fluid fluid = current.isEmpty() ? null : current.getFluid();
        int amount = current.getAmount();
        boolean emptyFlipped = (amount == 0) != (lastSyncedAmount == 0);
        if (tankIdx != lastSyncedTankIdx || fluid != lastSyncedFluid || emptyFlipped
                || Math.abs(amount - lastSyncedAmount) >= FLUID_SYNC_STEP_MB) {
            lastSyncedTankIdx = tankIdx;
            lastSyncedFluid = fluid;
            lastSyncedAmount = amount;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putInt("FoundrySurgeTicks", foundrySurgeTicks);
        tag.put("InputA", inputA.writeToNBT(new CompoundTag()));
        tag.put("InputB", inputB.writeToNBT(new CompoundTag()));
        tag.put("OutputTank", outputTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        foundrySurgeTicks = Math.max(0, Math.min(FOUNDRY_SURGE_MAX_TICKS, tag.getInt("FoundrySurgeTicks")));
        if (tag.contains("InputA")) {
            inputA.readFromNBT(tag.getCompound("InputA"));
        }
        if (tag.contains("InputB")) {
            inputB.readFromNBT(tag.getCompound("InputB"));
        }
        if (tag.contains("OutputTank")) {
            outputTank.readFromNBT(tag.getCompound("OutputTank"));
        }
        MoltaFluidStack loadedFluid = displayFluid();
        lastSyncedTankIdx = displayFluidTankIndex();
        lastSyncedFluid = loadedFluid.isEmpty() ? null : loadedFluid.getFluid();
        lastSyncedAmount = loadedFluid.getAmount();
        initSyncedDisplay(inventory.getSlots() > 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY);
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: steam (fill-only). Tanks 1-2: molten inputs (fill-only). Tank 3: output (drain-only). */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 4;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> inputA.getFluidInTank(0);
                case 2 -> inputB.getFluidInTank(0);
                case 3 -> outputTank.getFluidInTank(0);
                default -> MoltaFluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            if (tank == 0) {
                return isSteam(stack);
            }
            return tank == 1 || tank == 2 ? !isSteam(stack) && !stack.isEmpty() : false;
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            if (isSteam(resource)) {
                return steamTank.fill(resource, action);
            }
            int filledA = inputA.fill(resource, FluidAction.SIMULATE);
            if (filledA > 0) {
                return action == FluidAction.EXECUTE ? inputA.fill(resource, action) : filledA;
            }
            int filledB = inputB.fill(resource, FluidAction.SIMULATE);
            if (filledB > 0) {
                return action == FluidAction.EXECUTE ? inputB.fill(resource, action) : filledB;
            }
            return 0;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || isSteam(resource)) {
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
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, inputA, inputB, outputTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, inputA, inputB, outputTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, inputA, inputB, outputTank);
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
            for (Vec3i offset : AlloyMixerBlock.FOOTPRINT.worldOffsets(dir)) {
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
