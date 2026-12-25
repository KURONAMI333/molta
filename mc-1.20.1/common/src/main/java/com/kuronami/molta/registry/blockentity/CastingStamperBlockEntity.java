package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.recipe.CastingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CastingStamperBlock;
import com.kuronami.molta.registry.menu.CastingStamperMenu;
import com.kuronami.molta.machine.MachineAtmosphere;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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
 * Casting stamper: consumes molten fluid (and the cast itself when the recipe
 * sets consume_cast, as in molten coating) to stamp results into the output
 * slot at 16 mB/t steam. The molten tank is fill-only from outside.
 */
public class CastingStamperBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 16;
    public static final int BASE_TICKS = 80;
    public static final int TANK_CAPACITY_MB = 4000;
    public static final int FOUNDRY_SURGE_MAX_TICKS = 120;

    private static final int[] OUTPUT_SLOTS = {1};
    private static final int[] MODULE_SLOTS = {2, 3, 4};

    private final MachineAnimation<CastingStamperBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank moltenTank = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !isSteam(stack));
    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    private int foundrySurgeTicks;
    @Nullable
    private CastingRecipe currentRecipe;
    @Nullable
    private ItemStack currentResult;

    public CastingStamperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CASTING_STAMPER.get(), pos, state, 5);
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 2) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        // Slot 0 accepts casts and molten-coating base items alike; slot 1 is the output.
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
        return CastingStamperBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(CastingStamperBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public MoltaFluidTank getMoltenTank() {
        return moltenTank;
    }

    public int getMoltenAmount() {
        return moltenTank.getFluidAmount();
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
        ItemStack castStack = inventory.getStackInSlot(0);
        MoltaFluidStack molten = moltenTank.getFluidInTank(0);
        if (castStack.isEmpty() || molten.isEmpty()) {
            currentRecipe = null;
            currentResult = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        CastingRecipeInput recipeInput = new CastingRecipeInput(molten.copy(), castStack);
        CastingRecipe found = null;
        ItemStack foundResult = ItemStack.EMPTY;
        for (CastingRecipe holder : level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.CASTING.get())) {
            CastingRecipe candidate = holder;
            if (candidate.matches(recipeInput, level)) {
                ItemStack resolved = candidate.resolveResult(level);
                if (!resolved.isEmpty()) {
                    found = candidate;
                    foundResult = resolved;
                    break;
                }
            }
        }
        if (found == null) {
            currentRecipe = null;
            currentResult = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        currentRecipe = found;
        currentResult = foundResult;
        int baseEffective = effectiveTicksFor(found.getTicks());
        effectiveTicks = surged
                ? Math.max(1, (int) Math.round(baseEffective / 1.35D))
                : baseEffective;
        int batch = Math.min(batchSize(), molten.getAmount() / Math.max(1, found.getAmount()));
        batch = CastingRecipe.batchLimit(found.isConsumeCast(), batch, castStack.getCount());
        if (batch <= 0 || !canFitInOutputs(scaled(foundResult, batch))) {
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
            ItemStack remainder = insertIntoOutputs(scaled(foundResult, batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            moltenTank.drain(new MoltaFluidStack(molten.getFluid(), found.getAmount() * batch), MoltaFluidHandler.FluidAction.EXECUTE);
            if (found.isConsumeCast()) {
                consumeFromSlot(0, batch);
            }
            consumeImpactSteamPulse(160);
            MoltaSoundCues.playStamperClang(level, worldPosition, SoundSource.BLOCKS, 0.50F, 1.0F);
            MachineAtmosphere.burstStampImpact(level, worldPosition);
            progress = 0;
            setChanged();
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
                return new CastingStamperMenu(windowId, playerInventory, CastingStamperBlockEntity.this);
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

    public MachineAnimation<CastingStamperBlockEntity> animation() {
        return animation;
    }

    @Override
    protected ItemStack getDisplayStack() {
        ItemStack out = inventory.getStackInSlot(1);
        return out.isEmpty() ? inventory.getStackInSlot(0) : out;
    }

    private static final int FLUID_SYNC_STEP_MB = 125;

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        MoltaFluidStack current = moltenTank.getFluidInTank(0);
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
        tag.putInt("FoundrySurgeTicks", foundrySurgeTicks);
        tag.put("MoltenTank", moltenTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        foundrySurgeTicks = Math.max(0, Math.min(FOUNDRY_SURGE_MAX_TICKS, tag.getInt("FoundrySurgeTicks")));
        if (tag.contains("MoltenTank")) {
            moltenTank.readFromNBT(tag.getCompound("MoltenTank"));
        }
        MoltaFluidStack loaded = moltenTank.getFluidInTank(0);
        lastSyncedFluid = loaded.isEmpty() ? null : loaded.getFluid();
        lastSyncedAmount = loaded.getAmount();
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: steam (fill-only). Tank 1: molten input (fill-only, never drainable). */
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
            return tank == 1 ? moltenTank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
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
            return tank == 1 && !stack.isEmpty() && !isSteam(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            if (isSteam(resource)) {
                return steamTank.fill(resource, action);
            }
            return moltenTank.fill(resource, action);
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
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, moltenTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, moltenTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, moltenTank);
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
            for (Vec3i offset : CastingStamperBlock.FOOTPRINT.worldOffsets(dir)) {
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
