package com.kuronami.molta.item;

import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.sound.MoltaSoundCues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Portable steam boiler: a hand-held water tank that turns water and coal
 * into steam, then feeds that steam to the owner's steam automaton and to a
 * worn steam backtank. Water is filled by using it on a water source;
 * sneaking in the air toggles automatic burning.
 */
public class PortableSteamBoilerItem extends Item {
    public static final int MAX_WATER_MB = 4_000;
    public static final int MAX_STEAM_MB = 8_000;
    /** Water added by one use on a water source. */
    public static final int REFILL_MB = 1_000;
    /** Water and steam exchanged per burn step. */
    public static final int WATER_PER_BURN = 100;
    public static final int STEAM_PER_BURN = 200;
    /** Burn ticks granted by one coal (8 steps of 20 ticks). */
    public static final int BURN_TICKS_PER_COAL = 160;
    /** Steam moved per automatic charging step. */
    public static final int AUTO_CHARGE_MB = 400;
    /** Steam moved by one direct charge on an automaton. */
    public static final int DIRECT_CHARGE_MB = 1_000;
    /** Minimum boiler steam required to charge anything. */
    public static final int MIN_CHARGE_STEAM_MB = 200;
    /** Search radius for the owner's automaton. */
    public static final double AUTOMATON_RANGE = 8.0D;

    private static final String KEY_WATER = "WaterMb";
    private static final String KEY_STEAM = "SteamMb";
    private static final String KEY_BURN_TICKS = "BurnTicks";
    private static final String KEY_AUTO_BURN = "AutoBurn";

    public PortableSteamBoilerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    // -- stored values ---------------------------------------------------------

    private static CompoundTag tagOf(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return data.copyTag();
    }

    private static void writeTag(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static int readInt(ItemStack stack, String key, int fallback) {
        CompoundTag tag = tagOf(stack);
        return tag.getIntOr(key, fallback);
    }

    private static void writeInt(ItemStack stack, String key, int value) {
        CompoundTag tag = tagOf(stack);
        tag.putInt(key, value);
        writeTag(stack, tag);
    }

    /** Water held in the boiler (mB). */
    public static int getWaterMb(ItemStack stack) {
        if (stack == null) {
            return 0;
        }
        return Math.max(0, Math.min(MAX_WATER_MB, readInt(stack, KEY_WATER, 0)));
    }

    /** Sets the stored water (mB), clamped into {@code [0, MAX_WATER_MB]}. */
    public static void setWaterMb(ItemStack stack, int waterMb) {
        writeInt(stack, KEY_WATER, Math.max(0, Math.min(MAX_WATER_MB, waterMb)));
    }

    /** Steam held in the boiler (mB). */
    public static int getSteamMb(ItemStack stack) {
        if (stack == null) {
            return 0;
        }
        return Math.max(0, Math.min(MAX_STEAM_MB, readInt(stack, KEY_STEAM, 0)));
    }

    /** Sets the stored steam (mB), clamped into {@code [0, MAX_STEAM_MB]}. */
    public static void setSteamMb(ItemStack stack, int steamMb) {
        writeInt(stack, KEY_STEAM, Math.max(0, Math.min(MAX_STEAM_MB, steamMb)));
    }

    /** Remaining burn ticks of the coal currently burning. */
    public static int getBurnTicks(ItemStack stack) {
        return stack == null ? 0 : Math.max(0, readInt(stack, KEY_BURN_TICKS, 0));
    }

    /** Sets the remaining burn ticks. */
    public static void setBurnTicks(ItemStack stack, int ticks) {
        writeInt(stack, KEY_BURN_TICKS, Math.max(0, ticks));
    }

    /** True while the boiler lights coal by itself (default). */
    public static boolean isAutoBurn(ItemStack stack) {
        if (stack == null) {
            return true;
        }
        CompoundTag tag = tagOf(stack);
        return !tag.contains(KEY_AUTO_BURN) || tag.getBooleanOr(KEY_AUTO_BURN, true);
    }

    /** Turns automatic burning on or off. */
    public static void setAutoBurn(ItemStack stack, boolean autoBurn) {
        CompoundTag tag = tagOf(stack);
        tag.putBoolean(KEY_AUTO_BURN, autoBurn);
        writeTag(stack, tag);
    }

    // -- interaction -----------------------------------------------------------

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            if (level.getFluidState(pos).is(FluidTags.WATER)) {
                if (!level.isClientSide()) {
                    int before = getWaterMb(stack);
                    if (before < MAX_WATER_MB) {
                        setWaterMb(stack, Math.min(MAX_WATER_MB, before + REFILL_MB));
                        level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL,
                                SoundSource.PLAYERS, 0.6F, 1.0F);
                        if (level instanceof ServerLevel serverLevel) {
                            serverLevel.sendParticles(ParticleTypes.SPLASH, player.getX(),
                                    player.getY() + 1.0D, player.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.1D);
                        }
                    }
                }
                return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
            }
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                boolean next = !isAutoBurn(stack);
                setAutoBurn(stack, next);
                player.sendOverlayMessage(Component.translatable(next
                        ? "tooltip.molta.portable_boiler.auto_burn_on"
                        : "tooltip.molta.portable_boiler.auto_burn_off"));
            }
            return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
            InteractionHand hand) {
        if (!(target instanceof SteamAutomatonEntity automaton)) {
            return InteractionResult.PASS;
        }
        if (!automaton.isOwner(player) || automaton.isBrokenDormant()) {
            return InteractionResult.PASS;
        }
        int steam = getSteamMb(stack);
        if (steam <= 0 || automaton.getSteamMb() >= automaton.getMaxSteamMb()) {
            return InteractionResult.PASS;
        }
        Level level = player.level();
        if (!level.isClientSide()) {
            int added = automaton.addSteamMb(Math.min(DIRECT_CHARGE_MB, steam));
            if (added > 0) {
                setSteamMb(stack, steam - added);
                if (automaton.isDormant()) {
                    automaton.setDormant(false);
                }
                MoltaSoundCues.playAutomatonCharge(level, automaton.blockPosition(),
                        SoundSource.PLAYERS, 0.6F, 1.0F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), automaton.getX(),
                            automaton.getY() + 1.2D, automaton.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.05D);
                }
            }
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    // -- automatic burning and charging ----------------------------------------

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot slot) {
        if (!(entity instanceof Player player)) {
            return;
        }
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        int steam = getSteamMb(stack);
        int water = getWaterMb(stack);
        if (isAutoBurn(stack) && steam < MAX_STEAM_MB && water >= WATER_PER_BURN) {
            int burn = getBurnTicks(stack);
            if (burn <= 0) {
                if (consumeCoal(player)) {
                    setBurnTicks(stack, BURN_TICKS_PER_COAL);
                }
            } else {
                setBurnTicks(stack, burn - 20);
                setWaterMb(stack, water - WATER_PER_BURN);
                steam = Math.min(MAX_STEAM_MB, steam + STEAM_PER_BURN);
                setSteamMb(stack, steam);
            }
        }
        if (steam < MIN_CHARGE_STEAM_MB) {
            return;
        }
        steam = chargeAutomaton(level, player, stack, steam);
        chargeBacktank(player, stack, steam);
    }

    /** Feeds the nearest eligible owned automaton; returns the remaining steam. */
    private int chargeAutomaton(Level level, Player player, ItemStack stack, int steam) {
        SteamAutomatonEntity target = null;
        double best = Double.MAX_VALUE;
        AABB search = new AABB(player.getX() - AUTOMATON_RANGE, player.getY() - AUTOMATON_RANGE,
                player.getZ() - AUTOMATON_RANGE, player.getX() + AUTOMATON_RANGE,
                player.getY() + AUTOMATON_RANGE, player.getZ() + AUTOMATON_RANGE);
        for (SteamAutomatonEntity automaton : level.getEntitiesOfClass(SteamAutomatonEntity.class, search)) {
            if (automaton.isBrokenDormant()) {
                continue;
            }
            if (!player.getUUID().equals(automaton.getOwnerUuid())) {
                continue;
            }
            boolean low = automaton.getSteamMb() < automaton.getMaxSteamMb() * 0.8D;
            if (!low && !automaton.isDormant()) {
                continue;
            }
            double distance = automaton.distanceToSqr(player);
            if (distance < best) {
                best = distance;
                target = automaton;
            }
        }
        if (target == null) {
            return steam;
        }
        int added = target.addSteamMb(Math.min(AUTO_CHARGE_MB, steam));
        if (added <= 0) {
            return steam;
        }
        setSteamMb(stack, steam - added);
        if (target.isDormant()) {
            target.setDormant(false);
        }
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), target.getX(), target.getY() + 1.2D,
                    target.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.05D);
        }
        return steam - added;
    }

    /** Tops up a worn steam backtank below 80% charge. */
    private void chargeBacktank(Player player, ItemStack stack, int steam) {
        ItemStack worn = SteamBacktankItem.wornBacktank(player);
        if (worn == null || worn.isEmpty()) {
            return;
        }
        int capacity = SteamBacktankItem.capacityOf(worn);
        int current = SteamBacktankItem.getSteam(worn);
        if (capacity <= 0 || current >= capacity * 0.8D) {
            return;
        }
        int amount = Math.min(AUTO_CHARGE_MB, Math.min(steam, capacity - current));
        int added = SteamBacktankItem.fillSteam(worn, amount);
        if (added > 0) {
            setSteamMb(stack, getSteamMb(stack) - added);
        }
    }

    /** Consumes one coal from the player's inventory; false when none is left. */
    private boolean consumeCoal(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ItemTags.COALS)) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return true;
            }
        }
        return false;
    }

    // -- display ---------------------------------------------------------------

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getSteamMb(stack) / MAX_STEAM_MB);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xB8DCE8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.molta.portable_boiler.steam",
                format(getSteamMb(stack)), format(MAX_STEAM_MB)));
        tooltip.accept(Component.translatable("tooltip.molta.portable_boiler.water",
                format(getWaterMb(stack)), format(MAX_WATER_MB)));
        tooltip.accept(Component.translatable(isAutoBurn(stack)
                ? "tooltip.molta.portable_boiler.auto_burn_on"
                : "tooltip.molta.portable_boiler.auto_burn_off"));
    }

    private static String format(int amount) {
        return String.format(Locale.US, "%,d", amount);
    }
}
