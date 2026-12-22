package com.kuronami.molta.item;

import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.logic.MoltaItemPayload;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.SteamDronePortBlock;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Drone route card: right-click a steam drone port to save its position,
 * sneak-right-click another port to link the saved position as its target,
 * or sneak-right-click air to clear the saved position.
 */
public class DroneRouteCardItem extends Item {
    public static final double MIN_DISTANCE = 8.0;
    public static final double MAX_DISTANCE = 256.0;
    public static final String TAG_TARGET_POS = "TargetPos";
    public static final String TAG_TARGET_DIM = "TargetDim";

    public DroneRouteCardItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static BlockPos getSavedPos(ItemStack stack) {
        CompoundTag tag = MoltaItemPayload.get(stack);
        if (tag == null || !tag.contains(TAG_TARGET_POS)) {
            return null;
        }
        return BlockPos.of(tag.getLong(TAG_TARGET_POS));
    }

    @Nullable
    public static String getSavedDim(ItemStack stack) {
        CompoundTag tag = MoltaItemPayload.get(stack);
        if (tag == null) {
            return null;
        }
        return tag.contains(TAG_TARGET_DIM) ? tag.getString(TAG_TARGET_DIM) : null;
    }

    public static boolean hasSavedTarget(ItemStack stack) {
        return getSavedPos(stack) != null && getSavedDim(stack) != null;
    }

    public static void saveTarget(ItemStack stack, BlockPos pos, String dimension) {
        CompoundTag tag = MoltaItemPayload.get(stack);
        tag = tag == null ? new CompoundTag() : tag.copy();
        tag.putLong(TAG_TARGET_POS, pos.asLong());
        tag.putString(TAG_TARGET_DIM, dimension);
        MoltaItemPayload.set(stack, tag);
    }

    public static void clearTarget(ItemStack stack) {
        CompoundTag tag = MoltaItemPayload.get(stack);
        if (tag == null) {
            return;
        }
        tag = tag.copy();
        tag.remove(TAG_TARGET_POS);
        tag.remove(TAG_TARGET_DIM);
        MoltaItemPayload.set(stack, tag.isEmpty() ? null : tag);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachinePartBlock) {
            pos = MachineFootprint.masterPos(pos, state);
            if (!level.isLoaded(pos)) {
                return InteractionResult.PASS;
            }
            state = level.getBlockState(pos);
        }
        if (!(state.getBlock() instanceof SteamDronePortBlock)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = ctx.getItemInHand();
        if (!player.isShiftKeyDown()) {
            saveTarget(stack, pos.immutable(), level.dimension().location().toString());
            level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS,
                    0.6F, 1.0F);
            player.displayClientMessage(Component.translatable("message.molta.drone_route_card.saved",
                    pos.getX(), pos.getY(), pos.getZ()), true);
            return InteractionResult.CONSUME;
        }
        if (!(level.getBlockEntity(pos) instanceof SteamDronePortBlockEntity port)) {
            return InteractionResult.PASS;
        }
        BlockPos saved = getSavedPos(stack);
        String savedDim = getSavedDim(stack);
        if (saved == null || savedDim == null) {
            player.displayClientMessage(Component.translatable("message.molta.drone_route_card.no_target"), true);
            return InteractionResult.CONSUME;
        }
        if (!savedDim.equals(level.dimension().location().toString())) {
            player.displayClientMessage(Component.translatable("message.molta.drone_route_card.different_dimension"),
                    true);
            return InteractionResult.CONSUME;
        }
        if (saved.equals(pos)) {
            player.displayClientMessage(Component.translatable("message.molta.drone_route_card.self_link"), true);
            return InteractionResult.CONSUME;
        }
        double distance = Math.sqrt(pos.distSqr(saved));
        if (distance < MIN_DISTANCE) {
            player.displayClientMessage(Component.translatable("message.molta.drone_route_card.too_close"), true);
            return InteractionResult.CONSUME;
        }
        if (distance > MAX_DISTANCE) {
            player.displayClientMessage(Component.translatable("message.molta.drone_route_card.too_far"), true);
            return InteractionResult.CONSUME;
        }
        port.setTargetPos(saved);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS,
                0.7F, 1.25F);
        player.displayClientMessage(Component.translatable("message.molta.drone_route_card.linked",
                saved.getX(), saved.getY(), saved.getZ()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return net.minecraft.world.InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) {
            return net.minecraft.world.InteractionResultHolder.success(stack);
        }
        boolean hadTarget = hasSavedTarget(stack);
        clearTarget(stack);
        if (hadTarget) {
            level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS,
                    0.5F, 0.8F);
        }
        player.displayClientMessage(Component.translatable(hadTarget
                ? "message.molta.drone_route_card.cleared" : "message.molta.drone_route_card.no_target"), true);
        return net.minecraft.world.InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        BlockPos saved = getSavedPos(stack);
        if (saved == null) {
            tooltipComponents.add(Component.translatable("tooltip.molta.drone_route_card.unset"));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.molta.drone_route_card.target",
                    saved.getX(), saved.getY(), saved.getZ()));
        }
    }
}
