package com.kuronami.molta.item;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.SteamGearLogic;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Seismic sonar hammer: a plain striking tool (no area mining, no smelting).
 * Right-click pings the ground for ore blocks ({@code c:ores}) within
 * {@link SteamGearLogic#SONAR_RADIUS} blocks and outlines the nearest 256
 * on the client's screen. Costs 400 mB and forces a 15 s cooldown.
 */
public class SeismicSonarHammerItem extends Item {

    public static final TagKey<Block> ORES_TAG = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("c", "ores"));

    public SeismicSonarHammerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<net.minecraft.world.item.ItemStack> use(Level level, Player player, InteractionHand hand) {
        net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return InteractionResultHolder.fail(stack);
        }
        boolean creative = player.getAbilities().instabuild;
        if (!creative && !SteamBacktankItem.consumeFromPlayer(player, SteamGearLogic.SONAR_COST_MB)) {
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(stack.getItem(), SteamGearLogic.SONAR_COOLDOWN_TICKS);
        MoltaSoundCues.playSonarPing(level, player.blockPosition(), SoundSource.PLAYERS, 0.6F, 1.0F);
        if (player instanceof ServerPlayer serverPlayer) {
            List<BlockPos> ores = collectOres(level, player.blockPosition());
            ModNetworking.sendSonarHighlight(serverPlayer, ores, SteamGearLogic.SONAR_HIGHLIGHT_TICKS);
        }
        player.swing(hand);
        return InteractionResultHolder.success(stack);
    }

    /** Ore blocks within the sonar radius, nearest first, capped at 256. */
    public static List<BlockPos> collectOres(Level level, BlockPos center) {
        int radius = SteamGearLogic.SONAR_RADIUS;
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (level.getBlockState(pos).is(ORES_TAG)) {
                found.add(pos.immutable());
            }
        }
        found.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(center)));
        return found.size() > 256 ? new ArrayList<>(found.subList(0, 256)) : found;
    }

}
