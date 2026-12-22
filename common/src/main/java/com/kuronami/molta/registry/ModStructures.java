package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostPiece;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostStructure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class ModStructures {
    public static final MoltaRegistry<StructureType<?>> STRUCTURE_TYPES =
            MoltaRegistry.create(Molta.MODID);
    public static final MoltaRegistry<StructurePieceType> STRUCTURE_PIECES =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<StructureType<DwarvenSteamOutpostStructure>> DWARVEN_STEAM_OUTPOST =
            STRUCTURE_TYPES.register("dwarven_steam_outpost",
                    () -> (StructureType<DwarvenSteamOutpostStructure>) () -> DwarvenSteamOutpostStructure.CODEC);

    public static final MoltaReg<StructurePieceType> DWARVEN_STEAM_OUTPOST_PIECE =
            STRUCTURE_PIECES.register("dwarven_steam_outpost_piece",
                    () -> (StructurePieceType) (context, tag) ->
                            new DwarvenSteamOutpostPiece(context.structureTemplateManager(), tag));

    private ModStructures() {
    }

    public static void registerAllTypes(MoltaRegistrar<StructureType<?>> registrar) {
        STRUCTURE_TYPES.registerAll(registrar);
    }

    public static void registerAllPieces(MoltaRegistrar<StructurePieceType> registrar) {
        STRUCTURE_PIECES.registerAll(registrar);
    }
}
