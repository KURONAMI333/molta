package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamAssemblerBlock;
import com.kuronami.molta.registry.menu.SteamAssemblerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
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
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SteamAssemblerBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 20;
    public static final int BASE_TICKS = 100;

    private static final int[] OUTPUT_SLOTS = {9};
    private static final int[] MODULE_SLOTS = {10, 11, 12};

    private final MachineAnimation<SteamAssemblerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::getBellowsCount);

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    @Nullable
    private RecipeHolder<CraftingRecipe> currentRecipe;

    public SteamAssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_ASSEMBLER.get(), pos, state, 13);
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 10) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        return true;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot >= 0 && slot < 9;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == 9;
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
        return SteamAssemblerBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamAssemblerBlock.FACING);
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
        List<ItemStack> grid = new ArrayList<>(9);
        boolean any = false;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            grid.add(stack);
            if (!stack.isEmpty()) {
                any = true;
            }
        }
        if (!any) {
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> found = level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, level);
        if (found.isEmpty()) {
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        RecipeHolder<CraftingRecipe> holder = found.get();
        currentRecipe = holder;
        effectiveTicks = effectiveTicksFor(BASE_TICKS);
        ItemStack result = holder.value().assemble(input, level.registryAccess());
        int batch = batchSize();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                batch = Math.min(batch, stack.getCount());
            }
        }
        if (result.isEmpty() || batch <= 0 || !canFitInOutputs(scaled(result, batch))) {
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
            ItemStack remainder = insertIntoOutputs(scaled(result, batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            level.playSound(null, worldPosition, ModSounds.ROLLER_PRESS_THUD.get(), SoundSource.BLOCKS, 0.45F, 1.15F);
            for (int i = 0; i < 9; i++) {
                ItemStack slotStack = inventory.getStackInSlot(i);
                if (slotStack.isEmpty()) {
                    continue;
                }
                ItemStack single = slotStack.copyWithCount(1);
                ItemStack craftingRemainder = single.getItem().getCraftingRemainingItem(single);
                consumeFromSlot(i, batch);
                if (!craftingRemainder.isEmpty()) {
                    ItemStack left = insertIntoOutputs(scaled(craftingRemainder, batch));
                    if (!left.isEmpty()) {
                        ItemEntity entity = new ItemEntity(level, worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, left);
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
                return new SteamAssemblerMenu(windowId, playerInventory, SteamAssemblerBlockEntity.this);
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

    public MachineAnimation<SteamAssemblerBlockEntity> animation() {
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
