package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.GogglesTargetContinuityLogic;
import com.kuronami.molta.logic.SteamDiagnosticsLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.CopperValveBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidPipeBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerVentBlockEntity;
import com.kuronami.molta.registry.blockentity.HpBoilerPartBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureDrumBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureGaugeBlockEntity;
import com.kuronami.molta.registry.blockentity.PressureRegulatorBlockEntity;
import com.kuronami.molta.registry.blockentity.SafetyReliefValveBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import com.kuronami.molta.registry.blockentity.WasteHeatBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.WaterIntakeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidHandler;

import javax.annotation.Nullable;
import java.util.Locale;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Dwarven goggles instrument card: while aiming at a steam machine with the
 * goggles worn, a brass-framed card beside the crosshair shows the block
 * name, its pressure in BAR, the steam amount and a pressure bar.
 */
public final class DwarvenGogglesHud {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            Molta.MODID, "textures/gui/goggles_hud.png");
    public static final Identifier LAYER_ID = Identifier.fromNamespaceAndPath(
            Molta.MODID, "goggles_hud");
    private static final int TEXT_COLOR = 0xFFE8DFC8;
    /** Restrained brass gold for flow and one-way markers. */
    private static final int FLOW_COLOR = 0xFFDDB66E;
    private static final int VALVE_BAR_COLOR = 0xFFC69244;
    private static final int DIAG_WARN = 0xFFE8C27A;
    private static final int DIAG_WAIT = 0xFFC8B89A;
    private static final int DIAG_CAPPED = 0xFF98B8D6;
    private static final int DIAG_OVER = 0xFFE06A5A;
    private static final int DIAG_PARCHMENT = 0xFFE8DFC8;
    private static final int DIAG_RELIEF = 0xFFE2A24B;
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

    public static void tickRequest() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || MoltaClientCompat.currentScreen() != null) {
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
        MoltaPlatform.get().network().sendToServer(new ModNetworking.RequestGogglesTelemetryPayload(raw));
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
            MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, pos, null);
            if (handler != null && handler.getTanks() > 0) {
                return true;
            }
        } catch (RuntimeException ignored) {
            // Fall through to sided lookups.
        }
        for (Direction dir : Direction.values()) {
            try {
                MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, pos, dir);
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
                || be instanceof com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity
                || be instanceof CopperValveBlockEntity
                || be instanceof SafetyReliefValveBlockEntity;
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || MoltaClientCompat.currentScreen() != null) {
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
        boolean isValve = data.isValve();
        String flowText = "";
        if (!magmaCore && data.flowDirOrdinal() >= 0 && data.flowDirOrdinal() < 6) {
            Direction flowDir = Direction.from3DDataValue(data.flowDirOrdinal());
            flowText = Component.translatable("gui.molta.goggles.flow",
                    directionName(flowDir)).getString();
        }

        // Row 2: left side (value, or valve opening + one-way) and right side (steam, flow, pressure).
        String leftText;
        String leftSecond = null;
        String[] rightTexts = new String[2];
        int[] rightColors = new int[2];
        int rightCount = 0;
        if (isValve) {
            int stage = Math.max(0, Math.min(4, data.valveStage()));
            leftText = stage <= 0
                    ? Component.translatable("gui.molta.goggles.valve.closed").getString()
                    : Component.translatable("gui.molta.goggles.valve.open", stage * 25).getString();
            if (data.valveOneWay()) {
                leftSecond = Component.translatable("gui.molta.goggles.valve.one_way",
                        directionName(data.valveFacing())).getString();
            }
            if (!flowText.isEmpty()) {
                rightTexts[rightCount] = flowText;
                rightColors[rightCount++] = FLOW_COLOR;
            }
            if (data.bar() > 0.0F) {
                rightTexts[rightCount] = String.format(Locale.ROOT, "%.1f BAR", data.bar());
                rightColors[rightCount++] = TEXT_COLOR;
            }
        } else {
            if (magmaCore) {
                leftText = String.format(Locale.ROOT, "%,d K", data.temperatureK());
                if (data.scramTicks() > 0) {
                    leftText += " / " + Component.translatable("tooltip.molta.scram").getString();
                }
            } else {
                leftText = String.format(Locale.ROOT, "%.1f BAR ×%.1f", data.bar(),
                        com.kuronami.molta.logic.SteamPressureLogic.speedMultiplier(
                                com.kuronami.molta.logic.SteamPressureLogic.classify(data.bar(),
                                        com.kuronami.molta.logic.SteamPressureLogic.Profile.HEAVY,
                                        data.superheated()),
                                com.kuronami.molta.logic.SteamPressureLogic.Profile.HEAVY,
                                data.bar(), data.superheated()));
                if (data.capBar() > 0.0F) {
                    leftText += String.format(Locale.ROOT, " / %.1f", data.capBar());
                }
            }
            String steam = data.capacityMb() > 0
                    ? String.format(Locale.ROOT, "%,d mB", data.steamMb())
                    : "";
            if (!steam.isEmpty()) {
                rightTexts[rightCount] = steam;
                rightColors[rightCount++] = TEXT_COLOR;
            }
            if (!flowText.isEmpty()) {
                rightTexts[rightCount] = flowText;
                rightColors[rightCount++] = FLOW_COLOR;
            }
        }
        int leftW = minecraft.font.width(leftText);
        if (leftSecond != null) {
            leftW += 8 + minecraft.font.width(leftSecond);
        }
        int rightW = 0;
        for (int i = 0; i < rightCount; i++) {
            if (i > 0) {
                rightW += 6;
            }
            rightW += minecraft.font.width(rightTexts[i]);
        }
        int row2W = leftW + (rightCount > 0 ? 8 + rightW : 0);

        String drillLine = null;
        int drillW = 0;
        if (data.drillLevel() > 0) {
            var tier = com.kuronami.molta.logic.SubterraneanBoreLogic.DrillTier.forLevel(data.drillLevel());
            Component drillName = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .get(Identifier.fromNamespaceAndPath(Molta.MODID, tier.itemPath()))
                    .map(holder -> new ItemStack(holder.value()).getHoverName())
                    .orElse(Component.literal(tier.itemPath()));
            drillLine = Component.translatable("tooltip.molta.drill", drillName).getString()
                    + "  " + Component.translatable("tooltip.molta.bedrock_band",
                            Component.translatable(data.bedrockBand()
                                    ? "gui.molta.goggles.bedrock.in_band"
                                    : "gui.molta.goggles.bedrock.out_of_band")).getString();
            drillW = minecraft.font.width(drillLine);
        }

        SteamDiagnosticsLogic.DiagnosticCode diagCode = data.diagnosticCode();
        // Line 2 already shows "Open XX%" on a valve; avoid repeating "Throttle XX%" on line 4.
        if (data.isValve() && diagCode == SteamDiagnosticsLogic.DiagnosticCode.THROTTLED) {
            diagCode = SteamDiagnosticsLogic.DiagnosticCode.NONE;
        }
        String diagLine = null;
        int diagColor = TEXT_COLOR;
        int diagW = 0;
        if (diagCode != SteamDiagnosticsLogic.DiagnosticCode.NONE) {
            String key = "gui.molta.goggles.diag." + diagCode.name().toLowerCase(Locale.ROOT);
            diagLine = switch (diagCode) {
                case THROTTLED -> Component.translatable(key, Math.round(data.diagnosticParam())).getString();
                case LOW_PRESSURE, REGULATOR_CAPPED -> Component.translatable(key,
                        String.format(Locale.ROOT, "%.1f", data.diagnosticParam())).getString();
                default -> Component.translatable(key).getString();
            };
            diagColor = switch (diagCode) {
                case VALVE_CLOSED, ONE_WAY_BLOCKED, LOW_PRESSURE, DOWNSTREAM_FULL -> DIAG_WARN;
                case NO_STEAM, NO_DEMAND -> DIAG_WAIT;
                case REGULATOR_CAPPED -> DIAG_CAPPED;
                case OVERPRESSURE_NO_RELIEF -> DIAG_OVER;
                case RELIEF_BLEEDING -> DIAG_RELIEF;
                case THROTTLED, OPEN_END_VENTING -> DIAG_PARCHMENT;
                default -> TEXT_COLOR;
            };
            diagW = minecraft.font.width(diagLine);
        }

        int cardW = Math.max(128, row2W + 16);
        cardW = Math.max(cardW, drillW + 16);
        cardW = Math.max(cardW, diagW + 24);
        blitHorizontalCard(graphics, x, y, 0, 0, cardW, 44);
        // Extension card: each extra text row adds one 22px band so lines never collide.
        int extraRows = (drillLine != null ? 1 : 0) + (diagLine != null ? 1 : 0);
        for (int row = 0; row < extraRows; row++) {
            blitHorizontalCard(graphics, x, y + 40 + row * 22, 0, 22, cardW, 22);
        }

        int nameAvail = cardW - (hasProfileIcon ? 28 : 16);
        String shownName = minecraft.font.plainSubstrByWidth(name, nameAvail);
        graphics.text(minecraft.font, shownName, x + 8, y + 6, TEXT_COLOR, false);
        if (data.profileOrdinal() == 1) {
            graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, x + cardW - 16, y + 4, (float) 110, (float) 48, 12, 12, 256, 256);
        } else if (data.profileOrdinal() == 2) {
            graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, x + cardW - 16, y + 4, (float) 124, (float) 48, 12, 12, 256, 256);
        }

        int row2Y = y + 17;
        graphics.text(minecraft.font, leftText, x + 8, row2Y, TEXT_COLOR, false);
        if (leftSecond != null) {
            graphics.text(minecraft.font, leftSecond, x + 8 + minecraft.font.width(leftText) + 8,
                    row2Y, FLOW_COLOR, false);
        }
        if (rightCount > 0) {
            int cursor = x + cardW - 8 - rightW;
            for (int i = 0; i < rightCount; i++) {
                graphics.text(minecraft.font, rightTexts[i], cursor, row2Y, rightColors[i], false);
                cursor += minecraft.font.width(rightTexts[i]) + 6;
            }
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
                graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, barX, segY, (float) 0, (float) 48, 96, 2, 256, 256);
                float ratio = caps[i] <= 0 ? 0.0F : Math.min(1.0F, (float) amounts[i] / caps[i]);
                int segW = Math.round(ratio * 96.0F);
                if (segW > 0) {
                    graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, barX, segY, (float) 0, (float) BAND_V_LOW + i * BAND_STEP, segW, 2, 256, 256);
                }
            }
        } else {
            graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, barX, barY, (float) 0, (float) 48, 96, 8, 256, 256);
            if (isValve) {
                int stage = Math.max(0, Math.min(4, data.valveStage()));
                fillW = Math.round(stage / 4.0F * 96.0F);
                if (fillW > 0) {
                    graphics.fill(barX, barY, barX + fillW, barY + 8, VALVE_BAR_COLOR);
                }
            } else {
                fillW = Math.max(0, Math.min(96, Math.round(data.bar() / 12.0F * 96.0F)));
                if (fillW > 0) {
                    int bandV = BAND_V_LOW + Math.max(0, Math.min(3, data.bandOrdinal())) * BAND_STEP;
                    graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, barX, barY, (float) 0, (float) bandV, fillW, 8, 256, 256);
                }
            }
        }
        if (!magmaCore) {
            int needleX = barX + fillW - 1;
            graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, needleX, barY - 1, (float) 105, (float) 48, 3, 10, 256, 256);
        }

        int extraRow = 0;
        if (drillLine != null) {
            graphics.text(minecraft.font, drillLine, x + 8, y + 46 + extraRow * 22, TEXT_COLOR, false);
            extraRow++;
        }
        if (diagLine != null) {
            int diagY = y + 46 + extraRow * 22;
            // 4x4 brass indicator: warning / waiting / capped / overpressure / parchment.
            graphics.fill(x + 8, diagY + 2, x + 12, diagY + 6, diagColor);
            graphics.text(minecraft.font, diagLine, x + 16, diagY, TEXT_COLOR, false);
        }
    }

    private static Component directionName(Direction dir) {
        return Component.translatable("gui.molta.goggles.dir." + dir.getName());
    }

    /** 3-slice horizontal blit of the 128px goggles card so wide BAR + mB lines never collide. */
    private static void blitHorizontalCard(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
        if (width <= 128) {
            graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, x, y, (float) u, (float) v, width, height, 256, 256);
            return;
        }
        int cap = 16;
        int midU = u + cap;
        int midTexW = 128 - cap * 2;
        graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, x, y, (float) u, (float) v, cap, height, 256, 256);
        int cursor = x + cap;
        int end = x + width - cap;
        while (cursor < end) {
            int chunk = Math.min(midTexW, end - cursor);
            graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, cursor, y, (float) midU, (float) v, chunk, height, 256, 256);
            cursor += chunk;
        }
        graphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, end, y, (float) u + 128 - cap, (float) v, cap, height, 256, 256);
    }

}
