package com.kuronami.molta.worldgen;

import com.kuronami.molta.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Surface-only dwarven steam forge outpost (handcrafted 17x22x15 NBT template).
 * Anchored on the world surface at chunk center and skipped below sea level
 * so it only ever generates above ground.
 */
public class DwarvenSteamOutpostStructure extends Structure {
    public static final MapCodec<DwarvenSteamOutpostStructure> CODEC =
            simpleCodec(DwarvenSteamOutpostStructure::new);

    public DwarvenSteamOutpostStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.DWARVEN_STEAM_OUTPOST.get();
    }

    @Override
    protected Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int centerX = chunkPos.getMiddleBlockX();
        int centerZ = chunkPos.getMiddleBlockZ();
        int surfaceY = context.chunkGenerator().getFirstOccupiedHeight(
                centerX, centerZ, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        int oceanFloorY = context.chunkGenerator().getFirstOccupiedHeight(
                centerX, centerZ, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        // Dry surface only: never generate under water, on lakes/rivers, or underground.
        if (oceanFloorY < context.chunkGenerator().getSeaLevel() || surfaceY > oceanFloorY) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(centerX - 8, surfaceY - 1, centerZ - 7);
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder -> {
            Rotation rotation = Rotation.getRandom(context.random());
            builder.addPiece(new DwarvenSteamOutpostPiece(
                    context.structureTemplateManager(), origin, rotation));
        });
    }
}
