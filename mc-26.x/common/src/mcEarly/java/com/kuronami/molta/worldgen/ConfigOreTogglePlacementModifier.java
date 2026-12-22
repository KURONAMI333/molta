package com.kuronami.molta.worldgen;

import com.kuronami.molta.config.MoltaConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;

/**
 * 26.1.2/26.2 shape: {@link PlacementFilter} is an abstract class, so the
 * modifier extends it and overrides the protected hook.
 *
 * <p>Datapacks invoke it as {@code {"type": "molta:config_ore_toggle", "ore": "tin"}}
 * (or {@code "lead"}) at the head of a placed feature's placement list.
 */
public final class ConfigOreTogglePlacementModifier extends PlacementFilter {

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
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        return isEnabled(ore);
    }

    @Override
    public net.minecraft.world.level.levelgen.placement.PlacementModifierType<?> type() {
        return net.minecraft.core.registries.BuiltInRegistries.PLACEMENT_MODIFIER_TYPE.getValue(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("molta", "config_ore_toggle"));
    }
}
