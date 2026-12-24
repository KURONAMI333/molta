package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.registry.ModDataComponents;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidHandlerItem;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Handheld nozzle with a built-in 1,000 mB fuel tank stored as a data
 * component. Each shot spends 25 mB (forty shots per full charge) instead
 * of emptying a whole bucket: right-click a fluid tank (or hold a steam
 * bucket while firing) to recharge. The jet follows the player's real view
 * vector, so diagonal aim hits what the crosshair points at.
 */
public class HandheldNozzleItem extends Item {
    public static final int TANK_CAPACITY_MB = 1000;
    public static final int MB_PER_SHOT = 25;
    public static final int MOLTEN_MB_PER_SHOT = 16;
    public static final int COOLDOWN_TICKS = 10;
    public static final int BLAZE_RANGE = 6;
    public static final int STEAM_RANGE = 8;
    public static final int MOLTEN_RANGE = 5;
    public static final float MOLTEN_DAMAGE = 4.0F;
    public static final float MOLTEN_IGNITE_SECONDS = 4.0F;
    public static final int MOLTEN_SLOWNESS_TICKS = 60;
    public static final int MOLTEN_BAR_COLOR = 0xFF5A26;
    public static final double STEAM_BLAST_SPEED = 0.8;
    public static final double AIM_STEP = 0.25;

    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "steam"));

    public HandheldNozzleItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------
    // Built-in tank
    // ------------------------------------------------------------------

    public static MoltaFluidStack getStoredFluid(ItemStack stack) {
        MoltaSimpleFluidContent content = stack.get(ModDataComponents.NOZZLE_FLUID.get());
        return content == null || content.isEmpty() ? MoltaFluidStack.EMPTY : content.copy();
    }

    public static int getStoredAmount(ItemStack stack) {
        return getStoredFluid(stack).getAmount();
    }

    private static void setStoredFluid(ItemStack stack, MoltaFluidStack fluid) {
        if (fluid.isEmpty() || fluid.getAmount() <= 0) {
            stack.remove(ModDataComponents.NOZZLE_FLUID.get());
        } else {
            stack.set(ModDataComponents.NOZZLE_FLUID.get(), MoltaSimpleFluidContent.copyOf(fluid));
        }
    }

    /** The nozzle burns steam (normal or superheated), blaze fuel and hot/molten fluids. */
    public static boolean isAcceptedFuel(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid == ModFluids.GEOTHERMAL_FUEL.get() || stack.is(STEAM_TAG)
                || isMoltenFuel(stack);
    }

    private static boolean isBlazeFuel(MoltaFluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.GEOTHERMAL_FUEL.get();
    }

    public static boolean isMoltenFuel(MoltaFluidStack stack) {
        return stack != null && !stack.isEmpty() && !isBlazeFuel(stack)
                && MoltenTroughBlockEntity.isHotFluid(stack);
    }

    public static int shotCostFor(MoltaFluidStack stack) {
        return isMoltenFuel(stack) ? MOLTEN_MB_PER_SHOT : MB_PER_SHOT;
    }

    /** Fills the nozzle tank; returns the accepted amount. */
    private static int fillInternal(ItemStack stack, MoltaFluidStack resource, boolean simulate) {
        if (!isAcceptedFuel(resource)) {
            return 0;
        }
        MoltaFluidStack stored = getStoredFluid(stack);
        if (!stored.isEmpty() && !stored.isFluidEqual(resource)) {
            return 0;
        }
        int accepted = Math.min(TANK_CAPACITY_MB - stored.getAmount(), resource.getAmount());
        if (accepted <= 0) {
            return 0;
        }
        if (!simulate) {
            MoltaFluidStack next = stored.isEmpty()
                    ? resource.copyWithAmount(accepted)
                    : stored.copyWithAmount(stored.getAmount() + accepted);
            setStoredFluid(stack, next);
        }
        return accepted;
    }

    /**
     * Recharges from a fluid container in the player's inventory (steam
     * bucket, fuel tank...). The spent container replaces the stack, so a
     * steam bucket comes back as an empty bucket instead of vanishing.
     */
    private static int chargeFromInventory(Player player, ItemStack nozzle) {
        int stored = getStoredAmount(nozzle);
        if (stored >= TANK_CAPACITY_MB) {
            return 0;
        }
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && stored + total < TANK_CAPACITY_MB; slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.isEmpty() || candidate == nozzle || candidate.getCount() != 1) {
                continue;
            }
            ItemStack working = candidate.copy();
            MoltaFluidHandlerItem handler = MoltaTransfer.get().findItemFluid(working);
            if (handler == null) {
                continue;
            }
            int wanted = TANK_CAPACITY_MB - stored - total;
            MoltaFluidStack available = handler.drain(wanted, MoltaFluidHandler.FluidAction.SIMULATE);
            if (!isAcceptedFuel(available) || isMoltenFuel(available)) {
                continue;
            }
            int accepted = fillInternal(nozzle, available, true);
            if (accepted <= 0) {
                continue;
            }
            MoltaFluidStack drained = handler.drain(available.copyWithAmount(accepted),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            int filled = fillInternal(nozzle, drained, false);
            total += filled;
            player.getInventory().setItem(slot, handler.getContainer());
        }
        return total;
    }

    // ------------------------------------------------------------------
    // Use
    // ------------------------------------------------------------------

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack nozzle = context.getItemInHand();
        if (getStoredAmount(nozzle) >= TANK_CAPACITY_MB) {
            return InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        Direction side = context.getClickedFace();
        MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(level, pos, side);
        if (handler == null) {
            return InteractionResult.PASS;
        }
        MoltaFluidStack available = handler.drain(TANK_CAPACITY_MB, MoltaFluidHandler.FluidAction.SIMULATE);
        int accepted = fillInternal(nozzle, available, true);
        if (accepted <= 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            MoltaFluidStack drained = handler.drain(available.copyWithAmount(accepted),
                    MoltaFluidHandler.FluidAction.EXECUTE);
            fillInternal(nozzle, drained, false);
            MoltaSoundCues.playSteamPuff(level, pos, SoundSource.PLAYERS, 0.4F, 1.2F);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        boolean creative = player.getAbilities().instabuild;
        int cost = shotCostFor(getStoredFluid(stack));
        if (!creative && getStoredAmount(stack) < cost) {
            chargeFromInventory(player, stack);
            cost = shotCostFor(getStoredFluid(stack));
        }
        if (!creative && getStoredAmount(stack) < cost) {
            MoltaSoundCues.playSteamPuff(level, player.blockPosition(), SoundSource.PLAYERS, 0.35F, 0.6F);
            return InteractionResult.FAIL;
        }
        MoltaFluidStack fuel = getStoredFluid(stack);
        boolean blazeMode = isBlazeFuel(fuel);
        boolean moltenMode = isMoltenFuel(fuel);
        if (!creative) {
            setStoredFluid(stack, fuel.copyWithAmount(fuel.getAmount() - cost));
        }

        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F).normalize();
        if (moltenMode) {
            MoltaSoundCues.playMoltenPour(level, player.blockPosition(), SoundSource.PLAYERS, 0.45F, 1.15F);
        } else {
            MoltaSoundCues.playSteamPuff(level, player.blockPosition(), SoundSource.PLAYERS, 0.5F, blazeMode ? 0.9F : 1.0F);
        }

        if (blazeMode) {
            List<BlockPos> cells = rayCells(level, eye, look, BLAZE_RANGE);
            for (LivingEntity living : rayTargets(level, player, eye, look, BLAZE_RANGE)) {
                living.hurt(level.damageSources().onFire(), 2.0F);
                living.igniteForSeconds(2.0F);
            }
            if (level instanceof ServerLevel server) {
                CopperPipeNozzleBlockEntity.smeltItemsInJet(server, cells);
                for (BlockPos cell : cells) {
                    server.sendParticles(ParticleTypes.FLAME, cell.getX() + 0.5, cell.getY() + 0.5,
                            cell.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                }
            }
        } else if (moltenMode) {
            List<BlockPos> cells = rayCells(level, eye, look, MOLTEN_RANGE);
            for (LivingEntity living : rayTargets(level, player, eye, look, MOLTEN_RANGE)) {
                living.hurt(level.damageSources().lava(), MOLTEN_DAMAGE);
                living.igniteForSeconds(MOLTEN_IGNITE_SECONDS);
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,
                        MOLTEN_SLOWNESS_TICKS, 0));
            }
            if (level instanceof ServerLevel server) {
                for (BlockPos cell : cells) {
                    server.sendParticles(ModParticles.MOLTEN_DROP.get(), cell.getX() + 0.5,
                            cell.getY() + 0.5, cell.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                    if (server.getRandom().nextInt(3) == 0) {
                        server.sendParticles(ModParticles.FORGE_SPARK.get(), cell.getX() + 0.5,
                                cell.getY() + 0.5, cell.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                    }
                }
            }
        } else {
            List<BlockPos> cells = rayCells(level, eye, look, STEAM_RANGE);
            CopperPipeNozzleBlockEntity.applySteamFlow(level, cells, look, STEAM_BLAST_SPEED, player);
            if (level instanceof ServerLevel server) {
                for (BlockPos cell : cells) {
                    server.sendParticles(ModParticles.STEAM_JET.get(), cell.getX() + 0.5, cell.getY() + 0.5,
                            cell.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.01);
                }
            }
        }
        com.kuronami.molta.compat.MoltaCompat.swing(player, hand, SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    /** Cells along the view ray, stopping at the first block with a collision shape. */
    private static List<BlockPos> rayCells(Level level, Vec3 eye, Vec3 dir, double range) {
        List<BlockPos> cells = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (double dist = AIM_STEP; dist <= range; dist += AIM_STEP) {
            Vec3 point = eye.add(dir.scale(dist));
            BlockPos pos = BlockPos.containing(point);
            if (!seen.add(pos)) {
                continue;
            }
            cells.add(pos);
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty()) {
                break;
            }
        }
        return cells;
    }

    /** Living entities whose bounding box the aim ray actually crosses before any solid wall. */
    private static List<LivingEntity> rayTargets(Level level, Player player, Vec3 eye, Vec3 dir, double range) {
        List<LivingEntity> targets = new ArrayList<>();
        Vec3 end = eye.add(dir.scale(range));
        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }
        AABB sweep = new AABB(eye, end).inflate(1.0);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
            if (living == player || !living.isAlive()
                    || CopperPipeNozzleBlockEntity.isProtectedFromBlaze(living, player)) {
                continue;
            }
            Optional<Vec3> hit = living.getBoundingBox().inflate(0.3).clip(eye, end);
            if (hit.isPresent()) {
                targets.add(living);
            }
        }
        return targets;
    }

    // ------------------------------------------------------------------
    // Display
    // ------------------------------------------------------------------

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getStoredAmount(stack) / TANK_CAPACITY_MB);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        MoltaFluidStack stored = getStoredFluid(stack);
        return isMoltenFuel(stored) ? MOLTEN_BAR_COLOR : isBlazeFuel(stored) ? 0xFFB347 : 0xB8DCE8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        MoltaFluidStack stored = getStoredFluid(stack);
        int cost = shotCostFor(stored);
        int shots = stored.getAmount() / cost;
        Component fluidName = stored.isEmpty()
                ? Component.translatable("tooltip.molta.nozzle.empty")
                : com.kuronami.molta.transfer.MoltaTransfer.get().getFluidDisplayName(stored);
        tooltip.accept(Component.literal(String.format(Locale.US, "%s  %,d / %,d mB",
                fluidName.getString(), stored.getAmount(), TANK_CAPACITY_MB))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.molta.nozzle.shots", cost, shots)
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
