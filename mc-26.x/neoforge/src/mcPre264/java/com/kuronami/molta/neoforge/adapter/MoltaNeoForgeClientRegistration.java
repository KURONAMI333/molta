package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.DwarvenGogglesHud;
import com.kuronami.molta.client.MachineClient;
import com.kuronami.molta.client.TankClient;
import com.kuronami.molta.client.particle.ModParticleProviders;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** 26.3 client registrations that changed shape in 26.4. */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class MoltaNeoForgeClientRegistration {

    private MoltaNeoForgeClientRegistration() {
    }

    public static void init(IEventBus modEventBus) {
        // 26.3 registers through the events below.
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, DwarvenGogglesHud.LAYER_ID,
                (graphics, delta) -> DwarvenGogglesHud.render(graphics));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        MachineClient.registerEntityRenderers(event::registerEntityRenderer);
        MachineClient.registerBlockEntityRenderers(event::registerBlockEntityRenderer);
        TankClient.registerRenderers(event::registerBlockEntityRenderer);
        MachineClient.registerPlacementPreviews();
    }

    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        MachineClient.registerMenuScreens(new MachineClient.MenuScreenRegistrar() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
                    MenuType<? extends M> type, MachineClient.MenuScreenFactory<M, U> factory) {
                event.register(type, factory::create);
            }
        });
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        ModParticleProviders.registerProviders(new ModParticleProviders.SpriteSetRegistrar() {
            @Override
            public <T extends ParticleOptions> void register(
                    net.minecraft.core.Holder<? extends ParticleType<T>> type, ModParticleProviders.SpriteParticleFactory<T> factory) {
                event.registerSpriteSet(type.value(), factory::create);
            }
        });
    }
}
