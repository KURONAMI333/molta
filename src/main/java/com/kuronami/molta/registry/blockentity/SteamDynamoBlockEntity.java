package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamDynamoBlock;
import com.kuronami.molta.registry.menu.SteamDynamoMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * Steam dynamo: burns Molta steam or superheated steam (matched by fluid
 * id, never by tag) into FE. Steam converts at 1 FE/mB (max 240 FE/t),
 * superheated steam at 2 FE/mB (max 480 FE/t), at most 240 mB/t. Stored
 * energy (64000 FE) is pushed to adjacent energy handlers every tick.
 *
 * <p>Inventory: slots 0-2 upgrade modules only.
 */
public class SteamDynamoBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int ENERGY_CAPACITY_FE = 64000;
    public static final int MAX_MB_PER_TICK = 240;
    public static final int FE_PER_MB_STEAM = MoltaConfig.DEFAULT_FE_PER_MB_STEAM;
    public static final int FE_PER_MB_SUPERHEATED = MoltaConfig.DEFAULT_FE_PER_MB_SUPERHEATED;

    private static final int[] NO_SLOTS = {};
    private static final int[] MODULE_SLOTS = {0, 1, 2};

    private final MachineAnimation<SteamDynamoBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::getBellowsCount);

    private final EnergyStorage energy = new EnergyStorage(ENERGY_CAPACITY_FE);
    private final Map<Direction, BlockCapabilityCache<IEnergyStorage, Direction>> energyCaches = new HashMap<>();

    public SteamDynamoBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_DYNAMO.get(), pos, state, 3);
    }

    /** Direct fluid-id match only; the {@code #c:steam} tag is never consulted. */
    @Override
    protected boolean isSteamTankFluid(FluidStack stack) {
        return !stack.isEmpty()
                && (stack.getFluid() == ModFluids.STEAM.get()
                        || stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        return stack.is(ModItems.MACHINE_UPGRADE_MODULES) && !isParallelChamber(stack);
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
        return false;
    }

    @Override
    protected int[] outputSlots() {
        return NO_SLOTS;
    }

    @Override
    protected int[] moduleSlots() {
        return MODULE_SLOTS;
    }

    @Override
    public int baseSteamPerTick() {
        return 0;
    }

    @Override
    protected MachineFootprint footprint() {
        return SteamDynamoBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamDynamoBlock.FACING);
    }

    @Override
    public boolean isWasteHeatSource() {
        return false;
    }

    @Override
    public int consumingSteamPerTick() {
        return 0;
    }

    /** Comparator signal from the stored-energy fill ratio (no precision regulator needed). */
    @Override
    public int comparatorOutput() {
        if (ENERGY_CAPACITY_FE <= 0) {
            return 0;
        }
        double ratio = energy.getEnergyStored() / (double) ENERGY_CAPACITY_FE;
        return Math.max(0, Math.min(15, (int) Math.round(ratio * 15.0)));
    }

    public EnergyStorage getEnergy() {
        return energy;
    }

    public int getEnergyAmount() {
        return energy.getEnergyStored();
    }

    public int getEnergyCapacity() {
        return ENERGY_CAPACITY_FE;
    }

    @Override
    protected void processTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            setActive(false);
            return;
        }
        boolean converted = convertSteam();
        pushEnergy(serverLevel);
        setActive(converted);
        if (converted) {
            setChanged();
        }
    }

    private boolean convertSteam() {
        FluidStack fluid = steamTank.getFluidInTank(0);
        if (fluid.isEmpty()) {
            return false;
        }
        int rate;
        if (fluid.getFluid() == ModFluids.SUPERHEATED_STEAM.get()) {
            rate = MoltaConfig.steamDynamoFePerMbSuperheated();
        } else if (fluid.getFluid() == ModFluids.STEAM.get()) {
            rate = MoltaConfig.steamDynamoFePerMbSteam();
        } else {
            return false;
        }
        int spaceFe = ENERGY_CAPACITY_FE - energy.getEnergyStored();
        if (spaceFe <= 0) {
            return false;
        }
        int mb = Math.min(MAX_MB_PER_TICK, Math.min(fluid.getAmount(), spaceFe / rate));
        if (mb <= 0) {
            return false;
        }
        int wantedFe = mb * rate;
        int acceptedFe = energy.receiveEnergy(wantedFe, true);
        int actualMb = acceptedFe / rate;
        if (actualMb <= 0) {
            return false;
        }
        steamTank.drain(actualMb, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        energy.receiveEnergy(actualMb * rate, false);
        return true;
    }

    private void pushEnergy(ServerLevel serverLevel) {
        if (energy.getEnergyStored() <= 0) {
            return;
        }
        for (Direction dir : Direction.values()) {
            if (energy.getEnergyStored() <= 0) {
                return;
            }
            BlockCapabilityCache<IEnergyStorage, Direction> cache = energyCaches.computeIfAbsent(dir,
                    k -> BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, serverLevel,
                            worldPosition.relative(dir), dir.getOpposite()));
            IEnergyStorage dest = cache.getCapability();
            if (dest == null || dest == energy || !dest.canReceive()) {
                continue;
            }
            int accepted = dest.receiveEnergy(energy.getEnergyStored(), true);
            if (accepted <= 0) {
                continue;
            }
            int extracted = energy.extractEnergy(accepted, false);
            if (extracted <= 0) {
                continue;
            }
            int actuallyReceived = dest.receiveEnergy(extracted, false);
            if (actuallyReceived < extracted) {
                energy.receiveEnergy(extracted - actuallyReceived, false);
            }
            if (actuallyReceived > 0) {
                setChanged();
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
                return new SteamDynamoMenu(windowId, playerInventory, SteamDynamoBlockEntity.this);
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

    public MachineAnimation<SteamDynamoBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        int target = Math.max(0, Math.min(ENERGY_CAPACITY_FE, tag.getInt("Energy")));
        int stored = energy.getEnergyStored();
        if (target > stored) {
            energy.receiveEnergy(target - stored, false);
        } else if (target < stored) {
            energy.extractEnergy(stored - target, false);
        }
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }
}
