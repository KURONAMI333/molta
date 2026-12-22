package com.kuronami.molta.worldgen;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModStructures;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.MoltenSpoutBlock;
import com.kuronami.molta.registry.block.MoltenTroughBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.blockentity.CastIronTankBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenSpoutBlockEntity;
import com.kuronami.molta.registry.blockentity.MoltenTroughBlockEntity;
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
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Map;

/**
 * Handcrafted 17x22x15 Dwarven Steam Forge Outpost loaded from the
 * {@code molta:dwarven_steam_outpost} NBT structure template. Adds a weathered
 * deepslate foundation skirt on sloped terrain and spawns a patrolling
 * Steam Golem guardian inside the hall.
 */
public class DwarvenSteamOutpostPiece extends TemplateStructurePiece {
    public static final ResourceLocation TEMPLATE_ID =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "dwarven_steam_outpost");
    public static final ResourceKey<LootTable> OUTPOST_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "chests/dwarven_steam_outpost"));

    private static final int MAX_SKIRT_DEPTH = 10;
    private static final BlockPos AUTOMATON_LOCAL_POS = new BlockPos(10, 2, 7);

    // Working lava-falls display on the hall's north wall (template-local):
    // upper lava tank -> trough -> spout pouring down into the lower trough.
    private static final BlockPos FALLS_TANK_LOCAL = new BlockPos(8, 5, 4);
    private static final BlockPos FALLS_UPPER_TROUGH_LOCAL = new BlockPos(9, 5, 4);
    private static final BlockPos FALLS_SPOUT_LOCAL = new BlockPos(10, 5, 4);
    private static final BlockPos FALLS_LOWER_TROUGH_LOCAL = new BlockPos(10, 2, 4);
    private static final BlockPos[] FALLS_SUPPORT_LOCALS = {
            new BlockPos(8, 2, 4), new BlockPos(8, 3, 4), new BlockPos(8, 4, 4),
            new BlockPos(9, 2, 4), new BlockPos(9, 3, 4), new BlockPos(9, 4, 4),
    };

    // Closed return loop on the falls' back wall (z-1): lower trough
    // EXTRACT -> riser -> upper tank NORMAL, so the seeded lava circulates
    // forever instead of filling (and stalling) the lower trough. The
    // riser stands at x=11: the template's brass sconce occupies (10, 4, 3).
    private static final BlockPos FALLS_RETURN_EXTRACT_LOCAL = new BlockPos(10, 2, 3);
    private static final BlockPos[] FALLS_RETURN_RISER_LOCALS = {
            new BlockPos(11, 2, 3), new BlockPos(11, 3, 3), new BlockPos(11, 4, 3),
            new BlockPos(11, 5, 3), new BlockPos(10, 5, 3), new BlockPos(9, 5, 3),
    };
    // The template already holds a pipe stub here; only its connections are set.
    private static final BlockPos FALLS_RETURN_FEED_LOCAL = new BlockPos(8, 5, 3);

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

        placeLavaFalls(level, box);

        // Spawn one dormant Steam Golem guardian inside the hall (strictly once via box guard).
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
            automaton.setDormant(true);
            automaton.setSteamMb(0);
            automaton.setPlayerCreated(false);
            automaton.setPersistenceRequired();
            level.addFreshEntityWithPassengers(automaton);
        }
    }

    private BlockPos toWorldPos(BlockPos local) {
        return StructureTemplate.transform(local, this.placeSettings.getMirror(),
                this.placeSettings.getRotation(), this.placeSettings.getRotationPivot())
                .offset(this.templatePosition);
    }

    private boolean placeIfAir(WorldGenLevel level, BoundingBox box, BlockPos local, BlockState state) {
        BlockPos worldPos = toWorldPos(local);
        if (!box.isInside(worldPos) || !level.getBlockState(worldPos).isAir()) {
            return false;
        }
        level.setBlock(worldPos, state, 18);
        return true;
    }

    private void placeForce(WorldGenLevel level, BoundingBox box, BlockPos local, BlockState state) {
        BlockPos worldPos = toWorldPos(local);
        if (box.isInside(worldPos)) {
            level.setBlock(worldPos, state, 18);
        }
    }

    private static BlockState returnPipeState(Map<Direction, PipeConnection> connections) {
        BlockState state = ModBlocks.CINDER_GOLD_FLUID_PIPE.get().defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(AbstractPipeBlock.property(dir),
                    connections.getOrDefault(dir, PipeConnection.NONE));
        }
        return AbstractPipeBlock.withComputedShape(state);
    }

    /** Builds the running lava-falls display: tank -> trough -> spout -> lower trough,
     * with a cinder-gold pipe return line (lava-rated) recycling the lower trough into
     * the upper tank. */
    private void placeLavaFalls(WorldGenLevel level, BoundingBox box) {
        Rotation rotation = this.placeSettings.getRotation();
        Direction east = rotation.rotate(Direction.EAST);
        Direction west = rotation.rotate(Direction.WEST);
        Direction south = rotation.rotate(Direction.SOUTH);
        Direction north = rotation.rotate(Direction.NORTH);

        BlockState support = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        for (BlockPos local : FALLS_SUPPORT_LOCALS) {
            placeIfAir(level, box, local, support);
        }

        if (placeIfAir(level, box, FALLS_TANK_LOCAL, ModBlocks.CAST_IRON_TANK.get().defaultBlockState())) {
            BlockPos tankPos = toWorldPos(FALLS_TANK_LOCAL);
            if (level.getBlockEntity(tankPos) instanceof CastIronTankBlockEntity tank) {
                tank.setContainedFluid(new MoltaFluidStack(Fluids.LAVA, 4_000));
            }
        }

        BlockState upperTrough = ModBlocks.MOLTEN_TROUGH.get().defaultBlockState()
                .setValue(MoltenTroughBlock.FLUID_VISUAL, MoltenTroughBlock.FluidVisual.LAVA)
                .setValue(MoltenTroughBlock.LIT, true)
                .setValue(MoltenTroughBlock.propertyFor(east), MoltenTroughBlock.TroughSide.OPEN)
                .setValue(MoltenTroughBlock.propertyFor(west), MoltenTroughBlock.TroughSide.OPEN);
        if (placeIfAir(level, box, FALLS_UPPER_TROUGH_LOCAL, upperTrough)) {
            BlockPos troughPos = toWorldPos(FALLS_UPPER_TROUGH_LOCAL);
            if (level.getBlockEntity(troughPos) instanceof MoltenTroughBlockEntity trough) {
                trough.getTank().fill(new MoltaFluidStack(Fluids.LAVA, 288), MoltaFluidHandler.FluidAction.EXECUTE);
            }
        }

        BlockState spout = ModBlocks.MOLTEN_SPOUT.get().defaultBlockState()
                .setValue(MoltenSpoutBlock.FACING, east);
        if (placeIfAir(level, box, FALLS_SPOUT_LOCAL, spout)) {
            BlockPos spoutPos = toWorldPos(FALLS_SPOUT_LOCAL);
            if (level.getBlockEntity(spoutPos) instanceof MoltenSpoutBlockEntity spoutEntity) {
                spoutEntity.getTank().fill(new MoltaFluidStack(Fluids.LAVA, 144), MoltaFluidHandler.FluidAction.EXECUTE);
            }
        }

        BlockState lowerTrough = ModBlocks.MOLTEN_TROUGH.get().defaultBlockState()
                .setValue(MoltenTroughBlock.FLUID_VISUAL, MoltenTroughBlock.FluidVisual.LAVA)
                .setValue(MoltenTroughBlock.LIT, true)
                .setValue(MoltenTroughBlock.propertyFor(east), MoltenTroughBlock.TroughSide.OPEN)
                .setValue(MoltenTroughBlock.propertyFor(north), MoltenTroughBlock.TroughSide.OPEN);
        if (placeIfAir(level, box, FALLS_LOWER_TROUGH_LOCAL, lowerTrough)) {
            BlockPos troughPos = toWorldPos(FALLS_LOWER_TROUGH_LOCAL);
            if (level.getBlockEntity(troughPos) instanceof MoltenTroughBlockEntity trough) {
                trough.getTank().fill(new MoltaFluidStack(Fluids.LAVA, 200), MoltaFluidHandler.FluidAction.EXECUTE);
            }
        }

        // Return line: extract from the lower trough's back face, step east
        // to the clear riser column, rise along the back wall, then feed
        // south into the upper tank.
        placeIfAir(level, box, FALLS_RETURN_EXTRACT_LOCAL, returnPipeState(Map.of(
                south, PipeConnection.EXTRACT,
                east, PipeConnection.NORMAL)));
        placeIfAir(level, box, FALLS_RETURN_RISER_LOCALS[0], returnPipeState(Map.of(
                west, PipeConnection.NORMAL,
                Direction.UP, PipeConnection.NORMAL)));
        placeIfAir(level, box, FALLS_RETURN_RISER_LOCALS[1], returnPipeState(Map.of(
                Direction.DOWN, PipeConnection.NORMAL,
                Direction.UP, PipeConnection.NORMAL)));
        placeIfAir(level, box, FALLS_RETURN_RISER_LOCALS[2], returnPipeState(Map.of(
                Direction.DOWN, PipeConnection.NORMAL,
                Direction.UP, PipeConnection.NORMAL)));
        placeIfAir(level, box, FALLS_RETURN_RISER_LOCALS[3], returnPipeState(Map.of(
                Direction.DOWN, PipeConnection.NORMAL,
                west, PipeConnection.NORMAL)));
        placeIfAir(level, box, FALLS_RETURN_RISER_LOCALS[4], returnPipeState(Map.of(
                east, PipeConnection.NORMAL,
                west, PipeConnection.NORMAL)));
        placeIfAir(level, box, FALLS_RETURN_RISER_LOCALS[5], returnPipeState(Map.of(
                east, PipeConnection.NORMAL,
                west, PipeConnection.NORMAL)));
        placeForce(level, box, FALLS_RETURN_FEED_LOCAL, returnPipeState(Map.of(
                east, PipeConnection.NORMAL,
                south, PipeConnection.NORMAL)));
    }
}
