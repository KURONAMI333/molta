package com.kuronami.molta.worldgen;

import com.kuronami.molta.config.MoltaConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.stream.Stream;

/**
 * Placement gate for the mod's ores: passes the position through while the
 * matching server-config toggle is on and drops it otherwise.
 *
 * <p>Datapacks invoke it as {@code {"type": "molta:config_ore_toggle", "ore": "tin"}}
 * (or {@code "lead"}) at the head of a placed feature's placement list.
 */
public final class ConfigOreTogglePlacementModifier extends PlacementModifier {

    public static final String TIN = "tin";
    public static final String LEAD = "lead";

    public static final MapCodec<ConfigOreTogglePlacementModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.STRING.fieldOf("ore").forGetter(modifier -> modifier.ore))
                    .apply(instance, ConfigOreTogglePlacementModifier::new));

    private final String ore;

    public ConfigOreTogglePlacementModifier(String ore) {
        this.ore = ore;
    }

    public String ore() {
        return ore;
    }

    /** Whether worldgen for this ore is enabled in the server config. Unknown ores stay enabled. */
    public static boolean isEnabled(String ore) {
        return switch (ore) {
            case TIN -> MoltaConfig.tinOreEnabled();
            case LEAD -> MoltaConfig.leadOreEnabled();
            default -> true;
        };
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        return isEnabled(ore) ? Stream.of(pos) : Stream.empty();
    }

    @Override
    public PlacementModifierType<?> type() {
        return ModWorldgen.CONFIG_ORE_TOGGLE.get();
    }
}
