package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CoolingJacketBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import com.kuronami.molta.registry.blockentity.MachinePartBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SidePortBlockEntity;
import com.kuronami.molta.registry.blockentity.SlagDrainBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPlacerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;
import com.kuronami.molta.transfer.MoltaItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Forge 1.20.1 capability attachment for Molta block entities, fluid items,
 * and entities. Multi-cell {@code MachinePartBlock} proxies are resolved on
 * lookup in {@link ForgeMoltaTransfer} (Forge 1.20.1 attaches capabilities
 * only to {@link BlockEntity} instances).
 */
@Mod.EventBusSubscriber(modid = Molta.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeModCapabilities {

    private static final ResourceLocation CAP_ID = new ResourceLocation(Molta.MODID, "capabilities");

    private ForgeModCapabilities() {
    }

    @Nullable
    private static IFluidHandler adaptFluid(@Nullable MoltaFluidHandler handler) {
        return handler == null ? null : new ForgeFluidHandlerAdapter(handler);
    }

    @Nullable
    private static IItemHandler adaptItem(@Nullable MoltaItemHandler handler) {
        return handler == null ? null : new ForgeItemHandlerAdapter(handler);
    }

    @Nullable
    private static IFluidHandlerItem adaptFluidItem(@Nullable MoltaFluidHandlerItem handler) {
        return handler == null ? null : new ForgeFluidHandlerItemAdapter(handler);
    }

    @SubscribeEvent
    public static void onAttachBlockEntity(AttachCapabilitiesEvent<BlockEntity> event) {
        BlockEntity be = event.getObject();
        Function<@Nullable Direction, @Nullable MoltaFluidHandler> fluidLookup = null;
        Function<@Nullable Direction, @Nullable MoltaItemHandler> itemLookup = null;

        if (be instanceof MachinePartBlockEntity part) {
            fluidLookup = side -> machinePartFluidLookup(part);
            itemLookup = side -> machinePartItemLookup(part);
        } else if (be instanceof WaterIntakeBlockEntity water) {
            fluidLookup = side -> water.externalHandler();
        } else if (be instanceof FluidPipeBlockEntity pipe) {
            fluidLookup = pipe::handler;
        } else if (be instanceof CopperValveBlockEntity valve) {
            fluidLookup = valve::handler;
        } else if (be instanceof PressureRegulatorBlockEntity reg) {
            fluidLookup = reg::handler;
        } else if (be instanceof PressureDrumBlockEntity drum) {
            fluidLookup = drum::handler;
        } else if (be instanceof CastIronTankBlockEntity tank) {
            fluidLookup = side -> tank.getFluidHandler();
        } else if (be instanceof MoltenTroughBlockEntity trough) {
            fluidLookup = trough::externalHandler;
        } else if (be instanceof MoltenSpoutBlockEntity spout) {
            fluidLookup = spout::externalHandler;
        } else if (be instanceof SidePortBlockEntity port) {
            fluidLookup = port::fluidHandler;
            itemLookup = port::itemHandler;
        } else if (be instanceof ItemFilterBlockEntity itemFilter) {
            itemLookup = itemFilter::handler;
        } else if (be instanceof FluidFilterBlockEntity fluidFilter) {
            fluidLookup = fluidFilter::handler;
        } else if (be instanceof HighPressureBoilerVentBlockEntity vent) {
            fluidLookup = side -> vent.ventHandler();
        } else if (be instanceof MetalCrateBlockEntity crate) {
            itemLookup = side -> crate.externalItemHandler();
        } else if (be instanceof SteamBreakerBlockEntity breaker) {
            fluidLookup = side -> breaker.externalFluidHandler();
            itemLookup = side -> breaker.externalItemHandler();
        } else if (be instanceof SteamPlacerBlockEntity placer) {
            fluidLookup = side -> placer.externalFluidHandler();
            itemLookup = side -> placer.externalItemHandler();
        } else if (be instanceof SlagDrainBlockEntity slagDrain) {
            fluidLookup = side -> slagDrain.externalFluidHandler();
            itemLookup = side -> slagDrain.externalItemHandler();
        } else if (be instanceof CoolingJacketBlockEntity jacket) {
            fluidLookup = side -> jacket.externalFluidHandler();
        } else if (be instanceof CopperPipeNozzleBlockEntity nozzle) {
            fluidLookup = side -> nozzle.externalFluidHandler();
        } else if (be instanceof SteamBoilerBlockEntity boiler) {
            fluidLookup = side -> boiler.externalHandler();
            itemLookup = side -> boiler.externalItemHandler();
        } else if (be instanceof MagmaCoreBlockEntity magmaCore) {
            // Magma Core exposes fluid only (never item capability).
            fluidLookup = side -> magmaCore.externalFluidHandler();
        } else if (be instanceof IMoltaMachine machine) {
            fluidLookup = side -> machine.externalFluidHandler();
            itemLookup = side -> machine.externalItemHandler();
        } else {
            return;
        }

        BlockEntityCapProvider provider = new BlockEntityCapProvider(fluidLookup, itemLookup);
        event.addCapability(CAP_ID, provider);
        event.addListener(provider::invalidate);
    }

    /**
     * Resolves the controller machine of a {@code MachinePartBlock} proxy
     * cell on every lookup, so part <-> master cell moves are reflected.
     */
    private static @Nullable IMoltaMachine machinePartController(MachinePartBlockEntity part) {
        BlockPos masterPos = MachineFootprint.masterPos(part.getBlockPos(), part.getBlockState());
        var level = part.getLevel();
        if (level == null || !level.isLoaded(masterPos)) {
            return null;
        }
        return level.getBlockEntity(masterPos) instanceof IMoltaMachine m ? m : null;
    }

    private static @Nullable MoltaFluidHandler machinePartFluidLookup(MachinePartBlockEntity part) {
        IMoltaMachine machine = machinePartController(part);
        return machine == null ? null : machine.externalFluidHandler();
    }

    private static @Nullable MoltaItemHandler machinePartItemLookup(MachinePartBlockEntity part) {
        IMoltaMachine machine = machinePartController(part);
        return machine == null ? null : machine.externalItemHandler();
    }

    @SubscribeEvent
    public static void onAttachItemStack(AttachCapabilitiesEvent<ItemStack> event) {
        ItemStack stack = event.getObject();
        if (stack.is(ModItems.STEAM_BUCKET.get())) {
            FluidItemCapProvider provider = new FluidItemCapProvider(
                    () -> adaptFluidItem(new SteamBucketHandler(stack)));
            event.addCapability(CAP_ID, provider);
            event.addListener(provider::invalidate);
        } else if (stack.is(ModItems.SUPERHEATED_STEAM_BUCKET.get())) {
            FluidItemCapProvider provider = new FluidItemCapProvider(
                    () -> adaptFluidItem(new SteamBucketHandler(stack, ModFluids.SUPERHEATED_STEAM,
                            ModItems.SUPERHEATED_STEAM_BUCKET.get())));
            event.addCapability(CAP_ID, provider);
            event.addListener(provider::invalidate);
        }
    }

    @SubscribeEvent
    public static void onAttachEntity(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof SteamBuggyEntity buggy) {
            // Tank module exists only while attached, so evaluate dynamically.
            DynamicFluidCapProvider provider = new DynamicFluidCapProvider(buggy::getTankFluidHandler);
            event.addCapability(CAP_ID, provider);
            event.addListener(provider::invalidate);
        }
    }

    private static final class BlockEntityCapProvider implements ICapabilityProvider {
        @Nullable
        private final Function<@Nullable Direction, @Nullable MoltaFluidHandler> fluidLookup;
        @Nullable
        private final Function<@Nullable Direction, @Nullable MoltaItemHandler> itemLookup;
        private final Map<@Nullable Direction, LazyOptional<IFluidHandler>> fluidCache = new HashMap<>();
        private final Map<@Nullable Direction, MoltaFluidHandler> fluidDelegates = new HashMap<>();
        private final Map<@Nullable Direction, LazyOptional<IItemHandler>> itemCache = new HashMap<>();
        private final Map<@Nullable Direction, MoltaItemHandler> itemDelegates = new HashMap<>();
        private boolean invalidated;

        BlockEntityCapProvider(
                @Nullable Function<@Nullable Direction, @Nullable MoltaFluidHandler> fluidLookup,
                @Nullable Function<@Nullable Direction, @Nullable MoltaItemHandler> itemLookup) {
            this.fluidLookup = fluidLookup;
            this.itemLookup = itemLookup;
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            if (invalidated) {
                return LazyOptional.empty();
            }
            if (cap == ForgeCapabilities.FLUID_HANDLER && fluidLookup != null) {
                MoltaFluidHandler current = fluidLookup.apply(side);
                if (current == null) {
                    LazyOptional<IFluidHandler> cached = fluidCache.remove(side);
                    if (cached != null) {
                        cached.invalidate();
                    }
                    fluidDelegates.remove(side);
                    return LazyOptional.empty();
                }
                LazyOptional<IFluidHandler> cached = fluidCache.get(side);
                if (cached != null && cached.isPresent() && fluidDelegates.get(side) == current) {
                    return cached.cast();
                }
                if (cached != null) {
                    cached.invalidate();
                }
                LazyOptional<IFluidHandler> newCached = LazyOptional.of(() -> adaptFluid(current));
                fluidCache.put(side, newCached);
                fluidDelegates.put(side, current);
                return newCached.cast();
            }
            if (cap == ForgeCapabilities.ITEM_HANDLER && itemLookup != null) {
                MoltaItemHandler current = itemLookup.apply(side);
                if (current == null) {
                    LazyOptional<IItemHandler> cached = itemCache.remove(side);
                    if (cached != null) {
                        cached.invalidate();
                    }
                    itemDelegates.remove(side);
                    return LazyOptional.empty();
                }
                LazyOptional<IItemHandler> cached = itemCache.get(side);
                if (cached != null && cached.isPresent() && itemDelegates.get(side) == current) {
                    return cached.cast();
                }
                if (cached != null) {
                    cached.invalidate();
                }
                LazyOptional<IItemHandler> newCached = LazyOptional.of(() -> adaptItem(current));
                itemCache.put(side, newCached);
                itemDelegates.put(side, current);
                return newCached.cast();
            }
            return LazyOptional.empty();
        }

        void invalidate() {
            invalidated = true;
            fluidCache.values().forEach(LazyOptional::invalidate);
            fluidCache.clear();
            fluidDelegates.clear();
            itemCache.values().forEach(LazyOptional::invalidate);
            itemCache.clear();
            itemDelegates.clear();
        }
    }

    private static final class FluidItemCapProvider implements ICapabilityProvider {
        private final LazyOptional<IFluidHandlerItem> optional;

        FluidItemCapProvider(java.util.function.Supplier<@Nullable IFluidHandlerItem> supplier) {
            IFluidHandlerItem handler = supplier.get();
            this.optional = handler == null ? LazyOptional.empty() : LazyOptional.of(() -> handler);
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            if (cap == ForgeCapabilities.FLUID_HANDLER_ITEM) {
                return optional.cast();
            }
            return LazyOptional.empty();
        }

        void invalidate() {
            optional.invalidate();
        }
    }

    private static final class DynamicFluidCapProvider implements ICapabilityProvider {
        private final java.util.function.Supplier<@Nullable MoltaFluidHandler> supplier;
        private final List<LazyOptional<IFluidHandler>> issued = new ArrayList<>();
        @Nullable
        private MoltaFluidHandler lastDelegate;
        @Nullable
        private LazyOptional<IFluidHandler> lastOptional;
        private boolean invalidated;

        DynamicFluidCapProvider(java.util.function.Supplier<@Nullable MoltaFluidHandler> supplier) {
            this.supplier = supplier;
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            if (invalidated || cap != ForgeCapabilities.FLUID_HANDLER) {
                return LazyOptional.empty();
            }
            MoltaFluidHandler current = supplier.get();
            if (current == null) {
                if (lastOptional != null) {
                    lastOptional.invalidate();
                    lastOptional = null;
                    lastDelegate = null;
                }
                return LazyOptional.empty();
            }
            if (current != lastDelegate || lastOptional == null || !lastOptional.isPresent()) {
                if (lastOptional != null) {
                    lastOptional.invalidate();
                }
                IFluidHandler adapted = adaptFluid(current);
                lastDelegate = current;
                lastOptional = LazyOptional.of(() -> adapted);
                issued.add(lastOptional);
            }
            return lastOptional.cast();
        }

        void invalidate() {
            invalidated = true;
            issued.forEach(LazyOptional::invalidate);
            issued.clear();
            lastOptional = null;
            lastDelegate = null;
        }
    }
}
