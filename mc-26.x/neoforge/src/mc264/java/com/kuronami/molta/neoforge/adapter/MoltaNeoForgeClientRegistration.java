package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.DwarvenGogglesHud;
import com.kuronami.molta.client.MachineClient;
import com.kuronami.molta.client.TankClient;
import com.kuronami.molta.client.particle.ModParticleProviders;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 26.4 client registrations: client registries are dependent deferred registers. */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class MoltaNeoForgeClientRegistration {

    private MoltaNeoForgeClientRegistration() {
    }

    public static void init(IEventBus modEventBus) {
        DependentDeferredRegister.EntityRenderers entityRenderers =
                DependentDeferredRegister.createEntityRenderers(Molta.MODID);
        DependentDeferredRegister.BlockEntityRenderers blockEntityRenderers =
                DependentDeferredRegister.createBlockEntityRenderers(Molta.MODID);
        DependentDeferredRegister.MenuScreen menuScreens =
                DependentDeferredRegister.createMenuScreens(Molta.MODID);
        DependentDeferredRegister.ParticleProviders particleProviders =
                DependentDeferredRegister.createParticleProviders(Molta.MODID);

        entityRenderers.register(modEventBus);
        blockEntityRenderers.register(modEventBus);
        menuScreens.register(modEventBus);
        particleProviders.register(modEventBus);

        MachineClient.registerEntityRenderers(new MachineClient.EntityRendererRegistrar() {
            @Override
            public <T extends Entity> void register(EntityType<? extends T> type,
                    EntityRendererProvider<T> provider) {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                entityRenderers.register(id.getPath(), () -> provider);
            }
        });
        MachineClient.BlockEntityRendererRegistrar berRegistrar =
                new MachineClient.BlockEntityRendererRegistrar() {
                    @Override
                    public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
                        Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
                        blockEntityRenderers.register(id.getPath(), () -> provider);
                    }
                };
        MachineClient.registerBlockEntityRenderers(berRegistrar);
        TankClient.registerRenderers(berRegistrar);
        MachineClient.registerPlacementPreviews();

        MachineClient.registerMenuScreens(new MachineClient.MenuScreenRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MenuType<? extends M> type, MachineClient.MenuScreenFactory<M, U> factory) {
                Identifier id = BuiltInRegistries.MENU.getKey(type);
                menuScreens.register(id.getPath(), () -> new MenuScreens.ScreenConstructor<M, U>() {
                    @Override
                    public U create(M menu, Inventory inventory, Component title) {
                        return factory.create(menu, inventory, title);
                    }
                });
            }
        });

        ModParticleProviders.registerProviders(new ModParticleProviders.SpriteSetRegistrar() {
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ParticleOptions> void register(Holder<? extends ParticleType<T>> type,
                    ModParticleProviders.SpriteParticleFactory<T> factory) {
                DeferredHolder<ParticleType<?>, ? extends ParticleType<T>> holder =
                        (DeferredHolder<ParticleType<?>, ? extends ParticleType<T>>) (DeferredHolder<?, ?>) type;
                particleProviders.registerSpriteRegistration(holder, sprites -> factory.create(sprites));
            }
        });
    }

    @SubscribeEvent
    public static void registerHudLayers(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CROSSHAIR, DwarvenGogglesHud.LAYER_ID,
                graphics -> DwarvenGogglesHud.render(graphics));
    }
}
