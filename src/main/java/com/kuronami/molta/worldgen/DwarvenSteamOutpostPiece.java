package com.kuronami.molta.worldgen;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Handcrafted 17x22x15 Dwarven Steam Forge Outpost loaded from the
 * {@code molta:dwarven_steam_outpost} NBT structure template. Adds a weathered
 * deepslate foundation skirt on sloped terrain and spawns a patrolling
 * Steam Automaton guardian inside the hall.
 */
public class DwarvenSteamOutpostPiece extends TemplateStructurePiece {
    public static final ResourceLocation TEMPLATE_ID =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "dwarven_steam_outpost");
    public static final ResourceKey<LootTable> OUTPOST_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "chests/dwarven_steam_outpost"));

    private static final int MAX_SKIRT_DEPTH = 10;
    private static final BlockPos AUTOMATON_LOCAL_POS = new BlockPos(10, 2, 7);

    public DwarvenSteamOutpostPiece(StructureTemplateManager manager, BlockPos origin, Rotation rotation) {
        super(ModStructures.DWARVEN_STEAM_OUTPOST_PIECE.get(), 0, manager, TEMPLATE_ID,
                TEMPLATE_ID.toString(), makeSettings(rotation), origin);
    }

    public DwarvenSteamOutpostPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructures.DWARVEN_STEAM_OUTPOST_PIECE.get(), tag, manager,
                id -> makeSettings(Rotation.valueOf(tag.getString("Rot"))));
    }

    private static StructurePlaceSettings makeSettings(Rotation rotation) {
        return new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(Mirror.NONE)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", this.placeSettings.getRotation().name());
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level,
            RandomSource random, BoundingBox box) {
        // Chest loot table is embedded directly in the NBT template.
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
        super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);

        // Extend weathered stone foundation columns beneath the template floor so hillsides never float.
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minX = Math.max(this.boundingBox.minX(), box.minX());
        int maxX = Math.min(this.boundingBox.maxX(), box.maxX());
        int minZ = Math.max(this.boundingBox.minZ(), box.minZ());
        int maxZ = Math.min(this.boundingBox.maxZ(), box.maxZ());
        int baseY = this.boundingBox.minY();

        for (int wx = minX; wx <= maxX; wx++) {
            for (int wz = minZ; wz <= maxZ; wz++) {
                cursor.set(wx, baseY, wz);
                BlockState floorBlock = level.getBlockState(cursor);
                if (floorBlock.isAir() || !floorBlock.isSolidRender(level, cursor)) {
                    continue;
                }
                cursor.move(Direction.DOWN);
                int depth = 0;
                while (depth < MAX_SKIRT_DEPTH && cursor.getY() > level.getMinBuildHeight()) {
                    BlockState below = level.getBlockState(cursor);
                    if (!below.isAir() && !below.canBeReplaced() && below.getFluidState().isEmpty()) {
                        break;
                    }
                    BlockState fill = ((wx + wz + depth) & 3) == 0
                            ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                            : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                    level.setBlock(cursor, fill, 2);
                    cursor.move(Direction.DOWN);
                    depth++;
                }
            }
        }

        // Spawn one patrolling Steam Automaton guardian inside the hall (strictly once via box guard).
        BlockPos spawnPos = StructureTemplate.transform(
                AUTOMATON_LOCAL_POS, this.placeSettings.getMirror(),
                this.placeSettings.getRotation(), this.placeSettings.getRotationPivot())
                .offset(this.templatePosition);
        if (MoltaConfig.dwarvenOutpostAutomatonEnabled()
                && box.isInside(spawnPos)
                && level.getBlockState(spawnPos).isAir()
                && level.getBlockState(spawnPos.above()).isAir()) {
            SteamAutomatonEntity automaton = new SteamAutomatonEntity(
                    ModEntities.STEAM_AUTOMATON.get(), level.getLevel());
            automaton.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
            automaton.setHomePos(spawnPos.immutable());
            automaton.setPlayerCreated(false);
            automaton.setPersistenceRequired();
            level.addFreshEntityWithPassengers(automaton);
        }
    }
}
