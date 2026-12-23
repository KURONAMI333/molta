package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.StonecuttingSelectionLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.DynamicSawingResolver;
import com.kuronami.molta.recipe.SawingRecipe;
import com.kuronami.molta.recipe.SawingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamSawBlock;
import com.kuronami.molta.registry.menu.SteamSawMenu;
import com.kuronami.molta.transfer.MoltaItemInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.state.BlockState;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

public class SteamSawBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 12;
    public static final int BASE_TICKS = 40;

    private static final int[] OUTPUT_SLOTS = {1, 2};
    private static final int[] MODULE_SLOTS = {3, 4, 5};

    private final MachineAnimation<SteamSawBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaItemInventory stonecuttingTarget = new MoltaItemInventory(1);
    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public SteamSawBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_SAW.get(), pos, state, 6);
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 3) {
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
        return slot == 1 || slot == 2;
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
        return SteamSawBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamSawBlock.FACING);
    }

    public MoltaItemInventory getStonecuttingTarget() {
        return stonecuttingTarget;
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
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        ItemStack input = inventory.getStackInSlot(0);
        if (input.isEmpty()) {
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        ItemStack primary;
        ItemStack secondary = ItemStack.EMPTY;
        float secondaryChance = 0.0F;
        int recipeTicks = BASE_TICKS;
        Optional<RecipeHolder<SawingRecipe>> sawing = level instanceof net.minecraft.server.level.ServerLevel serverLevel
                ? serverLevel.recipeAccess().getRecipeFor(ModRecipeTypes.SAWING.get(),
                        new SawingRecipeInput(input), level)
                : Optional.empty();
        SawingRecipe sawingRecipe = sawing.map(RecipeHolder::value)
                .or(() -> DynamicSawingResolver.resolve(level, input))
                .orElse(null);
        if (sawingRecipe != null) {
            primary = sawingRecipe.getOutput();
            secondary = sawingRecipe.getSecondaryOutput();
            secondaryChance = sawingRecipe.getSecondaryChance();
            recipeTicks = sawingRecipe.getTicks();
        } else {
            List<RecipeHolder<StonecutterRecipe>> candidates = new ArrayList<>();
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                SingleRecipeInput recipeInput = new SingleRecipeInput(input);
                for (RecipeHolder<?> holder : serverLevel.recipeAccess().getRecipes()) {
                    if (holder.value() instanceof StonecutterRecipe recipe && recipe.matches(recipeInput, level)) {
                        @SuppressWarnings("unchecked")
                        RecipeHolder<StonecutterRecipe> cast = (RecipeHolder<StonecutterRecipe>) holder;
                        candidates.add(cast);
                    }
                }
            }
            if (candidates.isEmpty()) {
                progress = 0;
                effectiveTicks = BASE_TICKS;
                setActive(false);
                return;
            }
            List<String> resultIds = new ArrayList<>(candidates.size());
            for (RecipeHolder<StonecutterRecipe> holder : candidates) {
                resultIds.add(resultId(holder.value().assemble(new SingleRecipeInput(input))));
            }
            ItemStack target = stonecuttingTarget.getStackInSlot(0);
            String targetId = target.isEmpty() ? "" : resultId(target);
            int selected = StonecuttingSelectionLogic.selectIndex(resultIds, targetId);
            if (selected < 0) {
                progress = 0;
                effectiveTicks = BASE_TICKS;
                setActive(false);
                return;
            }
            primary = candidates.get(selected).value().assemble(new SingleRecipeInput(input));
            if (primary.isEmpty()) {
                progress = 0;
                effectiveTicks = BASE_TICKS;
                setActive(false);
                return;
            }
        }
        effectiveTicks = effectiveTicksFor(recipeTicks);
        int batch = availableBatches(0, 1);
        if (batch <= 0 || !canFitInOutputs(scaled(primary, batch))) {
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
            ItemStack remainder = insertIntoOutputs(scaled(primary, batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, batch);
            level.playSound(null, worldPosition, com.kuronami.molta.compat.MoltaCompat.AXE_STRIP, SoundSource.BLOCKS, 0.28F, 1.10F);
            float secChance = secondaryChance + (hasByproductSieve() ? 0.20F : 0.0F);
            if (!secondary.isEmpty() && secChance > 0.0F) {
                for (int i = 0; i < batch; i++) {
                    if (level.getRandom().nextFloat() >= Math.min(1.0F, secChance)) {
                        continue;
                    }
                    ItemStack secRemainder = insertIntoOutputs(secondary);
                    if (!secRemainder.isEmpty()) {
                        ItemEntity entity = new ItemEntity(level, worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, secRemainder);
                        entity.setDefaultPickUpDelay();
                        level.addFreshEntity(entity);
                    }
                }
            }
            progress = 0;
        }
    }

    private static String resultId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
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
                return new SteamSawMenu(windowId, playerInventory, SteamSawBlockEntity.this);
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

    public MachineAnimation<SteamSawBlockEntity> animation() {
        return animation;
    }

    @Override
    protected ItemStack getDisplayStack() {
        ItemStack in = inventory.getStackInSlot(0);
        return in.isEmpty() ? inventory.getStackInSlot(1) : in;
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        ItemStack target = stonecuttingTarget.getStackInSlot(0);
        if (!target.isEmpty()) {
            tag.store("StonecuttingTarget", ItemStack.CODEC, target);
        }
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        progress = tag.getIntOr("Progress", 0);
        effectiveTicks = tag.getIntOr("EffectiveTicks", BASE_TICKS);
        tag.read("StonecuttingTarget", ItemStack.CODEC).ifPresent(stack -> stonecuttingTarget.setStackInSlot(0, stack));
        if (tag.getBooleanOr("Deployed", false)) {
            animation.markDeployed();
        }
    }
}
