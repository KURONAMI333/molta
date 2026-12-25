package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.event.ForgeTemperEvents;
import com.kuronami.molta.logic.ForgeTemperLogic;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.QuenchingRecipe;
import com.kuronami.molta.recipe.QuenchingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.QuenchingBathBlock;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.menu.QuenchingBathMenu;
import com.kuronami.molta.machine.MachineAtmosphere;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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

/**
 * Quenching bath: one item input plus a quench fluid (consumed, never
 * drained back out) produce one item output at 32 mB/t of superheated steam.
 *
 * <p>Inventory: slot 0 input, slot 1 output, slots 2-4 upgrade modules.
 */
public class QuenchingBathBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 32;
    public static final int BASE_TICKS = 90;
    public static final int TANK_CAPACITY_MB = 4000;
    /** Coolant spent per emergency repair of a worn tool. */
    public static final int REPAIR_COOLANT_MB = 250;
    /** Durability restored per repair, as a fraction of the item's max damage. */
    public static final float REPAIR_FRACTION = 0.5F;

    private static final int[] OUTPUT_SLOTS = {1};
    private static final int[] MODULE_SLOTS = {2, 3, 4};

    private final MachineAnimation<QuenchingBathBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank quenchFluidTank = new MoltaFluidTank(TANK_CAPACITY_MB,
            stack -> !stack.isEmpty() && !isSteam(stack) && stack.getFluid() != ModFluids.SUPERHEATED_STEAM.get());
    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public QuenchingBathBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.QUENCHING_BATH.get(), pos, state, 5);
    }

    @Override
    protected boolean isSteamTankFluid(MoltaFluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 2) {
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
        return slot == 1;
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
        return QuenchingBathBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(QuenchingBathBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public MoltaFluidTank getQuenchFluidTank() {
        return quenchFluidTank;
    }

    public int getQuenchFluidAmount() {
        return quenchFluidTank.getFluidAmount();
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
            progress = 0;
            effectiveTicks = BASE_TICKS;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }
        QuenchingRecipeInput recipeInput = new QuenchingRecipeInput(
                input.copy(), quenchFluidTank.getFluidInTank(0).copy());
        QuenchingRecipe recipe = null;
        for (QuenchingRecipe holder : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.QUENCHING.get())) {
            if (holder.matches(recipeInput, level)) {
                recipe = holder;
                break;
            }
        }
        if (recipe == null) {
            if (temperTick(input)) {
                return;
            }
            if (repairTick(input)) {
                return;
            }
            progress = 0;
            effectiveTicks = BASE_TICKS;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        int batch = availableBatches(0, Math.max(1, recipe.getInputCount()));
        int quenchPerBatch = recipe.getQuenchFluid().getAmount();
        if (quenchPerBatch > 0) {
            batch = Math.min(batch, quenchFluidTank.getFluidAmount() / quenchPerBatch);
        }
        if (batch <= 0 || !canFitInOutputs(scaled(recipe.getResult(), batch))) {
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
            ItemStack remainder = insertIntoOutputs(scaled(recipe.getResult(), batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, recipe.getInputCount() * batch);
            drainTank(quenchFluidTank, recipe.getQuenchFluid().getAmount() * batch);
            MachineAtmosphere.burstQuenchSteam(level, worldPosition);
            progress = 0;
            setChanged();
        }
    }

    public static boolean isForgeTempered(ItemStack stack) {
        return !stack.isEmpty() && MoltaItemData.isForgeTempered(stack);
    }

    public boolean canTemperInWorld(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return ForgeTemperLogic.isTemperCandidate(
                ForgeTemperEvents.isTemperableGear(stack), isForgeTempered(stack))
                && hasTemperFluid();
    }

    public boolean tryTemperInWorld(ServerLevel serverLevel, ItemStack stack) {
        return tryTemperInWorld(serverLevel, null, stack);
    }

    public boolean tryTemperInWorld(ServerLevel serverLevel, @Nullable Player player, ItemStack stack) {
        if (!canTemperInWorld(stack)) {
            return false;
        }
        if (stack.getCount() > 1) {
            ItemStack single = stack.copyWithCount(1);
            applyTemperAndHeal(single);
            stack.shrink(1);
            if (player != null) {
                if (!player.getInventory().add(single)) {
                    player.drop(single, false);
                }
            } else {
                ItemEntity drop = new ItemEntity(serverLevel,
                        worldPosition.getX() + 0.5D, worldPosition.getY() + 1.0D, worldPosition.getZ() + 0.5D,
                        single);
                drop.setDefaultPickUpDelay();
                serverLevel.addFreshEntity(drop);
            }
        } else {
            applyTemperAndHeal(stack);
        }
        drainTank(quenchFluidTank, ForgeTemperLogic.TEMPER_FLUID_MB);
        emitTemperEffects(serverLevel);
        MoltaFluidStack remaining = quenchFluidTank.getFluidInTank(0);
        lastSyncedFluid = remaining.isEmpty() ? null : remaining.getFluid();
        lastSyncedAmount = remaining.getAmount();
        setChanged();
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        return true;
    }

    private boolean temperTick(ItemStack input) {
        if (input.isEmpty()
                || !ForgeTemperLogic.isTemperCandidate(
                        ForgeTemperEvents.isTemperableGear(input), isForgeTempered(input))
                || !hasTemperFluid()) {
            return false;
        }
        ItemStack tempered = input.copy();
        tempered.setCount(1);
        applyTemperAndHeal(tempered);
        if (!canFitInOutputs(tempered)) {
            setActive(false);
            return true;
        }
        effectiveTicks = effectiveTicksFor(BASE_TICKS);
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return true;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            ItemStack remainder = insertIntoOutputs(tempered);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return true;
            }
            consumeFromSlot(0, 1);
            drainTank(quenchFluidTank, ForgeTemperLogic.TEMPER_FLUID_MB);
            if (level instanceof ServerLevel serverLevel) {
                emitTemperEffects(serverLevel);
            }
            progress = 0;
            setChanged();
        }
        return true;
    }

    private static void applyTemperAndHeal(ItemStack stack) {
        MoltaItemData.setForgeTempered(stack, true);
        ForgeTemperEvents.applyTemperingModifiers(stack);
        int heal = ForgeTemperLogic.temperedDurabilityHeal(stack.getMaxDamage());
        if (heal > 0 && stack.getDamageValue() > 0) {
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - heal));
        }
    }

    private void emitTemperEffects(ServerLevel serverLevel) {
        MachineAtmosphere.burstQuenchSteam(serverLevel, worldPosition);
        serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                SoundSource.BLOCKS, 0.45F, 1.20F);
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                worldPosition.getX() + 0.5D, worldPosition.getY() + 0.9D, worldPosition.getZ() + 0.5D,
                ForgeTemperLogic.TEMPER_SPARK_COUNT, 0.30D, 0.15D, 0.30D, 0.08D);
    }

    private boolean hasTemperFluid() {
        MoltaFluidStack fluid = quenchFluidTank.getFluidInTank(0);
        if (fluid.isEmpty()) {
            return false;
        }
        boolean coolant = fluid.getFluid() == ModFluids.COOLANT_FLUID.get();
        boolean catalyst = fluid.getFluid() == ModFluids.CATALYST_OIL.get();
        return ForgeTemperLogic.acceptsQuenchFluid(coolant, catalyst, fluid.getAmount());
    }

    /**
     * Emergency quench repair when no quenching recipe matches: a damaged
     * damageable input plus at least {@link #REPAIR_COOLANT_MB} of coolant in
     * the tank restores half the item's max durability (capped at full) into
     * the output slot, spending superheated steam each tick and the coolant
     * at completion.
     *
     * @return true when the repair path owns the tick (even while waiting for
     *         steam or output space), false when the input is not repairable
     */
    private boolean repairTick(ItemStack input) {
        if (input.isEmpty() || !input.isDamageableItem() || !input.isDamaged() || !hasRepairCoolant()) {
            return false;
        }
        ItemStack repaired = input.copy();
        int repairAmount = Math.max(1, Math.round(repaired.getMaxDamage() * REPAIR_FRACTION));
        repaired.setDamageValue(Math.max(0, repaired.getDamageValue() - repairAmount));
        if (!canFitInOutputs(repaired)) {
            setActive(false);
            return true;
        }
        effectiveTicks = BASE_TICKS;
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return true;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            ItemStack remainder = insertIntoOutputs(repaired);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return true;
            }
            consumeFromSlot(0, 1);
            drainTank(quenchFluidTank, REPAIR_COOLANT_MB);
            MachineAtmosphere.burstQuenchSteam(level, worldPosition);
            progress = 0;
            setChanged();
        }
        return true;
    }

    private boolean hasRepairCoolant() {
        MoltaFluidStack fluid = quenchFluidTank.getFluidInTank(0);
        return !fluid.isEmpty() && fluid.getFluid() == ModFluids.COOLANT_FLUID.get()
                && fluid.getAmount() >= REPAIR_COOLANT_MB;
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
                return new QuenchingBathMenu(windowId, playerInventory, QuenchingBathBlockEntity.this);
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

    public MachineAnimation<QuenchingBathBlockEntity> animation() {
        return animation;
    }

    @Override
    protected ItemStack getDisplayStack() {
        ItemStack in = inventory.getStackInSlot(0);
        return in.isEmpty() ? inventory.getStackInSlot(1) : in;
    }

    private static final int FLUID_SYNC_STEP_MB = 125;

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        MoltaFluidStack current = quenchFluidTank.getFluidInTank(0);
        Fluid fluid = current.isEmpty() ? null : current.getFluid();
        int amount = current.getAmount();
        boolean emptyFlipped = (amount == 0) != (lastSyncedAmount == 0);
        boolean temperThresholdFlipped = (amount < ForgeTemperLogic.TEMPER_FLUID_MB)
                != (lastSyncedAmount < ForgeTemperLogic.TEMPER_FLUID_MB);
        if (fluid != lastSyncedFluid || emptyFlipped || temperThresholdFlipped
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
        tag.put("QuenchFluidTank", quenchFluidTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("QuenchFluidTank")) {
            quenchFluidTank.readFromNBT(tag.getCompound("QuenchFluidTank"));
        }
        MoltaFluidStack loaded = quenchFluidTank.getFluidInTank(0);
        lastSyncedFluid = loaded.isEmpty() ? null : loaded.getFluid();
        lastSyncedAmount = loaded.getAmount();
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: superheated steam (fill-only). Tank 1: quench fluid (fill-only). Nothing drains out. */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> quenchFluidTank.getFluidInTank(0);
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
            return quenchFluidTank.fill(resource, action);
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
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, quenchFluidTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, quenchFluidTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, quenchFluidTank);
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
            for (Vec3i offset : QuenchingBathBlock.FOOTPRINT.worldOffsets(dir)) {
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
