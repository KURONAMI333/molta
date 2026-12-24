package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.DwarvenGogglesHud;
import com.kuronami.molta.client.MachineClient;
import com.kuronami.molta.client.TankClient;
import com.kuronami.molta.client.particle.ModParticleProviders;
import com.kuronami.molta.registry.bridge.MoltaReg;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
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

        MachineClient.registerEntityRendererRegs(new MachineClient.EntityRendererRegRegistrar() {
            @Override
            @SuppressWarnings("unchecked")
            public <T extends Entity> void register(MoltaReg<EntityType<T>> type,
                    EntityRendererProvider<T> provider) {
                DeferredHolder<EntityType<?>, ? extends EntityType<? extends T>> holder =
                        (DeferredHolder<EntityType<?>, ? extends EntityType<? extends T>>) (DeferredHolder<?, ?>) type.holder();
                entityRenderers.registerRenderer(holder, provider);
            }
        });
        MachineClient.BlockEntityRendererRegRegistrar berRegistrar =
                new MachineClient.BlockEntityRendererRegRegistrar() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                            MoltaReg<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
                        DeferredHolder<BlockEntityType<?>, ? extends BlockEntityType<? extends T>> holder =
                                (DeferredHolder<BlockEntityType<?>, ? extends BlockEntityType<? extends T>>) (DeferredHolder<?, ?>) type.holder();
                        blockEntityRenderers.registerRenderer(holder, provider);
                    }
                };
        MachineClient.registerBlockEntityRendererRegs(berRegistrar);
        TankClient.registerRendererRegs(berRegistrar);

        MachineClient.registerMenuScreenRegs(new MachineClient.MenuScreenRegRegistrar() {
            @Override
            @SuppressWarnings("unchecked")
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MoltaReg<MenuType<M>> type, MachineClient.MenuScreenFactory<M, U> factory) {
                DeferredHolder<MenuType<?>, MenuType<M>> holder =
                        (DeferredHolder<MenuType<?>, MenuType<M>>) (DeferredHolder<?, ?>) type.holder();
                menuScreens.registerScreen(holder, factory::create);
            }
        });

        ModParticleProviders.registerProviders(new ModParticleProviders.SpriteSetRegistrar() {
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ParticleOptions> void register(Holder<? extends ParticleType<T>> type,
                    ModParticleProviders.SpriteParticleFactory<T> factory) {
                Holder<?> unwrapped = type instanceof MoltaReg<?> reg ? reg.holder() : type;
                DeferredHolder<ParticleType<?>, ? extends ParticleType<T>> holder =
                        (DeferredHolder<ParticleType<?>, ? extends ParticleType<T>>) (DeferredHolder<?, ?>) unwrapped;
                particleProviders.registerSpriteRegistration(holder, sprites -> factory.create(sprites));
            }
        });

        entityRenderers.register(modEventBus);
        blockEntityRenderers.register(modEventBus);
        menuScreens.register(modEventBus);
        particleProviders.register(modEventBus);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(MachineClient::registerPlacementPreviews);
    }

    @SubscribeEvent
    public static void registerHudLayers(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CROSSHAIR, DwarvenGogglesHud.LAYER_ID,
                graphics -> DwarvenGogglesHud.render(graphics));
    }
}
