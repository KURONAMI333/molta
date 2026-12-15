package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.SubterraneanBoreLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.menu.SubterraneanBoreMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;

/**
 * Subterranean bore: draws 60 mB/t of superheated steam over 60 ticks per
 * extraction from fixed underground reserves at this position. Each cycle
 * yields one deterministic raw material into the output slots; at zero
 * reserves the bore stops.
 *
 * <p>Inventory: slots 0-8 outputs, slots 9-11 upgrade modules.
 */
public class SubterraneanBoreBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 60;
    public static final int BASE_TICKS = 60;

    private static final int[] OUTPUT_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] MODULE_SLOTS = {9, 10, 11};

    private final MachineAnimation<SubterraneanBoreBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    private long seed;
    private int totalReserves;
    private long extracted;
    private boolean initialized;

    public SubterraneanBoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUBTERRANEAN_BORE.get(), pos, state, 12);
    }

    @Override
    protected boolean isSteamTankFluid(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 9) {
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
        return false;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot >= 0 && slot <= 8;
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
        return SubterraneanBoreBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SubterraneanBoreBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public long getExtracted() {
        return extracted;
    }

    public int getTotalReserves() {
        return totalReserves;
    }

    public int getRemainingPct() {
        ensureInitialized();
        if (MoltaConfig.subterraneanBoreInfinite()) {
            return 100;
        }
        return SubterraneanBoreLogic.remainingPct(totalReserves, extracted);
    }

    public boolean isDepleted() {
        ensureInitialized();
        if (MoltaConfig.subterraneanBoreInfinite()) {
            return false;
        }
        return SubterraneanBoreLogic.isDepleted(totalReserves, extracted);
    }

    @Override
    protected int progressValue() {
        return progress;
    }

    @Override
    protected int effectiveTicksValue() {
        return effectiveTicks;
    }

    private void ensureInitialized() {
        if (initialized || level == null) {
            return;
        }
        seed = level instanceof net.minecraft.server.level.ServerLevel serverLevel
                ? serverLevel.getSeed() : 0L;
        seed ^= (long) worldPosition.getX() * 0x9E3779B97F4A7C15L;
        seed ^= (long) worldPosition.getZ() * 0xC2B2AE3D27D4EB4FL;
        seed ^= (long) worldPosition.getY() * 0x165667B19E3779F9L;
        totalReserves = SubterraneanBoreLogic.initialReserves(seed,
                MoltaConfig.subterraneanBoreMinYield(), MoltaConfig.subterraneanBoreMaxYield());
        extracted = 0L;
        initialized = true;
        setChanged();
    }

    @Nullable
    private Item nextOutputItem() {
        ensureInitialized();
        String id = SubterraneanBoreLogic.outputForOp(seed, extracted);
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        ensureInitialized();
        if (isDepleted()) {
            progress = 0;
            setActive(false);
            return;
        }
        Item outputItem = nextOutputItem();
        if (outputItem == null) {
            setActive(false);
            return;
        }
        ItemStack output = new ItemStack(outputItem, 1);
        if (progress == 0) {
            effectiveTicks = effectiveTicksFor(BASE_TICKS);
        }
        if (!canFitInOutputs(output)) {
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
            ItemStack remainder = insertIntoOutputs(output);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            extracted++;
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
                return new SubterraneanBoreMenu(windowId, playerInventory, SubterraneanBoreBlockEntity.this);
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

    public MachineAnimation<SubterraneanBoreBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putBoolean("Initialized", initialized);
        tag.putLong("Seed", seed);
        tag.putInt("TotalReserves", totalReserves);
        tag.putLong("Extracted", extracted);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        initialized = tag.getBoolean("Initialized");
        seed = tag.getLong("Seed");
        totalReserves = tag.getInt("TotalReserves");
        extracted = tag.getLong("Extracted");
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }
}
