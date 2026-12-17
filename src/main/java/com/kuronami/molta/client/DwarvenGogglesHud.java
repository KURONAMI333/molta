package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.GogglesTargetContinuityLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
    /** Canonical target of the last request, so a multiblock move can request at once. */
    @Nullable
    private static BlockPos lastRequestedCanonical;
    /** Controller resolutions for magma-core ports (the server-side scan is far too big per frame). */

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
            lastRequestedCanonical = null;
        }
    }

    private static void tickRequest() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        clearOnWorldChange(minecraft);
        if (!wearingGoggles(minecraft)) {
            telemetry = null;
            lastRequestedCanonical = null;
            return;
        }
        BlockPos raw = targetedPos(minecraft);
        if (raw == null) {
            telemetry = null;
            lastRequestedCanonical = null;
            return;
        }
        if (!isTelemetryTargetAt(minecraft.level, raw)) {
            telemetry = null;
            lastRequestedCanonical = null;
            return;
        }
        BlockPos canonical = resolveCanonicalPos(minecraft.level, raw);
        boolean moved = GogglesTargetContinuityLogic.shouldRequestNow(
                toLogicPos(lastRequestedCanonical), toLogicPos(canonical));
        // A multiblock move fires at once (one request per tick at most); otherwise keep the 5-tick cadence.
        if (!moved && minecraft.player.tickCount % 5 != 0) {
            return;
        }
        lastRequestedCanonical = canonical;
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

    private static GogglesTargetContinuityLogic.Pos toLogicPos(@Nullable BlockPos pos) {
        return pos == null ? null : GogglesTargetContinuityLogic.of(pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Canonical (controller) position of a multiblock cell. Mirrors the
     * server-side resolution so the HUD can tell "same machine, other cell"
     * from "different machine" before the next server response arrives.
     */
    private static BlockPos resolveCanonicalPos(Level level, BlockPos raw) {
        if (raw == null || !level.isLoaded(raw)) {
            return raw;
        }
        BlockPos resolved = raw;
        BlockState state = level.getBlockState(raw);
        if (state.getBlock() instanceof MachinePartBlock) {
            resolved = MachineFootprint.masterPos(raw, state);
            if (!level.isLoaded(resolved)) {
                return raw;
            }
        }
        BlockEntity be = level.getBlockEntity(resolved);
        if (be instanceof CastIronTankBlockEntity tank) {
            resolved = tank.getControllerPos();
        } else if (be instanceof HpBoilerPartBlockEntity part) {
            resolved = part.controllerPos();
        } else if (be instanceof HighPressureBoilerVentBlockEntity vent) {
            BlockPos controller = vent.getControllerPos();
            if (controller != null) {
                resolved = controller;
            } else {
                BlockPos boiler = findHighPressureBoilerNear(level, resolved);
                if (boiler != null) {
                    resolved = boiler;
                }
            }
        }
        return resolved;
    }

    /** Same scan box the server uses to resolve a vent to its boiler. */
    @Nullable
    private static BlockPos findHighPressureBoilerNear(Level level, BlockPos ventPos) {
        HighPressureBoilerBlockEntity best = null;
        int bestDist = Integer.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos candidate = ventPos.offset(dx, dy, dz);
                    if (!level.isLoaded(candidate)) {
                        continue;
                    }
                    if (level.getBlockEntity(candidate) instanceof HighPressureBoilerBlockEntity boiler) {
                        int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = boiler;
                        }
                    }
                }
            }
        }
        return best == null ? null : best.getBlockPos();
    }

    private static boolean isTelemetryTargetAt(Level level, BlockPos raw) {
        BlockPos resolved = resolveCanonicalPos(level, raw);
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
                || be instanceof SteamChargingStandBlockEntity
                || be instanceof WaterIntakeBlockEntity
                || be instanceof MagmaCoreBlockEntity
                || be instanceof com.kuronami.molta.registry.blockentity.LargeBronzeTankBlockEntity
                || be instanceof com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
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
        if (raw == null) {
            return;
        }
        BlockPos canonicalRaw = resolveCanonicalPos(minecraft.level, raw);
        boolean continues = GogglesTargetContinuityLogic.shouldContinue(
                toLogicPos(raw), toLogicPos(data.requestedPos()), toLogicPos(canonicalRaw),
                toLogicPos(resolveCanonicalPos(minecraft.level, data.requestedPos())),
                toLogicPos(data.pos()));
        if (!continues) {
            return;
        }
        if (!isTelemetryTargetAt(minecraft.level, raw)) {
            return;
        }

        int x = graphics.guiWidth() / 2 + 14;
        int y = graphics.guiHeight() / 2 - 22;

        boolean hasProfileIcon = data.profileOrdinal() == 1 || data.profileOrdinal() == 2;
        BlockPos namePos = data.pos() != null && minecraft.level.isLoaded(data.pos())
                ? data.pos() : raw;
        String name = minecraft.level.getBlockState(namePos).getBlock().getName().getString();

        boolean magmaCore = data.temperatureK() > 0;
        String value;
        if (magmaCore) {
            value = String.format(Locale.ROOT, "%,d K", data.temperatureK());
            if (data.scramTicks() > 0) {
                value += " / " + Component.translatable("tooltip.molta.scram").getString();
            }
        } else {
            value = String.format(Locale.ROOT, "%.1f BAR ×%.1f", data.bar(),
                    com.kuronami.molta.logic.SteamPressureLogic.speedMultiplier(
                            com.kuronami.molta.logic.SteamPressureLogic.classify(data.bar(),
                                    com.kuronami.molta.logic.SteamPressureLogic.Profile.HEAVY,
                                    data.superheated()),
                            com.kuronami.molta.logic.SteamPressureLogic.Profile.HEAVY,
                            data.bar(), data.superheated()));
            if (data.capBar() > 0.0F) {
                value += String.format(Locale.ROOT, " / %.1f", data.capBar());
            }
        }
        String steam = data.capacityMb() > 0
                ? String.format(Locale.ROOT, "%,d mB", data.steamMb())
                : "";
        int valueW = minecraft.font.width(value);
        int steamW = steam.isEmpty() ? 0 : minecraft.font.width(steam);
        int rowW = steamW > 0 ? valueW + 10 + steamW : valueW;
        String drillLine = null;
        int drillW = 0;
        if (data.drillLevel() > 0) {
            var tier = com.kuronami.molta.logic.SubterraneanBoreLogic.DrillTier.forLevel(data.drillLevel());
            Component drillName = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .get(ResourceLocation.fromNamespaceAndPath(Molta.MODID, tier.itemPath()))
                    .getDescription();
            drillLine = Component.translatable("tooltip.molta.drill", drillName).getString()
                    + "  " + Component.translatable("tooltip.molta.bedrock_band",
                            Component.translatable(data.bedrockBand()
                                    ? "tooltip.molta.yes" : "tooltip.molta.no")).getString();
            drillW = minecraft.font.width(drillLine);
        }
        int cardW = Math.max(128, Math.max(rowW + 16, drillW + 16));
        blitHorizontalCard(graphics, x, y, 0, 0, cardW, 44);
        if (drillLine != null) {
            // Extend the card downwards so the drill line sits on the panel.
            blitHorizontalCard(graphics, x, y + 40, 0, 22, cardW, 22);
        }

        int nameAvail = cardW - (hasProfileIcon ? 28 : 16);
        String shownName = minecraft.font.plainSubstrByWidth(name, nameAvail);
        graphics.drawString(minecraft.font, shownName, x + 8, y + 6, TEXT_COLOR, false);
        if (data.profileOrdinal() == 1) {
            graphics.blit(TEXTURE, x + cardW - 16, y + 4, 110, 48, 12, 12, 256, 256);
        } else if (data.profileOrdinal() == 2) {
            graphics.blit(TEXTURE, x + cardW - 16, y + 4, 124, 48, 12, 12, 256, 256);
        }

        graphics.drawString(minecraft.font, value, x + 8, y + 17, TEXT_COLOR, false);
        if (!steam.isEmpty()) {
            int steamX = x + cardW - 8 - steamW;
            graphics.drawString(minecraft.font, steam, steamX, y + 17, TEXT_COLOR, false);
        }

        int barX = x + 8;
        int barY = y + 29;
        int fillW;
        if (magmaCore) {
            // Three stacked supply strips: water / geothermal fuel / coolant.
            int[] amounts = {data.waterMb(), data.fuelMb(), data.coolantMb()};
            int[] caps = {MagmaCoreBlockEntity.WATER_CAPACITY_MB,
                    MagmaCoreBlockEntity.FUEL_CAPACITY_MB, MagmaCoreBlockEntity.COOLANT_CAPACITY_MB};
            fillW = 0;
            for (int i = 0; i < 3; i++) {
                int segY = barY + i * 3;
                graphics.blit(TEXTURE, barX, segY, 0, 48, 96, 2, 256, 256);
                float ratio = caps[i] <= 0 ? 0.0F : Math.min(1.0F, (float) amounts[i] / caps[i]);
                int segW = Math.round(ratio * 96.0F);
                if (segW > 0) {
                    graphics.blit(TEXTURE, barX, segY, 0, BAND_V_LOW + i * BAND_STEP, segW, 2, 256, 256);
                }
            }
        } else {
            graphics.blit(TEXTURE, barX, barY, 0, 48, 96, 8, 256, 256);
            fillW = Math.max(0, Math.min(96, Math.round(data.bar() / 12.0F * 96.0F)));
            if (fillW > 0) {
                int bandV = BAND_V_LOW + Math.max(0, Math.min(3, data.bandOrdinal())) * BAND_STEP;
                graphics.blit(TEXTURE, barX, barY, 0, bandV, fillW, 8, 256, 256);
            }
        }
        if (!magmaCore) {
            int needleX = barX + fillW - 1;
            graphics.blit(TEXTURE, needleX, barY - 1, 105, 48, 3, 10, 256, 256);
        }

        if (drillLine != null) {
            graphics.drawString(minecraft.font, drillLine, x + 8, y + 46, TEXT_COLOR, false);
        }
    }

    /** 3-slice horizontal blit of the 128px goggles card so wide BAR + mB lines never collide. */
    private static void blitHorizontalCard(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        if (width <= 128) {
            graphics.blit(TEXTURE, x, y, u, v, width, height, 256, 256);
            return;
        }
        int cap = 16;
        int midU = u + cap;
        int midTexW = 128 - cap * 2;
        graphics.blit(TEXTURE, x, y, u, v, cap, height, 256, 256);
        int cursor = x + cap;
        int end = x + width - cap;
        while (cursor < end) {
            int chunk = Math.min(midTexW, end - cursor);
            graphics.blit(TEXTURE, cursor, y, midU, v, chunk, height, 256, 256);
            cursor += chunk;
        }
        graphics.blit(TEXTURE, end, y, u + 128 - cap, v, cap, height, 256, 256);
    }

}
