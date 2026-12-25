package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SteamBucketHandler;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Molta.MODID)
public final class NeoModCapabilities {

    /**
     * Block entities such as {@code SidePortBlockEntity} hand out a fresh proxy
     * on every capability query, so identity-based journal sharing alone would
     * still create two journals for one underlying handler. Reuse one adapter
     * per block entity and side; the values are weak so this cache never keeps a
     * block entity alive.
     */
    private static final Map<BlockEntity, Map<Object, WeakReference<ResourceHandler<FluidResource>>>> FLUID_ADAPTERS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<BlockEntity, Map<Object, WeakReference<ResourceHandler<ItemResource>>>> ITEM_ADAPTERS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Object NO_SIDE = new Object();

    private NeoModCapabilities() {
    }

    @Nullable
    private static ResourceHandler<FluidResource> adaptFluid(@Nullable MoltaFluidHandler handler) {
        return handler == null ? null : new NeoFluidHandlerAdapter(handler);
    }

    @Nullable
    private static ResourceHandler<ItemResource> adaptItem(@Nullable MoltaItemHandler handler) {
        return handler == null ? null : new NeoItemHandlerAdapter(handler);
    }

    @Nullable
    private static ResourceHandler<FluidResource> adaptFluidCached(BlockEntity be, @Nullable Direction side,
            @Nullable MoltaFluidHandler handler) {
        if (handler == null) {
            return null;
        }
        synchronized (FLUID_ADAPTERS) {
            Map<Object, WeakReference<ResourceHandler<FluidResource>>> bySide =
                    FLUID_ADAPTERS.computeIfAbsent(be, k -> new HashMap<>());
            Object key = side == null ? NO_SIDE : side;
            WeakReference<ResourceHandler<FluidResource>> ref = bySide.get(key);
            ResourceHandler<FluidResource> existing = ref == null ? null : ref.get();
            if (existing != null) {
                return existing;
            }
            ResourceHandler<FluidResource> created = new NeoFluidHandlerAdapter(handler);
            bySide.put(key, new WeakReference<>(created));
            return created;
        }
    }

    @Nullable
    private static ResourceHandler<ItemResource> adaptItemCached(BlockEntity be, @Nullable Direction side,
            @Nullable MoltaItemHandler handler) {
        if (handler == null) {
            return null;
        }
        synchronized (ITEM_ADAPTERS) {
            Map<Object, WeakReference<ResourceHandler<ItemResource>>> bySide =
                    ITEM_ADAPTERS.computeIfAbsent(be, k -> new HashMap<>());
            Object key = side == null ? NO_SIDE : side;
            WeakReference<ResourceHandler<ItemResource>> ref = bySide.get(key);
            ResourceHandler<ItemResource> existing = ref == null ? null : ref.get();
            if (existing != null) {
                return existing;
            }
            ResourceHandler<ItemResource> created = new NeoItemHandlerAdapter(handler);
            bySide.put(key, new WeakReference<>(created));
            return created;
        }
    }

    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.WATER_INTAKE.get(),
                (be, side) -> adaptFluid(be.externalHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.FLUID_PIPE.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.COPPER_VALVE.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PRESSURE_REGULATOR.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PRESSURE_DRUM.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CAST_IRON_TANK.get(),
                (be, side) -> adaptFluid(be.getFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.MOLTEN_TROUGH.get(),
                (be, side) -> adaptFluid(be.externalHandler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.MOLTEN_SPOUT.get(),
                (be, side) -> adaptFluid(be.externalHandler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_BOILER.get(),
                (be, side) -> adaptFluid(be.externalHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_BOILER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.MAGMA_BOILER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_CRUSHER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_FURNACE.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_ROLLER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_CRUSHER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_FURNACE.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_ROLLER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.ORE_WASHER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.ORE_WASHER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_SAW.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_SAW.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_PUMP.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_PUMP.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CRUCIBLE_MELTER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.ALLOY_MIXER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CASTING_STAMPER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.CRUCIBLE_MELTER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.ALLOY_MIXER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.CASTING_STAMPER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.MAGMA_BOILER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.WASTE_HEAT_BOILER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_CHARGING_STAND.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.BRONZE_FLUID_PIPE.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.SIDE_PORT.get(),
                // SidePort's proxy ignores the side, so share one adapter per block entity.
                (be, side) -> adaptFluidCached(be, null, be.fluidHandler(side)));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.SIDE_PORT.get(),
                (be, side) -> adaptItemCached(be, null, be.itemHandler(side)));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.ITEM_FILTER.get(),
                (be, side) -> adaptItem(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.FLUID_FILTER.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_PLACER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_PLACER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.SLAG_DRAIN.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.SLAG_DRAIN.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        // Multi-cell proxy: expose the controller's handlers at part positions.
        event.registerBlock(Capabilities.Fluid.BLOCK,
                (level, pos, state, be, side) -> machinePartFluidHandler(level, pos, state),
                ModBlocks.MACHINE_PART.get());
        event.registerBlock(Capabilities.Item.BLOCK,
                (level, pos, state, be, side) -> machinePartItemHandler(level, pos, state),
                ModBlocks.MACHINE_PART.get());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.HIGH_PRESSURE_BOILER_CONTROLLER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.HIGH_PRESSURE_BOILER_VENT.get(),
                (be, side) -> adaptFluid(be.ventHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.DISTILLATION_ALEMBIC.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.DISTILLATION_ALEMBIC.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_DIGESTER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_DIGESTER.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.QUENCHING_BATH.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.QUENCHING_BATH.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.SUBTERRANEAN_BORE.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.SUBTERRANEAN_BORE.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.COOLING_JACKET.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CINDER_GOLD_FLUID_PIPE.get(),
                (be, side) -> adaptFluid(be.handler(side)));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.LARGE_BRONZE_VAULT.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.METAL_CRATE.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.LARGE_BRONZE_TANK.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.COPPER_PIPE_NOZZLE.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.ANCHOR_CORE.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.SUBTERRANEAN_RELAY.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.SUBTERRANEAN_RELAY.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.GREAT_FORGE_PRESS.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.GREAT_FORGE_PRESS.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.MAGMA_CORE_CONTROLLER.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.MAGMA_CORE_CONTROLLER.get(),
                (be, side) -> null);
        for (var holder : java.util.List.of(
                ModBlockEntities.STEAM_CRAFTER, ModBlockEntities.STEAM_BREAKER,
                ModBlockEntities.FLUID_BOTTLER)) {
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, holder.get(),
                    (be, side) -> switch (be) {
                        case com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity machine ->
                                adaptFluid(machine.externalFluidHandler());
                        case com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity machine ->
                                adaptFluid(machine.externalFluidHandler());
                        case com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity machine ->
                                adaptFluid(machine.externalFluidHandler());
                        default -> null;
                    });
            event.registerBlockEntity(Capabilities.Item.BLOCK, holder.get(),
                    (be, side) -> switch (be) {
                        case com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity machine ->
                                adaptItem(machine.externalItemHandler());
                        case com.kuronami.molta.registry.blockentity.SteamBreakerBlockEntity machine ->
                                adaptItem(machine.externalItemHandler());
                        case com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity machine ->
                                adaptItem(machine.externalItemHandler());
                        default -> null;
                    });
        }
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_SCAVENGER_DOCK.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_SCAVENGER_DOCK.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_HARVESTER_DOCK.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_HARVESTER_DOCK.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.STEAM_DRONE_PORT.get(),
                (be, side) -> adaptFluid(be.externalFluidHandler()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.STEAM_DRONE_PORT.get(),
                (be, side) -> adaptItem(be.externalItemHandler()));
        event.registerItem(Capabilities.Fluid.ITEM,
                (stack, context) -> new NeoFluidHandlerItemAdapter(context, SteamBucketHandler::new),
                ModItems.STEAM_BUCKET.get());
        event.registerItem(Capabilities.Fluid.ITEM,
                (stack, context) -> new NeoFluidHandlerItemAdapter(context,
                        s -> new SteamBucketHandler(s, ModFluids.SUPERHEATED_STEAM,
                                ModItems.SUPERHEATED_STEAM_BUCKET.get())),
                ModItems.SUPERHEATED_STEAM_BUCKET.get());
        // Steam buggy tank module: the 64,000 mB tank exists only while attached.
        event.registerEntity(Capabilities.Fluid.ENTITY, ModEntities.STEAM_BUGGY.get(),
                (buggy, context) -> adaptFluid(buggy.getTankFluidHandler()));
    }

    private static ResourceHandler<FluidResource> machinePartFluidHandler(Level level, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof IMoltaMachine machine) {
            return adaptFluid(machine.externalFluidHandler());
        }
        return null;
    }

    private static ResourceHandler<ItemResource> machinePartItemHandler(Level level, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        BlockPos masterPos = MachineFootprint.masterPos(pos, state);
        if (!level.isLoaded(masterPos)) {
            return null;
        }
        BlockEntity master = level.getBlockEntity(masterPos);
        if (master instanceof IMoltaMachine machine) {
            return adaptItem(machine.externalItemHandler());
        }
        return null;
    }
}
