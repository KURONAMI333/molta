package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineAtmosphere;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.RollingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamRollerBlock;
import com.kuronami.molta.registry.menu.SteamRollerMenu;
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
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Steam roller: presses {@code inputCount} ingots into plates (or plates into
 * gears) over the recipe time, drawing 8 mB/t of steam while working.
 */
public class SteamRollerBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 8;
    public static final int BASE_TICKS = 60;

    private static final int[] OUTPUT_SLOTS = {1, 2};
    private static final int[] MODULE_SLOTS = {3, 4, 5};

    private final MachineAnimation<SteamRollerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    @Nullable
    private RollingRecipe currentRecipe;

    public SteamRollerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_ROLLER.get(), pos, state, 6);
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
        return SteamRollerBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamRollerBlock.FACING);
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
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }
        Optional<RollingRecipe> found = level.getRecipeManager()
                .getRecipeFor(ModRecipeTypes.ROLLING.get(), new RollingRecipeInput(input), level);
        if (found.isEmpty()) {
            currentRecipe = null;
            progress = 0;
            effectiveTicks = BASE_TICKS;
            clearRecipePressureRequirement();
            setActive(false);
            return;
        }
        RollingRecipe holder = found.get();
        RollingRecipe recipe = holder;
        currentRecipe = holder;
        effectiveTicks = effectiveTicksFor(recipe.getTicks());

        int batch = availableBatches(0, recipe.getInputCount());
        if (batch <= 0 || !canFitInOutputs(scaled(recipe.getResult(), batch))) {
            setActive(false);
            return;
        }
        if (!passesRecipePressure(recipe.minBar(), recipe.maxBar())) {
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
            ItemStack remainder = insertIntoOutputs(scaled(recipe.getResult(), batch));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, recipe.getInputCount() * batch);
            consumeImpactSteamPulse(160);
            MoltaSoundCues.playRollerPressThud(level, worldPosition, SoundSource.BLOCKS, 0.32F, 1.0F);
            MachineAtmosphere.burstHammerSpark(level, worldPosition);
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
                return new SteamRollerMenu(windowId, playerInventory, SteamRollerBlockEntity.this);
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

    public MachineAnimation<SteamRollerBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
    }

    @Override
    protected ItemStack getDisplayStack() {
        ItemStack in = inventory.getStackInSlot(0);
        return in.isEmpty() ? inventory.getStackInSlot(1) : in;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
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
            for (Vec3i offset : SteamRollerBlock.FOOTPRINT.worldOffsets(dir)) {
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
