package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.WashingRecipe;
import com.kuronami.molta.recipe.WashingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.OreWasherBlock;
import com.kuronami.molta.registry.menu.OreWasherMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Optional;

public class OreWasherBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 20;
    public static final int BASE_TICKS = 100;
    public static final int WATER_CAPACITY_MB = 4000;

    private static final int[] OUTPUT_SLOTS = {1, 2, 3};
    private static final int[] MODULE_SLOTS = {4, 5, 6};

    private final MachineAnimation<OreWasherBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final FluidTank waterTank = new FluidTank(WATER_CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final IFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    private int waterConsumed;
    @Nullable
    private RecipeHolder<WashingRecipe> currentRecipe;

    public OreWasherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ORE_WASHER.get(), pos, state, 7);
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 4) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        return true;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == 0;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot >= 1 && slot <= 3;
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
        return OreWasherBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(OreWasherBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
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
    public IFluidHandler externalFluidHandler() {
        return combinedFluidHandler;
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        ItemStack input = inventory.getStackInSlot(0);
        if (input.isEmpty()) {
            resetWork();
            return;
        }
        Optional<RecipeHolder<WashingRecipe>> found = level.getRecipeManager()
                .getRecipeFor(ModRecipeTypes.WASHING.get(), new WashingRecipeInput(input), level);
        if (found.isEmpty()) {
            resetWork();
            return;
        }
        RecipeHolder<WashingRecipe> holder = found.get();
        WashingRecipe recipe = holder.value();
        if (currentRecipe != holder) {
            currentRecipe = holder;
            progress = 0;
            waterConsumed = 0;
        }
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        int batch = availableBatches(0, 1);
        if (batch <= 0 || !canFitInOutputs(scaled(recipe.getPrimaryOutput(), batch))) {
            setActive(false);
            return;
        }
        int waterTarget = (int) ((long) recipe.getWaterMb() * batch * (progress + 1) / Math.max(1, recipe.getTicks()));
        int waterDelta = Math.max(0, waterTarget - waterConsumed);
        if (waterTank.getFluidAmount() < waterDelta) {
            setActive(false);
            return;
        }
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return;
        }
        if (waterDelta > 0) {
            waterTank.drain(waterDelta, IFluidHandler.FluidAction.EXECUTE);
            waterConsumed += waterDelta;
            setChanged();
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            ItemStack remainder = insertIntoOutputs(scaled(recipe.getPrimaryOutput(), batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, batch);
            float sieveBonus = (hasByproductSieve() ? 0.20F : 0.0F)
                    + (hasPrecisionBonus() ? 0.10F : 0.0F)
                    + overdriveByproductBonus();
            for (int i = 0; i < batch; i++) {
                rollBonus(recipe.getBonusPrimaryNugget(),
                        Math.min(1.0F, recipe.getBonusPrimaryChance() + sieveBonus));
                rollBonus(recipe.getBonusByproductNugget(),
                        Math.min(1.0F, recipe.getBonusByproductChance() + sieveBonus));
            }
            progress = 0;
            waterConsumed = 0;
        }
    }

    private void resetWork() {
        currentRecipe = null;
        progress = 0;
        waterConsumed = 0;
        effectiveTicks = BASE_TICKS;
        setActive(false);
    }

    private void rollBonus(ItemStack bonus, float chance) {
        if (bonus.isEmpty() || chance <= 0.0F || level == null) {
            return;
        }
        if (level.random.nextFloat() < chance) {
            ItemStack left = insertIntoOutputs(bonus);
            if (!left.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, left);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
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
                return new OreWasherMenu(windowId, playerInventory, OreWasherBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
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

    public MachineAnimation<OreWasherBlockEntity> animation() {
        return animation;
    }

    private static final int FLUID_SYNC_STEP_MB = 125;

    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;

    @Override
    protected ItemStack getDisplayStack() {
        ItemStack in = inventory.getStackInSlot(0);
        return in.isEmpty() ? inventory.getStackInSlot(1) : in;
    }

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        FluidStack current = waterTank.getFluidInTank(0);
        Fluid fluid = current.isEmpty() ? null : current.getFluid();
        int amount = current.getAmount();
        boolean emptyFlipped = (amount == 0) != (lastSyncedAmount == 0);
        if (fluid != lastSyncedFluid || emptyFlipped
                || Math.abs(amount - lastSyncedAmount) >= FLUID_SYNC_STEP_MB) {
            lastSyncedFluid = fluid;
            lastSyncedAmount = amount;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putInt("WaterConsumed", waterConsumed);
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        waterConsumed = tag.getInt("WaterConsumed");
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        FluidStack loadedWater = waterTank.getFluidInTank(0);
        lastSyncedFluid = loadedWater.isEmpty() ? null : loadedWater.getFluid();
        lastSyncedAmount = loadedWater.getAmount();
        initSyncedDisplay(inventory.getSlots() > 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY);
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: steam (fill-only). Tank 1: water (fill-only). */
    private final class CombinedFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank == 0) {
                return steamTank.getFluidInTank(0);
            }
            return tank == 1 ? waterTank.getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : WATER_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank == 0) {
                return isSteam(stack);
            }
            return tank == 1 && stack.getFluid() == Fluids.WATER;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            if (isSteam(resource)) {
                return steamTank.fill(resource, action);
            }
            if (resource.getFluid() == Fluids.WATER) {
                return waterTank.fill(resource, action);
            }
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
