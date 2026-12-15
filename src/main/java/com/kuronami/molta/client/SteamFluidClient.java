package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModFluids;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.bus.api.SubscribeEvent;

@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SteamFluidClient {

    private SteamFluidClient() {
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_flow");
            }
        }, ModFluids.STEAM_TYPE.get());
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_flow");
            }

            @Override
            public int getTintColor() {
                return 0xE8FFE8C8;
            }
        }, ModFluids.SUPERHEATED_STEAM_TYPE.get());
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/steam_flow");
            }

            @Override
            public int getTintColor() {
                return 0xC8B8C4CC;
            }
        }, ModFluids.EXHAUST_STEAM_TYPE.get());
        registerDistilled(event, ModFluids.CONDENSATE_WATER_TYPE.get(), 0xFF68B8E8);
        registerDistilled(event, ModFluids.CATALYST_OIL_TYPE.get(), 0xFF7B4CD8);
        registerDistilled(event, ModFluids.COOLANT_FLUID_TYPE.get(), 0xFF42C8E8);
        registerDistilled(event, ModFluids.BLAZE_FUEL_TYPE.get(), 0xFFE86818);
        registerDistilled(event, ModFluids.GROWTH_MIST_TYPE.get(), 0xFF58D46A);
        registerDistilled(event, ModFluids.HEALING_MIST_TYPE.get(), 0xFFE868A8);
        registerMetal(event, ModFluids.MOLTEN_IRON_TYPE.get(), 0xFFEE7C42);
        registerMetal(event, ModFluids.MOLTEN_COPPER_TYPE.get(), 0xFFF28C48);
        registerMetal(event, ModFluids.MOLTEN_GOLD_TYPE.get(), 0xFFFFD64E);
        registerMetal(event, ModFluids.MOLTEN_TIN_TYPE.get(), 0xFFD4E0E8);
        registerMetal(event, ModFluids.MOLTEN_LEAD_TYPE.get(), 0xFF9298BC);
        registerMetal(event, ModFluids.MOLTEN_CAST_IRON_TYPE.get(), 0xFF9C8680);
        registerMetal(event, ModFluids.MOLTEN_BRONZE_TYPE.get(), 0xFFB8BC76);
        registerMetal(event, ModFluids.MOLTEN_CINDER_GOLD_TYPE.get(), 0xFFE84644);
        registerMetal(event, ModFluids.MOLTEN_ZINC_TYPE.get(), 0xFFC0DACE);
        registerMetal(event, ModFluids.MOLTEN_SILVER_TYPE.get(), 0xFFE4ECF6);
        registerMetal(event, ModFluids.MOLTEN_NICKEL_TYPE.get(), 0xFFD6D2B6);
        registerMetal(event, ModFluids.MOLTEN_ALUMINUM_TYPE.get(), 0xFFDEE6EE);
        registerMetal(event, ModFluids.MOLTEN_OSMIUM_TYPE.get(), 0xFFA8CEEC);
        registerMetal(event, ModFluids.MOLTEN_BRASS_TYPE.get(), 0xFFECB83E);
        registerMetal(event, ModFluids.MOLTEN_ELECTRUM_TYPE.get(), 0xFFF6E880);
        registerMetal(event, ModFluids.MOLTEN_INVAR_TYPE.get(), 0xFFB8C6CE);
        registerMetal(event, ModFluids.MOLTEN_CONSTANTAN_TYPE.get(), 0xFFE28660);
        registerMetal(event, ModFluids.MOLTEN_STEEL_TYPE.get(), 0xFFD6DAE4);
    }

    private static void registerDistilled(RegisterClientExtensionsEvent event,
            net.neoforged.neoforge.fluids.FluidType type, int tint) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/distilled_fluid_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/distilled_fluid_flow");
            }

            @Override
            public int getTintColor() {
                return tint;
            }
        }, type);
    }

    private static void registerMetal(RegisterClientExtensionsEvent event,
            net.neoforged.neoforge.fluids.FluidType type, int tint) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/molten_metal_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/molten_metal_flow");
            }

            @Override
            public int getTintColor() {
                return tint;
            }
        }, type);
    }
}
