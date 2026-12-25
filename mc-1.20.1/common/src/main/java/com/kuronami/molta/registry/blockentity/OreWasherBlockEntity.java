package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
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
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OreWasherBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 20;
    public static final int BASE_TICKS = 100;
    public static final int WATER_CAPACITY_MB = 4000;

    private static final int[] OUTPUT_SLOTS = {1, 2, 3};
    private static final int[] MODULE_SLOTS = {4, 5, 6};

    private final MachineAnimation<OreWasherBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank waterTank = new MoltaFluidTank(WATER_CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    private int waterConsumed;
    @Nullable
    private WashingRecipe currentRecipe;

    public OreWasherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ORE_WASHER.get(), pos, state, 7);
    }

    public MoltaFluidTank getWaterTank() {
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
    public MoltaFluidHandler externalFluidHandler() {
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
        Optional<WashingRecipe> found = level.getRecipeManager()
                .getRecipeFor(ModRecipeTypes.WASHING.get(), new WashingRecipeInput(input), level);
        if (found.isEmpty()) {
            resetWork();
            return;
        }
        WashingRecipe holder = found.get();
        WashingRecipe recipe = holder;
        if (currentRecipe != holder) {
            currentRecipe = holder;
            progress = 0;
            waterConsumed = 0;
        }
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        int batch = availableBatches(0, 1);
        float sieveBonus = (hasByproductSieve() ? 0.20F : 0.0F)
                + (hasPrecisionBonus() ? 0.10F : 0.0F)
                + overdriveByproductBonus();
        float primaryChance = Math.min(1.0F, recipe.getBonusPrimaryChance() + sieveBonus);
        float byproductChance = Math.min(1.0F, recipe.getBonusByproductChance() + sieveBonus);
        if (batch <= 0 || !canFitPlannedOutputs(recipe, batch, primaryChance, byproductChance)) {
            setActive(false);
            return;
        }
        if (!passesRecipePressure(recipe.minBar(), recipe.maxBar())) {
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
            waterTank.drain(waterDelta, MoltaFluidHandler.FluidAction.EXECUTE);
            waterConsumed += waterDelta;
            setChanged();
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            if (!canFitPlannedOutputs(recipe, batch, primaryChance, byproductChance)) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            ItemStack remainder = insertIntoOutputs(scaled(recipe.getPrimaryOutput(), batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, batch);
            for (int i = 0; i < batch; i++) {
                rollBonus(recipe.getBonusPrimaryNugget(), primaryChance);
                rollBonus(recipe.getBonusByproductNugget(), byproductChance);
            }
            progress = 0;
            waterConsumed = 0;
        }
    }

    private boolean canFitPlannedOutputs(WashingRecipe recipe, int batch,
                                         float primaryChance, float byproductChance) {
        List<ItemStack> expected = new ArrayList<>(3);
        expected.add(scaled(recipe.getPrimaryOutput(), batch));
        if (!recipe.getBonusPrimaryNugget().isEmpty() && primaryChance > 0.0F) {
            expected.add(scaled(recipe.getBonusPrimaryNugget(), batch));
        }
        if (!recipe.getBonusByproductNugget().isEmpty() && byproductChance > 0.0F) {
            expected.add(scaled(recipe.getBonusByproductNugget(), batch));
        }
        return canFitAllInOutputs(expected);
    }

    private boolean canFitAllInOutputs(List<ItemStack> stacks) {
        int[] slots = outputSlots();
        ItemStack[] sim = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) {
            sim[i] = inventory.getStackInSlot(slots[i]).copy();
        }
        for (ItemStack incoming : stacks) {
            if (incoming == null || incoming.isEmpty()) {
                continue;
            }
            ItemStack remaining = incoming.copy();
            for (int i = 0; i < slots.length && !remaining.isEmpty(); i++) {
                ItemStack existing = sim[i];
                if (existing.isEmpty() || !ItemStack.isSameItemSameTags(existing, remaining)) {
                    continue;
                }
                int limit = Math.min(existing.getMaxStackSize(), inventory.getSlotLimit(slots[i]));
                int room = limit - existing.getCount();
                if (room > 0) {
                    int moved = Math.min(room, remaining.getCount());
                    existing.grow(moved);
                    remaining.shrink(moved);
                }
            }
            for (int i = 0; i < slots.length && !remaining.isEmpty(); i++) {
                if (!sim[i].isEmpty()) {
                    continue;
                }
                int limit = Math.min(remaining.getMaxStackSize(), inventory.getSlotLimit(slots[i]));
                int moved = Math.min(limit, remaining.getCount());
                sim[i] = remaining.copyWithCount(moved);
                remaining.shrink(moved);
            }
            if (!remaining.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void resetWork() {
        currentRecipe = null;
        progress = 0;
        waterConsumed = 0;
        effectiveTicks = BASE_TICKS;
        clearRecipePressureRequirement();
        setActive(false);
    }

    private void rollBonus(ItemStack bonus, float chance) {
        if (bonus.isEmpty() || chance <= 0.0F || level == null) {
            return;
        }
        if (level.random.nextFloat() < chance) {
            insertIntoOutputs(bonus);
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
        MoltaFluidStack current = waterTank.getFluidInTank(0);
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putInt("WaterConsumed", waterConsumed);
        tag.put("WaterTank", waterTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        waterConsumed = tag.getInt("WaterConsumed");
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(tag.getCompound("WaterTank"));
        }
        MoltaFluidStack loadedWater = waterTank.getFluidInTank(0);
        lastSyncedFluid = loadedWater.isEmpty() ? null : loadedWater.getFluid();
        lastSyncedAmount = loadedWater.getAmount();
        initSyncedDisplay(inventory.getSlots() > 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY);
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: steam (fill-only). Tank 1: water (fill-only). */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            if (tank == 0) {
                return steamTank.getFluidInTank(0);
            }
            return tank == 1 ? waterTank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : WATER_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            if (tank == 0) {
                return isSteam(stack);
            }
            return tank == 1 && stack.getFluid() == Fluids.WATER;
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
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
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, waterTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, waterTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, waterTank);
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
            for (Vec3i offset : OreWasherBlock.FOOTPRINT.worldOffsets(dir)) {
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
