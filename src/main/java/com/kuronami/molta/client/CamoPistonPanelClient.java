package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.CamoPistonPanelBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.client.resources.model.ModelResourceLocation;

/**
 * Client wiring for the camo piston panel: wrap the extended (not retracted)
 * panel model so it can delegate to a mimicked block, and delegate block
 * colors to the mimicked block.
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CamoPistonPanelClient {

    private CamoPistonPanelClient() {
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        ModelResourceLocation key = new ModelResourceLocation(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/camo_piston_panel"),
                "retracted=false");
        event.getModels().computeIfPresent(key, (loc, model) -> new CamoPanelBakedModel(model));
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> {
            if (level == null || pos == null) {
                return -1;
            }
            if (level.getBlockEntity(pos) instanceof CamoPistonPanelBlockEntity panel) {
                Block mimic = panel.getMimic();
                if (mimic != null) {
                    return Minecraft.getInstance().getBlockColors()
                            .getColor(mimic.defaultBlockState(), level, pos, tintIndex);
                }
            }
            return -1;
        }, ModBlocks.CAMO_PISTON_PANEL.get());
    }
}
