package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.CrushingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamCrusherBlock;
import com.kuronami.molta.registry.menu.SteamCrusherMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.crafting.RecipeHolder;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Steam crusher: consumes one input item into the primary output (plus a
 * chance-based secondary output) over the recipe time, drawing steam every
 * tick. Bellows speed the work and raise per-tick steam draw proportionally;
 * a steam saver valve cuts draw to 0.80x.
 */
public class SteamCrusherBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 16;
    public static final int BASE_TICKS = 100;

    private static final int[] OUTPUT_SLOTS = {1, 2};
    private static final int[] MODULE_SLOTS = {3, 4, 5};

    private final MachineAnimation<SteamCrusherBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    @Nullable
    private RecipeHolder<CrushingRecipe> currentRecipe;

    public SteamCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_CRUSHER.get(), pos, state, 6);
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
        return SteamCrusherBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamCrusherBlock.FACING);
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
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        Optional<RecipeHolder<CrushingRecipe>> found = level.getRecipeManager()
                .getRecipeFor(ModRecipeTypes.CRUSHING.get(), new CrushingRecipeInput(input), level);
        if (found.isEmpty()) {
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        RecipeHolder<CrushingRecipe> holder = found.get();
        CrushingRecipe recipe = holder.value();
        currentRecipe = holder;
        effectiveTicks = effectiveTicksFor(recipe.getTicks());

        // Do not start (or finish) unless the primary output fits.
        int batch = availableBatches(0, 1);
        if (batch <= 0 || !canFitInOutputs(scaled(recipe.getPrimaryOutput(), batch))) {
            setActive(false);
            return;
        }
        int perTick = steamPerTickFor(BASE_STEAM_PER_TICK);
        if (!consumeSteam(perTick)) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            ItemStack remainder = insertIntoOutputs(scaled(recipe.getPrimaryOutput(), batch));
            if (!remainder.isEmpty()) {
                // Outputs filled up mid-work; hold at the finish line.
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, batch);
            level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 0.50F, 0.85F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), worldPosition.getX() + 0.5,
                        worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5, 3, 0.25, 0.1, 0.25, 0.05);
            }
            ItemStack secondary = recipe.getSecondaryOutput();
            float secChance = recipe.getSecondaryChance() + (hasByproductSieve() ? 0.20F : 0.0F);
            if (!secondary.isEmpty() && secChance > 0.0F) {
                for (int i = 0; i < batch; i++) {
                    if (level.random.nextFloat() >= Math.min(1.0F, secChance)) {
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
                return new SteamCrusherMenu(windowId, playerInventory, SteamCrusherBlockEntity.this);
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

    public MachineAnimation<SteamCrusherBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }
}
