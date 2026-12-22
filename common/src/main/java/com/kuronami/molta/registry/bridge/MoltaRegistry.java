package com.kuronami.molta.registry.bridge;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Loader-neutral deferred entry collector replacing NeoForge's
 * {@code DeferredRegister} in common registry classes.
 */
public final class MoltaRegistry<R> {

    private final String modId;
    private final List<Entry<R, ? extends R>> entries = new ArrayList<>();
    private final List<MoltaReg<? extends R>> handles = new ArrayList<>();
    private final List<Alias> aliases = new ArrayList<>();

    private MoltaRegistry(String modId) {
        this.modId = Objects.requireNonNull(modId, "modId");
    }

    public static <R> MoltaRegistry<R> create(String modId) {
        return new MoltaRegistry<>(modId);
    }

    public <T extends R> MoltaReg<T> register(String name, Supplier<T> factory) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(modId, name);
        MoltaReg<T> reg = MoltaReg.deferred(id);
        entries.add(new Entry<>(id, Objects.requireNonNull(factory, "factory"), reg));
        handles.add(reg);
        return reg;
    }

    @SuppressWarnings("unchecked")
    public <T extends Block> MoltaReg<T> registerBlock(
            String name,
            Function<BlockBehaviour.Properties, T> factory,
            BlockBehaviour.Properties properties) {
        return (MoltaReg<T>) register(name, () -> (R) factory.apply(properties));
    }

    @SuppressWarnings("unchecked")
    public <T extends Item> MoltaReg<T> registerItem(
            String name,
            Function<Item.Properties, T> factory,
            Item.Properties properties) {
        return (MoltaReg<T>) register(name, () -> (R) factory.apply(properties));
    }

    @SuppressWarnings("unchecked")
    public MoltaReg<BlockItem> registerSimpleBlockItem(MoltaReg<? extends Block> block) {
        return (MoltaReg<BlockItem>) register(block.id().getPath(),
                () -> (R) new BlockItem(block.get(), new Item.Properties()));
    }

    public void addAlias(ResourceLocation from, ResourceLocation to) {
        aliases.add(new Alias(Objects.requireNonNull(from, "from"), Objects.requireNonNull(to, "to")));
    }

    /** Returns an unmodifiable view of all collected {@link MoltaReg} handles in declaration order. */
    public List<MoltaReg<? extends R>> getEntries() {
        return Collections.unmodifiableList(handles);
    }

    /** Registers all collected entries and aliases into a loader registrar, binding every {@link MoltaReg}. */
    public void registerAll(MoltaRegistrar<R> registrar) {
        for (Entry<R, ? extends R> entry : entries) {
            registerEntry(registrar, entry);
        }
        for (Alias alias : aliases) {
            registrar.addAlias(alias.from(), alias.to());
        }
    }

    /** Convenience overload exposing id/factory pairs to a simple {@link BiConsumer}. */
    public void registerAll(BiConsumer<ResourceLocation, Supplier<? extends R>> registrar) {
        for (Entry<R, ? extends R> entry : entries) {
            registrar.accept(entry.id(), entry.factory());
        }
    }

    private static <R, T extends R> void registerEntry(MoltaRegistrar<R> registrar, Entry<R, T> entry) {
        registrar.register(entry.id(), entry.factory(), entry.reg());
    }

    private record Entry<R, T extends R>(ResourceLocation id, Supplier<T> factory, MoltaReg<T> reg) {
    }

    private record Alias(ResourceLocation from, ResourceLocation to) {
    }
}
