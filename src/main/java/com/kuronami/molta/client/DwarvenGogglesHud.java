package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamCondenserBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Dwarven goggles instrument card: while aiming at a steam machine with the
 * goggles worn, a brass-framed card beside the crosshair shows the block
 * name, its pressure in BAR, the steam amount and a pressure bar.
 */
@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DwarvenGogglesHud {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Molta.MODID, "textures/gui/goggles_hud.png");
    private static final ResourceLocation LAYER_ID = ResourceLocation.fromNamespaceAndPath(
            Molta.MODID, "goggles_hud");
    private static final int TEXT_COLOR = 0xFFE8DFC8;
    private static final int BAND_V_LOW = 58;
    private static final int BAND_STEP = 10;

    @Nullable
    private static ModNetworking.GogglesTelemetryPayload telemetry;
    private static long receivedTick = -1000L;
    @Nullable
    private static Level lastLevel;

    private DwarvenGogglesHud() {
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, LAYER_ID,
                (graphics, delta) -> render(graphics));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> NeoForge.EVENT_BUS.addListener(
                ClientTickEvent.Post.class, e -> tickRequest()));
    }

    /** Stores a fresh telemetry snapshot (called from the network handler, main thread). */
    public static void accept(ModNetworking.GogglesTelemetryPayload payload) {
        telemetry = payload;
        Minecraft minecraft = Minecraft.getInstance();
        receivedTick = minecraft.level != null ? minecraft.level.getGameTime() : 0L;
    }

    /** Drops stale telemetry when the world (and its game-time clock) changes. */
    private static void clearOnWorldChange(Minecraft minecraft) {
        if (minecraft.level != lastLevel) {
            lastLevel = minecraft.level;
            telemetry = null;
            receivedTick = -1000L;
        }
    }

    private static void tickRequest() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        clearOnWorldChange(minecraft);
        if (minecraft.player.tickCount % 5 != 0) {
            return;
        }
        if (!wearingGoggles(minecraft)) {
            telemetry = null;
            return;
        }
        BlockPos raw = targetedPos(minecraft);
        if (raw == null) {
            telemetry = null;
            return;
        }
        if (!isTelemetryTargetAt(minecraft.level, raw)) {
            telemetry = null;
            return;
        }
        PacketDistributor.sendToServer(new ModNetworking.RequestGogglesTelemetryPayload(raw));
    }

    private static boolean wearingGoggles(Minecraft minecraft) {
        ItemStack head = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
        return head != null && head.getItem() instanceof com.kuronami.molta.item.DwarvenGogglesItem;
    }

    /** Raw aimed-at block position; resolution to a controller happens on the server only. */
    @Nullable
    private static BlockPos targetedPos(Minecraft minecraft) {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        return hit.getBlockPos();
    }

    /** Client-side resolution used only to decide whether a request is worth sending. */
    private static BlockPos resolveForCheck(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockPos resolved = pos;
        if (state.getBlock() instanceof MachinePartBlock) {
            resolved = MachineFootprint.masterPos(pos, state);
        }
        BlockEntity be = level.getBlockEntity(resolved);
        if (be instanceof CastIronTankBlockEntity tank) {
            resolved = tank.getControllerPos();
        }
        return resolved;
    }

    private static boolean isTelemetryTargetAt(Level level, BlockPos raw) {
        BlockPos resolved = resolveForCheck(level, raw);
        if (isTelemetryTarget(level.getBlockEntity(resolved))
                || isTelemetryTarget(level.getBlockEntity(raw))) {
            return true;
        }
        return hasFluidHandler(level, raw) || hasFluidHandler(level, resolved);
    }

    private static boolean hasFluidHandler(Level level, BlockPos pos) {
        try {
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (handler != null && handler.getTanks() > 0) {
                return true;
            }
        } catch (RuntimeException ignored) {
            // Fall through to sided lookups.
        }
        for (Direction dir : Direction.values()) {
            try {
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, dir);
                if (handler != null && handler.getTanks() > 0) {
                    return true;
                }
            } catch (RuntimeException ignored) {
                // Keep trying the remaining sides.
            }
        }
        return false;
    }

    private static boolean isTelemetryTarget(@Nullable BlockEntity be) {
        return be instanceof AbstractSteamProcessingBlockEntity
                || be instanceof SteamBoilerBlockEntity
                || be instanceof MagmaBoilerBlockEntity
                || be instanceof WasteHeatBoilerBlockEntity
                || be instanceof HighPressureBoilerBlockEntity
                || be instanceof HighPressureBoilerVentBlockEntity
                || be instanceof FluidPipeBlockEntity
                || be instanceof CastIronTankBlockEntity
                || be instanceof PressureDrumBlockEntity
                || be instanceof PressureGaugeBlockEntity
                || be instanceof PressureRegulatorBlockEntity
                || be instanceof SteamCondenserBlockEntity
                || be instanceof SteamChargingStandBlockEntity
                || be instanceof WaterIntakeBlockEntity
                || be instanceof MagmaCoreBlockEntity;
    }

    private static void render(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        clearOnWorldChange(minecraft);
        if (!wearingGoggles(minecraft)) {
            return;
        }
        ModNetworking.GogglesTelemetryPayload data = telemetry;
        if (data == null) {
            return;
        }
        if (minecraft.level.getGameTime() - receivedTick > 20L) {
            return;
        }
        BlockPos raw = targetedPos(minecraft);
        if (raw == null || !raw.equals(data.requestedPos())) {
            return;
        }
        if (!isTelemetryTargetAt(minecraft.level, raw)) {
            return;
        }

        int x = graphics.guiWidth() / 2 + 14;
        int y = graphics.guiHeight() / 2 - 22;

        graphics.blit(TEXTURE, x, y, 0, 0, 128, 44, 256, 256);

        boolean hasProfileIcon = data.profileOrdinal() == 1 || data.profileOrdinal() == 2;
        int nameAvail = hasProfileIcon ? 100 : 112;
        BlockPos namePos = data.pos() != null && minecraft.level.isLoaded(data.pos())
                ? data.pos() : raw;
        String name = minecraft.level.getBlockState(namePos).getBlock().getName().getString();
        String shownName = minecraft.font.plainSubstrByWidth(name, nameAvail);
        graphics.drawString(minecraft.font, shownName, x + 8, y + 6, TEXT_COLOR, false);
        if (data.profileOrdinal() == 1) {
            graphics.blit(TEXTURE, x + 112, y + 4, 110, 48, 12, 12, 256, 256);
        } else if (data.profileOrdinal() == 2) {
            graphics.blit(TEXTURE, x + 112, y + 4, 124, 48, 12, 12, 256, 256);
        }

        String value = String.format(Locale.ROOT, "%.1f BAR", data.bar());
        if (data.capBar() > 0.0F) {
            value += String.format(Locale.ROOT, " / %.1f", data.capBar());
        }
        graphics.drawString(minecraft.font, value, x + 8, y + 17, TEXT_COLOR, false);
        if (data.capacityMb() > 0) {
            String steam = String.format(Locale.ROOT, "%,d mB", data.steamMb());
            int steamX = x + 120 - minecraft.font.width(steam);
            graphics.drawString(minecraft.font, steam, steamX, y + 17, TEXT_COLOR, false);
        }

        int barX = x + 8;
        int barY = y + 29;
        graphics.blit(TEXTURE, barX, barY, 0, 48, 96, 8, 256, 256);
        int fillW = Math.max(0, Math.min(96, Math.round(data.bar() / 12.0F * 96.0F)));
        if (fillW > 0) {
            int bandV = BAND_V_LOW + Math.max(0, Math.min(3, data.bandOrdinal())) * BAND_STEP;
            graphics.blit(TEXTURE, barX, barY, 0, bandV, fillW, 8, 256, 256);
        }
        if (data.profileOrdinal() == 2) {
            double sweetLow = data.superheated() ? 5.5 : 2.8;
            double sweetHigh = data.superheated() ? 7.5 : 4.5;
            int lowX = barX + (int) Math.round(sweetLow / 12.0 * 96.0) - 1;
            int highX = barX + (int) Math.round(sweetHigh / 12.0 * 96.0) - 1;
            graphics.blit(TEXTURE, lowX, barY - 1, 100, 48, 3, 10, 256, 256);
            graphics.blit(TEXTURE, highX, barY - 1, 100, 48, 3, 10, 256, 256);
        }
        int needleX = barX + fillW - 1;
        graphics.blit(TEXTURE, needleX, barY - 1, 105, 48, 3, 10, 256, 256);
    }
}
