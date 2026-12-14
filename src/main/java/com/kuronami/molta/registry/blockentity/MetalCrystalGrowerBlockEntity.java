package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MetalCrystalGrowerBlock;
import com.kuronami.molta.registry.menu.MetalCrystalGrowerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Metal crystal grower: a whitelisted ingot sample (never consumed) plus
 * catalyst oil and the matching molten metal grow 7 nuggets at 40 mB/t of
 * superheated steam over 200 ticks. Inventory: slot 0 sample, slot 1
 * output, slots 2-4 upgrade modules. Parallel chambers are not accepted.
 */
public class MetalCrystalGrowerBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 40;
    public static final int BASE_TICKS = 200;
    public static final int TANK_CAPACITY_MB = 4000;
    public static final int CATALYST_PER_CYCLE_MB = 100;
    public static final int MOLTEN_PER_CYCLE_MB = 72;
    public static final int NUGGETS_PER_CYCLE = 7;

    private static final int[] OUTPUT_SLOTS = {1};
    private static final int[] MODULE_SLOTS = {2, 3, 4};

    /** Sample item path -> (metal id, nugget item). */
    private static final Map<String, String> SAMPLE_METAL = Map.of(
            "iron_ingot", "iron",
            "copper_ingot", "copper",
            "gold_ingot", "gold",
            "tin_ingot", "tin",
            "lead_ingot", "lead");

    private final MachineAnimation<MetalCrystalGrowerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::getBellowsCount);

    private final FluidTank catalystOilTank = new FluidTank(TANK_CAPACITY_MB,
            stack -> !stack.isEmpty() && stack.getFluid() == ModFluids.CATALYST_OIL.get());
    private final FluidTank moltenMetalTank = new FluidTank(TANK_CAPACITY_MB,
            stack -> !stack.isEmpty() && moltenMetalOf(stack.getFluid() != null
                    ? BuiltInRegistries.FLUID.getKey(stack.getFluid()) : null) != null);
    private final IFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public MetalCrystalGrowerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.METAL_CRYSTAL_GROWER.get(), pos, state, 5);
    }

    @Nullable
    private static Item nuggetForMetal(String metal) {
        Item item = switch (metal) {
            case "iron" -> Items.IRON_NUGGET;
            case "copper" -> ModItems.COPPER_NUGGET.get();
            case "gold" -> Items.GOLD_NUGGET;
            case "tin" -> ModItems.TIN_NUGGET.get();
            case "lead" -> ModItems.LEAD_NUGGET.get();
            default -> null;
        };
        return item;
    }

    @Nullable
    private static String moltenMetalOf(@Nullable net.minecraft.resources.ResourceLocation fluidId) {
        if (fluidId == null || !Molta.MODID.equals(fluidId.getNamespace())) {
            return null;
        }
        String path = fluidId.getPath();
        if (!path.startsWith("molten_")) {
            return null;
        }
        String metal = path.substring("molten_".length());
        return SAMPLE_METAL.containsValue(metal) ? metal : null;
    }

    @Override
    protected boolean isSteamTankFluid(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot == 0) {
            var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return key != null && SAMPLE_METAL.containsKey(key.getPath())
                    && stack.is(ModItems.CRYSTAL_GROWER_METALS);
        }
        if (slot == 1) {
            return true;
        }
        if (stack.isEmpty()) {
            return false;
        }
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key != null && "parallel_chamber".equals(key.getPath())) {
            return false;
        }
        return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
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
    public boolean allowsParallelChamber() {
        return false;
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
        return MetalCrystalGrowerBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(MetalCrystalGrowerBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public FluidTank getCatalystOilTank() {
        return catalystOilTank;
    }

    public int getCatalystOilAmount() {
        return catalystOilTank.getFluidAmount();
    }

    public FluidTank getMoltenMetalTank() {
        return moltenMetalTank;
    }

    public int getMoltenMetalAmount() {
        return moltenMetalTank.getFluidAmount();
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
    public IFluidHandler externalFluidHandler() {
        return combinedFluidHandler;
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        ItemStack sample = inventory.getStackInSlot(0);
        String metal = null;
        Item nugget = null;
        if (!sample.isEmpty() && sample.is(ModItems.CRYSTAL_GROWER_METALS)) {
            var key = BuiltInRegistries.ITEM.getKey(sample.getItem());
            if (key != null) {
                metal = SAMPLE_METAL.get(key.getPath());
            }
            if (metal != null) {
                nugget = nuggetForMetal(metal);
            }
        }
        if (metal == null || nugget == null) {
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        FluidStack molten = moltenMetalTank.getFluidInTank(0);
        boolean moltenOk = !molten.isEmpty()
                && molten.getFluid() == ModFluids.sourceFor(metal).get()
                && molten.getAmount() >= MOLTEN_PER_CYCLE_MB;
        effectiveTicks = effectiveTicksFor(BASE_TICKS);
        if (!moltenOk || catalystOilTank.getFluidAmount() < CATALYST_PER_CYCLE_MB) {
            setActive(false);
            return;
        }
        if (!canFitInOutputs(new ItemStack(nugget, NUGGETS_PER_CYCLE))) {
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
            ItemStack remainder = insertIntoOutputs(new ItemStack(nugget, NUGGETS_PER_CYCLE));
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            drainTank(catalystOilTank, CATALYST_PER_CYCLE_MB);
            drainTank(moltenMetalTank, MOLTEN_PER_CYCLE_MB);
            progress = 0;
            setChanged();
        }
    }

    private void drainTank(FluidTank tank, int amount) {
        if (amount > 0 && !tank.getFluidInTank(0).isEmpty()) {
            tank.drain(new FluidStack(tank.getFluidInTank(0).getFluid(), amount),
                    IFluidHandler.FluidAction.EXECUTE);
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
                return new MetalCrystalGrowerMenu(windowId, playerInventory, MetalCrystalGrowerBlockEntity.this);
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

    public MachineAnimation<MetalCrystalGrowerBlockEntity> animation() {
        return animation;
    }

    private static final int FLUID_SYNC_STEP_MB = 125;

    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        FluidStack current = moltenMetalTank.getFluidInTank(0);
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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.put("CatalystOilTank", catalystOilTank.writeToNBT(provider, new CompoundTag()));
        tag.put("MoltenMetalTank", moltenMetalTank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("CatalystOilTank")) {
            catalystOilTank.readFromNBT(provider, tag.getCompound("CatalystOilTank"));
        }
        if (tag.contains("MoltenMetalTank")) {
            moltenMetalTank.readFromNBT(provider, tag.getCompound("MoltenMetalTank"));
        }
        FluidStack loadedMolten = moltenMetalTank.getFluidInTank(0);
        lastSyncedFluid = loadedMolten.isEmpty() ? null : loadedMolten.getFluid();
        lastSyncedAmount = loadedMolten.getAmount();
        initSyncedDisplay(inventory.getSlots() > 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY);
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: superheated steam. Tank 1: catalyst oil. Tank 2: matching molten metal. Fill-only. */
    private final class CombinedFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 3;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> catalystOilTank.getFluidInTank(0);
                case 2 -> moltenMetalTank.getFluidInTank(0);
                default -> FluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? STEAM_CAPACITY_MB : TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return switch (tank) {
                case 0 -> isSteamTankFluid(stack);
                case 1 -> !stack.isEmpty() && stack.getFluid() == ModFluids.CATALYST_OIL.get();
                case 2 -> !stack.isEmpty() && moltenMetalTank.isFluidValid(0, stack);
                default -> false;
            };
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            if (isSteamTankFluid(resource)) {
                return steamTank.fill(resource, action);
            }
            if (resource.getFluid() == ModFluids.CATALYST_OIL.get()) {
                return catalystOilTank.fill(resource, action);
            }
            if (moltenMetalTank.isFluidValid(0, resource)) {
                return moltenMetalTank.fill(resource, action);
            }
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
