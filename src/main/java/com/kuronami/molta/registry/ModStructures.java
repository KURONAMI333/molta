package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostPiece;
import com.kuronami.molta.worldgen.DwarvenSteamOutpostStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Molta.MODID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Molta.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<DwarvenSteamOutpostStructure>>
            DWARVEN_STEAM_OUTPOST = STRUCTURE_TYPES.register("dwarven_steam_outpost",
                    () -> (StructureType<DwarvenSteamOutpostStructure>) () -> DwarvenSteamOutpostStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> DWARVEN_STEAM_OUTPOST_PIECE =
            STRUCTURE_PIECES.register("dwarven_steam_outpost_piece",
                    () -> (StructurePieceType) (context, tag) ->
                            new DwarvenSteamOutpostPiece(context.structureTemplateManager(), tag));

    private ModStructures() {
    }

    public static void register(IEventBus modEventBus) {
        STRUCTURE_TYPES.register(modEventBus);
        STRUCTURE_PIECES.register(modEventBus);
    }
}
