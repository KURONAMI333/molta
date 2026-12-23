package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.PressStrikeLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.network.CameraShakeServer;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.CrushingRecipeInput;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.RollingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.GreatForgePressBlock;
import com.kuronami.molta.registry.menu.GreatForgePressMenu;
import com.kuronami.molta.machine.MachineAtmosphere;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Great forge press: a large superheated-steam press that runs rolling and
 * crushing recipes over up to eight input slots at once (one unit per slot
 * per cycle). Steam is drawn in one impact at the strike frame (3,200 mB at
 * one batch, scaling to 6,400 mB at eight), not per tick.
 */
public class GreatForgePressBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 240;
    public static final int BASE_TICKS = 40;
    public static final int INPUT_SLOTS = 8;
    public static final int OUTPUT_SLOT = 8;
    public static final int MODULE_START = 9;
    /** Internal tank sized so even a full 8-parallel 6,400 mB strike never starves. */
    public static final int STEAM_CAPACITY_MB = 8000;

    private static final int[] OUTPUT_SLOTS = {OUTPUT_SLOT};
    private static final int[] MODULE_SLOTS = {9, 10, 11};

    private final MachineAnimation<GreatForgePressBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public GreatForgePressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GREAT_FORGE_PRESS.get(), pos, state, 12, STEAM_CAPACITY_MB);
    }

    @Override
    protected boolean isSteamTankFluid(MoltaFluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= MODULE_START) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES) && !isParallelChamber(stack);
        }
        return true;
    }

    @Override
    public boolean allowsParallelChamber() {
        return false;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot < INPUT_SLOTS;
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
    public int baseSteamPerTick() {
        return BASE_STEAM_PER_TICK;
    }

    @Override
    protected MachineFootprint footprint() {
        return GreatForgePressBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(GreatForgePressBlock.FACING);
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

    /**
     * Units of the anchor stack available across every input slot, capped at
     * one strike's maximum. A single slot holding 64 counts as 8 units, so a
     * hopper-fed press is no longer stuck at one parallel.
     */
    private int matchingUnits(ItemStack anchor, int perUnit) {
        if (anchor.isEmpty() || perUnit <= 0) {
            return 0;
        }
        int[] counts = new int[INPUT_SLOTS];
        boolean[] matches = new boolean[INPUT_SLOTS];
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            counts[slot] = stack.getCount();
            matches[slot] = ItemStack.isSameItemSameComponents(stack, anchor);
        }
        return PressStrikeLogic.matchingUnits(counts, matches, perUnit);
    }

    /** Removes {@code units * perUnit} items of the anchor stack, slot by slot. */
    private void consumeUnits(ItemStack anchor, int perUnit, int units) {
        int[] counts = new int[INPUT_SLOTS];
        boolean[] matches = new boolean[INPUT_SLOTS];
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            counts[slot] = stack.getCount();
            matches[slot] = ItemStack.isSameItemSameComponents(stack, anchor);
        }
        int[] plan = PressStrikeLogic.consumePlan(counts, matches, perUnit, units);
        for (int slot = 0; slot < plan.length; slot++) {
            if (plan[slot] > 0) {
                consumeFromSlot(slot, plan[slot]);
            }
        }
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        ItemStack anchor = ItemStack.EMPTY;
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                anchor = inventory.getStackInSlot(slot);
                break;
            }
        }
        if (anchor.isEmpty()) {
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        SmithingMatch smithing = findSmithingMatch();
        if (smithing != null) {
            processSmithing(smithing);
            return;
        }
        Optional<RecipeHolder<RollingRecipe>> rolling = level instanceof net.minecraft.server.level.ServerLevel serverLevel
                ? serverLevel.recipeAccess().getRecipeFor(ModRecipeTypes.ROLLING.get(),
                        new RollingRecipeInput(anchor), level)
                : Optional.empty();
        if (rolling.isPresent()) {
            processRolling(rolling.get().value());
            return;
        }
        Optional<RecipeHolder<CrushingRecipe>> crushing = level instanceof net.minecraft.server.level.ServerLevel serverLevel
                ? serverLevel.recipeAccess().getRecipeFor(ModRecipeTypes.CRUSHING.get(),
                        new CrushingRecipeInput(anchor), level)
                : Optional.empty();
        if (crushing.isPresent()) {
            processCrushing(crushing.get().value());
            return;
        }
        progress = 0;
        effectiveTicks = BASE_TICKS;
        setActive(false);
    }

    private record SmithingMatch(int templateSlot, int baseSlot, int additionSlot, int units, ItemStack result) {
    }

    private void processSmithing(SmithingMatch match) {
        effectiveTicks = effectiveTicksFor(BASE_TICKS);
        ItemStack batchOutput = match.result().copy();
        batchOutput.setCount(batchOutput.getCount() * match.units());
        if (!canFitInOutputs(batchOutput)) {
            setActive(false);
            return;
        }
        if (!hasImpactSteam(match.units())) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            if (!tryConsumeImpactSteam(match.units())) {
                setActive(false);
                return;
            }
            ItemStack remainder = insertIntoOutputs(batchOutput);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            int perUnit = match.units();
            consumeFromSlot(match.templateSlot(), perUnit);
            consumeFromSlot(match.baseSlot(), perUnit);
            consumeFromSlot(match.additionSlot(), perUnit);
            MachineAtmosphere.burstStampImpact(level, worldPosition);
            MoltaSoundCues.playStamperClang(level, worldPosition, SoundSource.BLOCKS, 0.55F, 0.75F);
            burstImpactParticles();
            progress = 0;
        }
    }

    /**
     * Finds the best smithing-transform recipe that fits three distinct
     * non-empty input slots. Armor trims are not transforms and never match.
     */
    @Nullable
    private SmithingMatch findSmithingMatch() {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return null;
        }
        SmithingMatch best = null;
        for (RecipeHolder<?> holder : serverLevel.recipeAccess().getRecipes()) {
            if (!(holder.value() instanceof SmithingTransformRecipe recipe)) {
                continue;
            }
            for (int templateSlot = 0; templateSlot < INPUT_SLOTS; templateSlot++) {
                ItemStack template = inventory.getStackInSlot(templateSlot);
                if (template.isEmpty() || recipe.templateIngredient().map(ing -> !ing.test(template)).orElse(true)) {
                    continue;
                }
                for (int baseSlot = 0; baseSlot < INPUT_SLOTS; baseSlot++) {
                    if (baseSlot == templateSlot) {
                        continue;
                    }
                    ItemStack base = inventory.getStackInSlot(baseSlot);
                    if (base.isEmpty() || !recipe.baseIngredient().test(base)) {
                        continue;
                    }
                    for (int additionSlot = 0; additionSlot < INPUT_SLOTS; additionSlot++) {
                        if (additionSlot == templateSlot || additionSlot == baseSlot) {
                            continue;
                        }
                        ItemStack addition = inventory.getStackInSlot(additionSlot);
                        if (addition.isEmpty()
                                || recipe.additionIngredient().map(ing -> !ing.test(addition)).orElse(true)) {
                            continue;
                        }
                        SmithingRecipeInput input = new SmithingRecipeInput(template, base, addition);
                        if (!recipe.matches(input, level)) {
                            continue;
                        }
                        ItemStack result = recipe.assemble(input);
                        if (result.isEmpty()) {
                            continue;
                        }
                        int resultCount = Math.max(1, result.getCount());
                        int maxByOutputStack = result.getMaxStackSize() / resultCount;
                        if (maxByOutputStack <= 0) {
                            continue;
                        }
                        int units = Math.min(Math.min(template.getCount(), Math.min(base.getCount(), addition.getCount())),
                                Math.min(maxByOutputStack, INPUT_SLOTS));
                        while (units > 0
                                && (!canFitInOutputs(result.copyWithCount(resultCount * units))
                                        || !hasImpactSteam(units))) {
                            units--;
                        }
                        if (units > 0 && (best == null || units > best.units())) {
                            best = new SmithingMatch(templateSlot, baseSlot, additionSlot, units, result);
                        }
                    }
                }
            }
        }
        return best;
    }

    private void processRolling(RollingRecipe recipe) {
        int perUnit = Math.max(1, recipe.getInputCount());
        ItemStack anchor = inventory.getStackInSlot(firstFilledSlot());
        int units = matchingUnits(anchor, perUnit);
        if (units <= 0) {
            progress = 0;
            setActive(false);
            return;
        }
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        ItemStack batchOutput = recipe.getResult().copy();
        batchOutput.setCount(batchOutput.getCount() * units);
        if (!canFitInOutputs(batchOutput)) {
            setActive(false);
            return;
        }
        if (!hasImpactSteam(units)) {
            // Starved: stop the animation and sound instead of spinning
            // the whole cycle with nothing to draw at the strike frame.
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            if (!tryConsumeImpactSteam(units)) {
                // Lost a race for the steam: hold progress at the strike
                // frame and retry next tick until the full draw is available.
                setActive(false);
                return;
            }
            ItemStack remainder = insertIntoOutputs(batchOutput);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeUnits(anchor, perUnit, units);
            MachineAtmosphere.burstStampImpact(level, worldPosition);
            MoltaSoundCues.playStamperClang(level, worldPosition, SoundSource.BLOCKS, 0.55F, 0.75F);
            burstImpactParticles();
            progress = 0;
        }
    }

    private void processCrushing(CrushingRecipe recipe) {
        ItemStack anchor = inventory.getStackInSlot(firstFilledSlot());
        int units = matchingUnits(anchor, 1);
        if (units <= 0) {
            progress = 0;
            setActive(false);
            return;
        }
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        ItemStack batchOutput = recipe.getPrimaryOutput().copy();
        batchOutput.setCount(batchOutput.getCount() * units);
        if (!canFitInOutputs(batchOutput)) {
            setActive(false);
            return;
        }
        if (!hasImpactSteam(units)) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            if (!tryConsumeImpactSteam(units)) {
                setActive(false);
                return;
            }
            ItemStack remainder = insertIntoOutputs(batchOutput);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeUnits(anchor, 1, units);
            // One byproduct roll per crushed unit, exactly like the Lv 1 crusher.
            ItemStack secondary = recipe.getSecondaryOutput();
            float secChance = PressStrikeLogic.secondaryChance(recipe.getSecondaryChance(), hasByproductSieve())
                    + overdriveByproductBonus();
            if (!secondary.isEmpty() && secChance > 0.0F) {
                for (int i = 0; i < units; i++) {
                    if (level.getRandom().nextFloat() >= Math.min(1.0F, secChance)) {
                        continue;
                    }
                    ItemStack secRemainder = insertIntoOutputs(secondary.copy());
                    if (!secRemainder.isEmpty()) {
                        ItemEntity entity = new ItemEntity(level, worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, secRemainder);
                        entity.setDefaultPickUpDelay();
                        level.addFreshEntity(entity);
                    }
                }
            }
            progress = 0;
            MachineAtmosphere.burstStampImpact(level, worldPosition);
            MoltaSoundCues.playStamperClang(level, worldPosition, SoundSource.BLOCKS, 0.55F, 0.75F);
            burstImpactParticles();
        }
    }

    /**
     * One impact draw at the strike frame, taken all at once: the adjacent
     * pool segment when piped in with superheated steam, then the internal
     * tank. Availability is simulated first (pool + tank combined); while
     * the total is short, nothing is drawn at all, so starving never
     * empties a shared pool or stalls the strike progress.
     */
    /** True when the pool segment (if piped in) plus the internal tank can pay one impact. */
    private boolean hasImpactSteam(int parallelBatch) {
        int draw = SteamPressureNetworkLogic.greatForgePressImpactDrawMb(parallelBatch);
        if (draw <= 0) {
            return true;
        }
        SteamSegment segment = adjacentPoolSegment();
        MoltaFluidStack template = segment != null ? segment.getFluidTemplate() : MoltaFluidStack.EMPTY;
        boolean segmentUsable = segment != null && !template.isEmpty() && isSteamTankFluid(template);
        int segmentAvailable = 0;
        if (segmentUsable) {
            segmentAvailable = segment.drain(template.copyWithAmount(draw),
                    MoltaFluidHandler.FluidAction.SIMULATE, draw).getAmount();
        }
        return PressStrikeLogic.canPayImpact(segmentAvailable + steamTank.getFluidAmount(), draw);
    }

    private boolean tryConsumeImpactSteam(int parallelBatch) {
        int draw = SteamPressureNetworkLogic.greatForgePressImpactDrawMb(parallelBatch);
        if (draw <= 0) {
            return true;
        }
        if (!hasImpactSteam(parallelBatch)) {
            return false;
        }
        SteamSegment segment = adjacentPoolSegment();
        MoltaFluidStack template = segment != null ? segment.getFluidTemplate() : MoltaFluidStack.EMPTY;
        boolean segmentUsable = segment != null && !template.isEmpty() && isSteamTankFluid(template);
        int segmentAvailable = 0;
        if (segmentUsable) {
            segmentAvailable = segment.drain(template.copyWithAmount(draw),
                    MoltaFluidHandler.FluidAction.SIMULATE, draw).getAmount();
        }
        int remaining = draw;
        if (segmentUsable && segmentAvailable > 0) {
            int fromSegment = Math.min(remaining, segmentAvailable);
            segment.drain(template.copyWithAmount(fromSegment),
                    MoltaFluidHandler.FluidAction.EXECUTE, draw);
            remaining -= fromSegment;
        }
        if (remaining > 0) {
            steamTank.drain(remaining, MoltaFluidHandler.FluidAction.EXECUTE);
        }
        setChanged();
        return true;
    }

    private void burstImpactParticles() {
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5,
                    14, 0.5, 0.3, 0.5, 0.08);
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5,
                    3, 0.4, 0.1, 0.4, 0.02);
            CameraShakeServer.pulse(serverLevel, Vec3.atCenterOf(worldPosition), 10.0D, 0.22F, 4);
        }
    }

    private int firstFilledSlot() {
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                return slot;
            }
        }
        return 0;
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide()) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new GreatForgePressMenu(windowId, playerInventory, GreatForgePressBlockEntity.this);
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

    public MachineAnimation<GreatForgePressBlockEntity> animation() {
        return animation;
    }

    @Override
    protected ItemStack getDisplayStack() {
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            ItemStack s = inventory.getStackInSlot(slot);
            if (!s.isEmpty()) {
                return s;
            }
        }
        return inventory.getStackInSlot(OUTPUT_SLOT);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Progress", progress);
        output.putInt("EffectiveTicks", effectiveTicks);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        progress = input.getIntOr("Progress", 0);
        effectiveTicks = input.getIntOr("EffectiveTicks", BASE_TICKS);
        if (input.getBooleanOr(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, false)) {
            animation.markDeployed();
        }
    }}
