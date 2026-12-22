package com.kuronami.molta.worldgen;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.BoreOreWeightLogic;
import com.kuronami.molta.logic.SubterraneanBoreLogic;
import com.kuronami.molta.logic.SubterraneanBoreLogic.WeightedOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.platform.MoltaPlatform;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Learns the overworld's ore distribution at server start: every
 * {@link OreFeature} placed feature of the overworld's biomes is read, its
 * target blocks are weighted by how often ore features place them, and each
 * ore block's real loot table is evaluated once with a virtual netherite
 * pickaxe (fortune 0), so ores that need a diamond tool or better still drop.
 * Only raw ore / gem drops enter the bore table; ingots, nuggets and storage
 * blocks are rejected by tag and name.
 */
public final class OreWorldgenScanner {
    private static final int MIN_DISCOVERED_ENTRIES = 3;
    /** Loot seeds tried per ore block before accepting an empty roll. */
    private static final int LOOT_ROLL_ATTEMPTS = 5;

    private static volatile List<WeightedOutput> scanned = List.of();

    private OreWorldgenScanner() {
    }

    /** The bore's output table: scanned worldgen ores, or the standard fallback before a scan. */
    public static List<WeightedOutput> weights() {
        List<WeightedOutput> current = scanned;
        return current.isEmpty() ? SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE : current;
    }

    public static void onServerStarted(MinecraftServer server) {
        try {
            scanned = scan(server);
        } catch (RuntimeException | LinkageError error) {
            Molta.LOGGER.warn("Ore worldgen scan failed; the bore falls back to the standard table", error);
            scanned = List.of();
        }
    }

    public static void onServerStopped() {
        scanned = List.of();
    }

    private static List<WeightedOutput> scan(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        Map<String, Integer> weights = new TreeMap<>();
        java.util.Set<Holder<PlacedFeature>> placedHolders = new java.util.LinkedHashSet<>();
        for (Holder<Biome> biome : overworld.getChunkSource().getGenerator().getBiomeSource().possibleBiomes()) {
            for (net.minecraft.core.HolderSet<PlacedFeature> step : biome.value().getGenerationSettings().features()) {
                for (Holder<PlacedFeature> placed : step) {
                    placedHolders.add(placed);
                }
            }
        }
        for (Holder<PlacedFeature> holder : placedHolders) {
            collectWeights(holder.value(), overworld, weights);
        }
        if (weights.size() < MIN_DISCOVERED_ENTRIES) {
            for (WeightedOutput fallback : SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE) {
                weights.putIfAbsent(fallback.itemId(), fallback.weight());
            }
        }
        weights = BoreOreWeightLogic.capGemWeights(weights);
        List<WeightedOutput> table = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
            table.add(new WeightedOutput(entry.getKey(), entry.getValue()));
        }
        Molta.LOGGER.info("Subterranean bore learned {} overworld ore drops from worldgen: {}",
                table.size(), weights.keySet());
        return List.copyOf(table);
    }

    /** Weights one placed feature's ore drops into the bore table. */
    private static void collectWeights(PlacedFeature placed, ServerLevel overworld, Map<String, Integer> weights) {
        MoltaOreCompat.forEachOreFeature(placed, (size, placements, targets) -> {
            // One vein places `size` ore blocks per placement: weight the drops by
            // vein size times the number of placements, not by a flat one.
            int featureWeight = BoreOreWeightLogic.safeMultiply(
                    Math.max(1, size), placements);
            for (BlockState state : targets) {
                if (!isOreBlock(state)) {
                    continue;
                }
                for (ItemStack drop : evaluateLoot(overworld, state)) {
                    if (!isAcceptableOreDrop(drop)) {
                        continue;
                    }
                    Identifier key = BuiltInRegistries.ITEM.getKey(drop.getItem());
                    weights.merge(key.toString(), featureWeight, Integer::sum);
                }
            }
        });
    }

    /** Ore blocks only: the common ore tag. A loot table alone does not make a block an ore. */
    public static boolean isOreBlock(BlockState state) {
        return state.is(MoltaPlatform.get().commonOresBlockTag());
    }

    private static List<ItemStack> evaluateLoot(ServerLevel level, BlockState state) {
        Optional<ResourceKey<LootTable>> key = state.getBlock().getLootTable();
        if (key.isEmpty()) {
            return List.of();
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key.get());
        if (table == LootTable.EMPTY) {
            return List.of();
        }
        ServerPlayer virtualMiner = MoltaPlatform.get().getFakePlayer(level, null);
        ItemStack virtualTool = new ItemStack(Items.NETHERITE_PICKAXE);
        virtualMiner.setItemInHand(InteractionHand.MAIN_HAND, virtualTool);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(BlockPos.ZERO))
                .withParameter(LootContextParams.TOOL, virtualTool)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, virtualMiner)
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .create(LootContextParamSets.BLOCK);
        try {
            // Chance-based drops can come back empty on one roll; retry a few
            // seeds so a real drop is not lost to an unlucky first roll.
            for (int attempt = 0; attempt < LOOT_ROLL_ATTEMPTS; attempt++) {
                List<ItemStack> drops = table.getRandomItems(params, RandomSource.create(attempt));
                if (!drops.isEmpty()) {
                    return drops;
                }
            }
            return List.of();
        } catch (RuntimeException error) {
            return List.of();
        }
    }

    /** Raw ore, gem or dust only: never an ingot, nugget or storage block. */
    static boolean isAcceptableOreDrop(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof BlockItem) {
            return false;
        }
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        String path = key.getPath();
        if (path.contains("ingot") || path.contains("nugget") || path.endsWith("_block")) {
            return false;
        }
        var holder = item.builtInRegistryHolder();
        for (var tag : holder.tags().toList()) {
            String tagPath = tag.location().getPath();
            if (tagPath.startsWith("ingots") || tagPath.startsWith("nuggets")
                    || tagPath.startsWith("storage_blocks")) {
                return false;
            }
        }
        return true;
    }
}
