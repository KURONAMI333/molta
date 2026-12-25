package com.kuronami.molta.worldgen;

import com.kuronami.molta.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Surface-only dwarven steam forge outpost (handcrafted 17x22x15 NBT template).
 * New-world generation is disabled; the type remains registered for existing worlds.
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
        // New-generation of the dwarven steam outpost is disabled. The structure and its
        // piece classes stay registered so existing worlds that already contain the outpost
        // keep loading, and the existing GameTest keeps compiling.
        return Optional.empty();
    }
}
