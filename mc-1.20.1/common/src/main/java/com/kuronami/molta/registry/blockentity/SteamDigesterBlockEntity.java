package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamDigesterLogic;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.recipe.DigestingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamDigesterBlock;
import com.kuronami.molta.registry.menu.SteamDigesterMenu;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.sound.SoundKit;
import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidSnapshots;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * High-pressure steam digester (Era 2, 2x2x1): accepts normal or superheated
 * steam (4,000 mB, 24 mB/t base), up to two item inputs and an optional tagged
 * input fluid, checks recipe BAR pressure bounds before advancing, and vents a
 * one-shot steam blowdown with smoke burst on cycle completion.
 *
 * <p>Inventory (7 slots): 0=primary input, 1=secondary input, 2-4=upgrade
 * modules, 5=primary output, 6=secondary output.
 */
public class SteamDigesterBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 24;
    public static final int BASE_TICKS = 100;
    public static final int TANK_CAPACITY_MB = 4000;
    public static final int PUSH_MB_PER_TICK = 200;

    public static final int PRIMARY_INPUT_SLOT = 0;
    public static final int SECONDARY_INPUT_SLOT = 1;
    public static final int PRIMARY_OUTPUT_SLOT = 5;
    public static final int SECONDARY_OUTPUT_SLOT = 6;

    private static final int[] OUTPUT_SLOTS = {PRIMARY_OUTPUT_SLOT, SECONDARY_OUTPUT_SLOT};
    private static final int[] MODULE_SLOTS = {2, 3, 4};

    private final MachineAnimation<SteamDigesterBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank inputFluidTank = new MoltaFluidTank(TANK_CAPACITY_MB, this::isValidInputFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaFluidTank outputTank = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !stack.isEmpty()) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();
    private final Map<String, BlockFluidCache> pushCaches = new HashMap<>();

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    @Nullable
    private ResourceLocation activeRecipeId;
    private SteamPressureLogic.PressureGate pressureGateState = SteamPressureLogic.PressureGate.OK;
    private float requiredMinBar;
    private float requiredMaxBar;

    public SteamDigesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_DIGESTER.get(), pos, state, 7, STEAM_CAPACITY_MB);
    }

    @Override
    protected boolean isSteamTankFluid(MoltaFluidStack stack) {
        return ModFluids.isAnySteam(stack);
    }

    private boolean isValidInputFluid(MoltaFluidStack stack) {
        if (stack.isEmpty() || isSteamTankFluid(stack)) {
            return false;
        }
        if (level == null) {
            return true;
        }
        boolean anyRecipeHasFluidTag = false;
        for (DigestingRecipe recipe : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.DIGESTING.get())) {
            TagKey<Fluid> tag = recipe.getInputFluidTag().orElse(null);
            if (tag != null) {
                anyRecipeHasFluidTag = true;
                if (stack.is(tag)) {
                    return true;
                }
            }
        }
        return !anyRecipeHasFluidTag;
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot == PRIMARY_OUTPUT_SLOT || slot == SECONDARY_OUTPUT_SLOT) {
            return false;
        }
        if (slot >= 2 && slot <= 4) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        if (level == null || stack.isEmpty()) {
            return true;
        }
        if (slot == PRIMARY_INPUT_SLOT) {
            for (DigestingRecipe r : level.getRecipeManager()
                    .getAllRecipesFor(ModRecipeTypes.DIGESTING.get())) {
                if (r.getInput().test(stack)) {
                    return true;
                }
            }
            return false;
        }
        if (slot == SECONDARY_INPUT_SLOT) {
            for (DigestingRecipe r : level.getRecipeManager()
                    .getAllRecipesFor(ModRecipeTypes.DIGESTING.get())) {
                if (r.getSecondaryInputCount() > 0 && r.getSecondaryInput().isPresent()
                        && r.getSecondaryInput().get().test(stack)) {
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == PRIMARY_INPUT_SLOT || slot == SECONDARY_INPUT_SLOT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == PRIMARY_OUTPUT_SLOT || slot == SECONDARY_OUTPUT_SLOT;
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
        return SteamDigesterBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamDigesterBlock.FACING);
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

    public SteamPressureLogic.PressureGate getPressureGateState() {
        return pressureGateState;
    }

    public float getRequiredMinBar() {
        return requiredMinBar;
    }

    public float getRequiredMaxBar() {
        return requiredMaxBar;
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

    private boolean canHoldSlotOutput(int slot, ItemStack out) {
        if (out.isEmpty()) {
            return true;
        }
        ItemStack current = inventory.getStackInSlot(slot);
        int limit = Math.min(out.getMaxStackSize(), inventory.getSlotLimit(slot));
        if (current.isEmpty()) {
            return out.getCount() <= limit;
        }
        return ItemStack.isSameItemSameTags(current, out) && current.getCount() + out.getCount() <= limit;
    }

    private boolean canHoldFluidOutput(MoltaFluidStack out) {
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

        ItemStack primaryIn = inventory.getStackInSlot(PRIMARY_INPUT_SLOT);
        ItemStack secondaryIn = inventory.getStackInSlot(SECONDARY_INPUT_SLOT);
        DigestingRecipeInput recipeInput = new DigestingRecipeInput(
                primaryIn.copy(), secondaryIn.copy(), inputFluidTank.getFluidInTank(0).copy());

        DigestingRecipe recipe = null;
        for (DigestingRecipe candidate : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.DIGESTING.get())) {
            if (candidate.matches(recipeInput, level)) {
                recipe = candidate;
                break;
            }
        }

        if (recipe == null) {
            progress = 0;
            activeRecipeId = null;
            effectiveTicks = BASE_TICKS;
            pressureGateState = SteamPressureLogic.PressureGate.OK;
            requiredMinBar = 0.0F;
            requiredMaxBar = 0.0F;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }
        ResourceLocation matchedId = recipe.getId();
        if (activeRecipeId != null && !activeRecipeId.equals(matchedId)) {
            progress = 0;
        }
        activeRecipeId = matchedId;

        requiredMinBar = recipe.getMinBar();
        requiredMaxBar = recipe.getMaxBar();
        effectiveTicks = effectiveTicksFor(recipe.getTicks());

        int batch = availableBatches(PRIMARY_INPUT_SLOT, Math.max(1, recipe.getInputCount()));
        if (recipe.getSecondaryInputCount() > 0 && recipe.getSecondaryInput().isPresent()) {
            batch = Math.min(batch, availableBatches(SECONDARY_INPUT_SLOT, recipe.getSecondaryInputCount()));
        }
        int fluidPer = recipe.getInputFluidMb();
        if (fluidPer > 0) {
            batch = Math.min(batch, inputFluidTank.getFluidAmount() / fluidPer);
        }

        ItemStack resolvedPrimary = recipe.resolveOutput(level.registryAccess());
        ItemStack resolvedSecondary = recipe.resolveSecondary(level.registryAccess());
        ItemStack batchPrimary = scaled(resolvedPrimary, batch);
        ItemStack batchSecondary = scaled(resolvedSecondary, batch);
        MoltaFluidStack batchOutFluid = scaledFluid(recipe.getOutputFluid(), batch);
        boolean checkSecondarySpace = !batchSecondary.isEmpty() && recipe.getSecondaryChance() > 0.0F;

        if (batch <= 0
                || !canHoldSlotOutput(PRIMARY_OUTPUT_SLOT, batchPrimary)
                || (checkSecondarySpace && !canHoldSlotOutput(SECONDARY_OUTPUT_SLOT, batchSecondary))
                || !canHoldFluidOutput(batchOutFluid)) {
            pressureGateState = SteamPressureLogic.PressureGate.OK;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }

        SteamPressureLogic.PressureGate gate = evaluateRecipePressure(
                recipe.getMinBar(), recipe.getMaxBar());
        pressureGateState = gate;
        if (gate != SteamPressureLogic.PressureGate.OK) {
            setActive(false);
            if (level instanceof ServerLevel serverLevel && gate == SteamPressureLogic.PressureGate.TOO_HIGH) {
                if (tickCount % 10 == 0) {
                    emitOverpressureJet(serverLevel);
                }
                if (SteamDigesterLogic.shouldTriggerReliefHiss(gate, tickCount)) {
                    emitReliefSteam(serverLevel);
                }
            }
            return;
        }

        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return;
        }

        progress++;
        setActive(true);
        if (tickCount % 6 == 0 && level instanceof ServerLevel serverLevel) {
            BlockPos chimney = chimneyPos();
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                    chimney.getX() + 0.5, chimney.getY() + 1.05, chimney.getZ() + 0.5,
                    2, 0.10, 0.08, 0.10, 0.03);
        }
        if (progress >= effectiveTicks) {
            if (!batchOutFluid.isEmpty()) {
                int filled = outputTank.fill(batchOutFluid, MoltaFluidHandler.FluidAction.EXECUTE);
                if (filled < batchOutFluid.getAmount()) {
                    progress = effectiveTicks;
                    setActive(false);
                    return;
                }
            }
            if (!batchPrimary.isEmpty()) {
                insertIntoSlot(PRIMARY_OUTPUT_SLOT, batchPrimary);
            }
            if (!resolvedSecondary.isEmpty() && recipe.getSecondaryChance() > 0.0F) {
                float chance = Math.min(1.0F, recipe.getSecondaryChance()
                        + (hasByproductSieve() ? 0.15F : 0.0F)
                        + overdriveByproductBonus());
                for (int i = 0; i < batch; i++) {
                    if (level.random.nextFloat() < chance) {
                        insertIntoSlot(SECONDARY_OUTPUT_SLOT, resolvedSecondary.copy());
                    }
                }
            }

            consumeFromSlot(PRIMARY_INPUT_SLOT, recipe.getInputCount() * batch);
            if (recipe.getSecondaryInputCount() > 0 && recipe.getSecondaryInput().isPresent()) {
                consumeFromSlot(SECONDARY_INPUT_SLOT, recipe.getSecondaryInputCount() * batch);
            }
            drainInputFluid(recipe.getInputFluidMb() * batch);

            performBlowdown(recipe.getBlowdownMb());
            progress = 0;
            setChanged();
        }
    }

    private void insertIntoSlot(int slot, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack current = inventory.getStackInSlot(slot);
        if (current.isEmpty()) {
            inventory.setStackInSlot(slot, stack.copy());
        } else if (ItemStack.isSameItemSameTags(current, stack)) {
            int limit = Math.min(current.getMaxStackSize(), inventory.getSlotLimit(slot));
            int add = Math.min(stack.getCount(), Math.max(0, limit - current.getCount()));
            if (add > 0) {
                current.grow(add);
            }
        }
    }

    private void drainInputFluid(int amount) {
        if (amount > 0 && !inputFluidTank.getFluidInTank(0).isEmpty()) {
            inputFluidTank.drain(
                    new MoltaFluidStack(inputFluidTank.getFluidInTank(0).getFluid(), amount),
                    MoltaFluidHandler.FluidAction.EXECUTE);
        }
    }

    /**
     * Axis C blowdown: drains {@code blowdownMb} in one shot from the connected
     * steam segment (falling back to the internal tank), plays the blowdown
     * exhaust sound, and emits a white-smoke particle burst from the chimney.
     */
    private void performBlowdown(int blowdownMb) {
        int remaining = Math.max(0, blowdownMb);
        if (remaining > 0) {
            SteamSegment segment = adjacentPoolSegment();
            if (segment != null) {
                MoltaFluidStack template = segment.getFluidTemplate();
                if (!template.isEmpty() && isSteamTankFluid(template)) {
                    int available = (int) Math.min(Integer.MAX_VALUE, segment.amountMb());
                    int target = SteamDigesterLogic.computeBlowdownDrain(available, remaining);
                    if (target > 0) {
                        MoltaFluidStack drained = segment.drain(template.copyWithAmount(target),
                                MoltaFluidHandler.FluidAction.EXECUTE, target);
                        remaining -= drained.getAmount();
                        if (drained.getAmount() > 0) {
                            segment.recordDemandFlow(drained.getAmount());
                            setChanged();
                        }
                    }
                }
            }
            int tankDrain = SteamDigesterLogic.computeBlowdownDrain(steamTank.getFluidAmount(), remaining);
            if (tankDrain > 0) {
                steamTank.drain(tankDrain, MoltaFluidHandler.FluidAction.EXECUTE);
                setChanged();
            }
        }

        if (level instanceof ServerLevel serverLevel) {
            BlockPos chimney = chimneyPos();
            SoundKit.play(serverLevel, chimney, ModSounds.DIGESTER_BLOWDOWN.get(),
                    SoundSource.BLOCKS, 0.55F, 1.0F, SoundKit.SPREAD_MECHANISM);
            double cx = chimney.getX() + 0.5;
            double cy = chimney.getY() + 1.05;
            double cz = chimney.getZ() + 0.5;
            serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy, cz,
                    14, 0.16, 0.18, 0.16, 0.07);
            serverLevel.sendParticles(ModParticles.STEAM_JET.get(), cx, cy, cz,
                    12, 0.14, 0.22, 0.14, 0.10);
        }
    }

    private void emitOverpressureJet(ServerLevel serverLevel) {
        BlockPos chimney = chimneyPos();
        double cx = chimney.getX() + 0.5;
        double cy = chimney.getY() + 1.05;
        double cz = chimney.getZ() + 0.5;
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(), cx, cy, cz,
                3, 0.12, 0.16, 0.12, 0.06);
        serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy, cz,
                1, 0.08, 0.10, 0.08, 0.04);
    }

    private void emitReliefSteam(ServerLevel serverLevel) {
        BlockPos chimney = chimneyPos();
        MoltaSoundCues.playReliefHiss(serverLevel, chimney, SoundSource.BLOCKS, 0.18F, 1.10F);
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                chimney.getX() + 0.5, chimney.getY() + 1.0, chimney.getZ() + 0.5,
                4, 0.12, 0.15, 0.12, 0.04);
    }

    private BlockPos chimneyPos() {
        Direction facing = machineFacing();
        Direction right = facing.getClockWise();
        return worldPosition.offset(right.getStepX(), 1, right.getStepZ());
    }

    @Nullable
    private ServerLevel serverTickLevel() {
        return level instanceof ServerLevel serverLevel ? serverLevel : null;
    }

    /** Pushes up to {@link #PUSH_MB_PER_TICK} mB of output fluid to adjacent fluid handlers. */
    private void pushOutputs(@Nullable ServerLevel serverLevel) {
        if (serverLevel == null || outputTank.getFluidAmount() <= 0) {
            return;
        }
        int remaining = Math.min(PUSH_MB_PER_TICK, outputTank.getFluidAmount());
        var cells = MachinePlacementSupport.occupiedPositions(worldPosition, machineFacing(), footprint());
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
                SteamSegment neighborSeg = com.kuronami.molta.network.steam.SteamNetworkManager
                        .get(serverLevel).getSegment(serverLevel, neighborPos);
                if (neighborSeg != null && neighborSeg.isSteamOrWasSteam()) {
                    continue;
                }
                String key = neighborPos.toString() + "|" + dir.getOpposite().getSerializedName();
                BlockFluidCache cache = pushCaches.computeIfAbsent(key,
                        k -> MoltaTransfer.get().createFluidCache(serverLevel, neighborPos, dir.getOpposite()));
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
                return new SteamDigesterMenu(windowId, playerInventory, SteamDigesterBlockEntity.this);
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

    public MachineAnimation<SteamDigesterBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putInt("PressureGate", pressureGateState.ordinal());
        tag.putFloat("RequiredMinBar", requiredMinBar);
        tag.putFloat("RequiredMaxBar", requiredMaxBar);
        tag.put("InputFluidTank", inputFluidTank.writeToNBT(new CompoundTag()));
        tag.put("OutputTank", outputTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        int gateOrdinal = tag.getInt("PressureGate");
        SteamPressureLogic.PressureGate[] gates = SteamPressureLogic.PressureGate.values();
        pressureGateState = (gateOrdinal >= 0 && gateOrdinal < gates.length)
                ? gates[gateOrdinal] : SteamPressureLogic.PressureGate.OK;
        requiredMinBar = tag.getFloat("RequiredMinBar");
        requiredMaxBar = tag.getFloat("RequiredMaxBar");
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

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamDigesterBlock.FOOTPRINT.worldOffsets(dir)) {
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

    /** Tank 0: steam (fill-only). Tank 1: input fluid (fill-only). Tank 2: output fluid (drain-only). */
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
                case 1 -> isValidInputFluid(stack);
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
            if (isValidInputFluid(resource)) {
                return inputFluidTank.fill(resource, action);
            }
            return 0;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || isSteamTankFluid(resource)) {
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
            return MoltaFluidSnapshots.capture(steamTank, inputFluidTank, outputTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaFluidSnapshots.restore(snapshot, steamTank, inputFluidTank, outputTank);
        }

        @Override
        public void onFinalCommit() {
            MoltaFluidSnapshots.commit(steamTank, inputFluidTank, outputTank);
        }
    }
}
