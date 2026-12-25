package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.logic.SteamFurnaceLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.block.SteamFurnaceBlock;
import com.kuronami.molta.registry.menu.SteamFurnaceMenu;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Steam furnace: tries {@code molta:steam_smelting} first (two inputs),
 * then falls back to vanilla smelting on the primary input at 80 ticks.
 * Draws steam every tick while working.
 */
public class SteamFurnaceBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 12;
    public static final int VANILLA_FALLBACK_TICKS = 80;

    private static final int[] OUTPUT_SLOTS = {2};
    private static final int[] MODULE_SLOTS = {3, 4, 5};

    private final MachineAnimation<SteamFurnaceBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int progress;
    private int effectiveTicks = VANILLA_FALLBACK_TICKS;
    private int twoInputGraceTicks = 0;

    public SteamFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_FURNACE.get(), pos, state, 6);
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 3) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        if (slot == 1 && level != null) {
            return isSecondaryRecipeIngredient(stack);
        }
        return true;
    }

    private boolean isSecondaryRecipeIngredient(ItemStack stack) {
        if (stack.isEmpty() || level == null) {
            return false;
        }
        for (SteamSmeltingRecipe r : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.STEAM_SMELTING.get())) {
            if (r.getSecondaryCount() > 0 && r.getSecondaryIngredient().test(stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == 0 || slot == 1;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == 2;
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
        return SteamFurnaceBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamFurnaceBlock.FACING);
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
        ItemStack primary = inventory.getStackInSlot(0);
        ItemStack secondary = inventory.getStackInSlot(1);
        if (!secondary.isEmpty() && isSecondaryRecipeIngredient(secondary)) {
            twoInputGraceTicks = SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS;
        } else if (twoInputGraceTicks > 0) {
            twoInputGraceTicks--;
        }
        if (primary.isEmpty()) {
            progress = 0;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }

        // 1) Custom steam smelting (primary + secondary counts).
        Optional<SteamSmeltingRecipe> steamFound = level.getRecipeManager()
                .getRecipeFor(ModRecipeTypes.STEAM_SMELTING.get(),
                        new SteamSmeltingRecipeInput(primary, secondary), level);
        if (steamFound.isPresent()) {
            SteamSmeltingRecipe recipe = steamFound.get();
            effectiveTicks = effectiveTicksFor(recipe.getTicks());
            int batch = Math.min(availableBatches(0, recipe.getPrimaryCount()),
                    availableBatches(1, recipe.getSecondaryCount()));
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
                consumeFromSlot(0, recipe.getPrimaryCount() * batch);
                consumeFromSlot(1, recipe.getSecondaryCount() * batch);
                progress = 0;
                twoInputGraceTicks = SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS;
            }
            return;
        }

        clearRecipePressureRequirement();

        // Hold instead of leaking the primary input into vanilla smelting while a
        // matching secondary input is present or a pipe-fed two-input stack is refilling.
        boolean primaryMatchesTwoInput = false;
        boolean secondaryMatchesPair = false;
        for (SteamSmeltingRecipe r : level.getRecipeManager()
                .getAllRecipesFor(ModRecipeTypes.STEAM_SMELTING.get())) {
            if (r.getSecondaryCount() > 0 && r.getPrimaryIngredient().test(primary)) {
                primaryMatchesTwoInput = true;
                if (!secondary.isEmpty() && r.getSecondaryIngredient().test(secondary)) {
                    secondaryMatchesPair = true;
                    break;
                }
            }
        }
        if (SteamFurnaceLogic.shouldHoldForTwoInput(secondaryMatchesPair,
                twoInputGraceTicks, primaryMatchesTwoInput)) {
            progress = 0;
            setActive(false);
            return;
        }

        // 2) Vanilla smelting fallback on the primary input, at 80 ticks.
        Optional<SmeltingRecipe> vanillaFound = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(primary.copy()), level);
        if (vanillaFound.isEmpty()) {
            progress = 0;
            effectiveTicks = VANILLA_FALLBACK_TICKS;
            setActive(false);
            return;
        }
        SmeltingRecipe vanilla = vanillaFound.get();
        effectiveTicks = effectiveTicksFor(VANILLA_FALLBACK_TICKS);
        ItemStack result = vanilla.assemble(new SimpleContainer(primary.copy()), level.registryAccess());
        int batch = availableBatches(0, 1);
        if (batch <= 0 || !canFitInOutputs(scaled(result, batch))) {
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
            consumeFromSlot(0, batch);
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
                return new SteamFurnaceMenu(windowId, playerInventory, SteamFurnaceBlockEntity.this);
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

    public MachineAnimation<SteamFurnaceBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : VANILLA_FALLBACK_TICKS;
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
            for (Vec3i offset : SteamFurnaceBlock.FOOTPRINT.worldOffsets(dir)) {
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
