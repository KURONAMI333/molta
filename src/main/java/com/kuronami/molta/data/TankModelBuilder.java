package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;

import java.util.List;

/**
 * Generates strictly integer-unit, 1:1 explicit-UV multipart block models and
 * the 1x2 tall item model for {@link CastIronTankBlock} (Design 2: Slate/Copper,
 * slimmer 14x14 crown / 12x12 body, zero mid-height clamps).
 */
final class TankModelBuilder {
    private static final ResourceLocation BLOCK_PARENT =
            ResourceLocation.fromNamespaceAndPath("minecraft", "block/block");

    private TankModelBuilder() {
    }

    static void build(BlockModelProvider models, MultiPartBlockStateBuilder builder) {
        // --- TOP CORE (TOP=true, x=4..12, z=4..12) ---
        var topCore = base(models, "cast_iron_tank_top_core");
        boxExplicit(topCore, 0, 4, 11, 4, 12, 14, 12, "#frame");
        var hatCore = topCore.element().from(4, 14, 4).to(12, 16, 12);
        hatCore.face(Direction.UP).texture("#hat").uvs(4, 4, 12, 12).end();
        builder.part().modelFile(topCore).addModel()
                .condition(CastIronTankBlock.TOP, true).end();

        // --- BOTTOM CORE (BOTTOM=true, x=4..12, z=4..12) ---
        var botCore = base(models, "cast_iron_tank_bot_core");
        boxExplicit(botCore, 0, 4, 2, 4, 12, 5, 12, "#frame");
        boxExplicit(botCore, 0, 4, 5, 4, 12, 6, 12, "#dark");
        builder.part().modelFile(botCore).addModel()
                .condition(CastIronTankBlock.BOTTOM, true).end();

        // --- 4 EDGES (N=0, E=90, S=180, W=270 — world-baked, zero rotationY) ---
        record EdgeSpec(int rot, String tag, BooleanProperty face, BooleanProperty left, BooleanProperty right) {}
        List<EdgeSpec> edges = List.of(
                new EdgeSpec(0, "n", CastIronTankBlock.NORTH, CastIronTankBlock.WEST, CastIronTankBlock.EAST),
                new EdgeSpec(90, "e", CastIronTankBlock.EAST, CastIronTankBlock.NORTH, CastIronTankBlock.SOUTH),
                new EdgeSpec(180, "s", CastIronTankBlock.SOUTH, CastIronTankBlock.EAST, CastIronTankBlock.WEST),
                new EdgeSpec(270, "w", CastIronTankBlock.WEST, CastIronTankBlock.SOUTH, CastIronTankBlock.NORTH));

        for (EdgeSpec e : edges) {
            builder.part().modelFile(buildTopEdgeClosed(models, "cast_iron_tank_top_edge_c_" + e.tag(), e.rot())).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(e.face(), false).end();
            builder.part().modelFile(buildTopEdgeOpen(models, "cast_iron_tank_top_edge_o_" + e.tag(), e.rot())).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(e.face(), true).end();

            builder.part().modelFile(buildBotEdgeClosed(models, "cast_iron_tank_bot_edge_c_" + e.tag(), e.rot())).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(e.face(), false).end();
            builder.part().modelFile(buildBotEdgeOpen(models, "cast_iron_tank_bot_edge_o_" + e.tag(), e.rot())).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(e.face(), true).end();

            // Windowed glass panes (center 8px + left/right 4px seamless horizontal bridges)
            wireWalls(builder, e.face(), null, true,
                    buildWall(models, "cast_iron_tank_glass_c_" + e.tag() + "_single", e.rot(), true, true, true, 4, 12, 4, 12),
                    buildWall(models, "cast_iron_tank_glass_c_" + e.tag() + "_top", e.rot(), true, false, true, 4, 12, 4, 12),
                    buildWall(models, "cast_iron_tank_glass_c_" + e.tag() + "_middle", e.rot(), false, false, true, 4, 12, 4, 12),
                    buildWall(models, "cast_iron_tank_glass_c_" + e.tag() + "_bottom", e.rot(), false, true, true, 4, 12, 4, 12));
            wireWalls(builder, e.face(), e.left(), true,
                    buildWall(models, "cast_iron_tank_glass_l_" + e.tag() + "_single", e.rot(), true, true, true, 0, 4, 6, 10),
                    buildWall(models, "cast_iron_tank_glass_l_" + e.tag() + "_top", e.rot(), true, false, true, 0, 4, 6, 10),
                    buildWall(models, "cast_iron_tank_glass_l_" + e.tag() + "_middle", e.rot(), false, false, true, 0, 4, 6, 10),
                    buildWall(models, "cast_iron_tank_glass_l_" + e.tag() + "_bottom", e.rot(), false, true, true, 0, 4, 6, 10));
            wireWalls(builder, e.face(), e.right(), true,
                    buildWall(models, "cast_iron_tank_glass_r_" + e.tag() + "_single", e.rot(), true, true, true, 12, 16, 6, 10),
                    buildWall(models, "cast_iron_tank_glass_r_" + e.tag() + "_top", e.rot(), true, false, true, 12, 16, 6, 10),
                    buildWall(models, "cast_iron_tank_glass_r_" + e.tag() + "_middle", e.rot(), false, false, true, 12, 16, 6, 10),
                    buildWall(models, "cast_iron_tank_glass_r_" + e.tag() + "_bottom", e.rot(), false, true, true, 12, 16, 6, 10));

            // Hammer-closed forged iron walls
            wireWalls(builder, e.face(), null, false,
                    buildWall(models, "cast_iron_tank_closed_c_" + e.tag() + "_single", e.rot(), true, true, false, 4, 12, 4, 12),
                    buildWall(models, "cast_iron_tank_closed_c_" + e.tag() + "_top", e.rot(), true, false, false, 4, 12, 4, 12),
                    buildWall(models, "cast_iron_tank_closed_c_" + e.tag() + "_middle", e.rot(), false, false, false, 4, 12, 4, 12),
                    buildWall(models, "cast_iron_tank_closed_c_" + e.tag() + "_bottom", e.rot(), false, true, false, 4, 12, 4, 12));
            wireWalls(builder, e.face(), e.left(), false,
                    buildWall(models, "cast_iron_tank_closed_l_" + e.tag() + "_single", e.rot(), true, true, false, 0, 4, 0, 4),
                    buildWall(models, "cast_iron_tank_closed_l_" + e.tag() + "_top", e.rot(), true, false, false, 0, 4, 0, 4),
                    buildWall(models, "cast_iron_tank_closed_l_" + e.tag() + "_middle", e.rot(), false, false, false, 0, 4, 0, 4),
                    buildWall(models, "cast_iron_tank_closed_l_" + e.tag() + "_bottom", e.rot(), false, true, false, 0, 4, 0, 4));
            wireWalls(builder, e.face(), e.right(), false,
                    buildWall(models, "cast_iron_tank_closed_r_" + e.tag() + "_single", e.rot(), true, true, false, 12, 16, 12, 16),
                    buildWall(models, "cast_iron_tank_closed_r_" + e.tag() + "_top", e.rot(), true, false, false, 12, 16, 12, 16),
                    buildWall(models, "cast_iron_tank_closed_r_" + e.tag() + "_middle", e.rot(), false, false, false, 12, 16, 12, 16),
                    buildWall(models, "cast_iron_tank_closed_r_" + e.tag() + "_bottom", e.rot(), false, true, false, 12, 16, 12, 16));
        }

        // --- 4 CORNERS (NW=0, NE=90, SE=180, SW=270 — world-baked, zero rotationY) ---
        record CornerSpec(int rot, String tag, BooleanProperty d1, BooleanProperty d2) {}
        List<CornerSpec> corners = List.of(
                new CornerSpec(0, "nw", CastIronTankBlock.NORTH, CastIronTankBlock.WEST),
                new CornerSpec(90, "ne", CastIronTankBlock.EAST, CastIronTankBlock.NORTH),
                new CornerSpec(180, "se", CastIronTankBlock.SOUTH, CastIronTankBlock.EAST),
                new CornerSpec(270, "sw", CastIronTankBlock.WEST, CastIronTankBlock.SOUTH));

        for (CornerSpec c : corners) {
            builder.part().modelFile(buildTopCornerOuter(models, "cast_iron_tank_top_co_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), false).condition(c.d2(), false).end();
            builder.part().modelFile(buildTopCornerD1Open(models, "cast_iron_tank_top_cd1_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), true).condition(c.d2(), false).end();
            builder.part().modelFile(buildTopCornerD2Open(models, "cast_iron_tank_top_cd2_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), false).condition(c.d2(), true).end();
            builder.part().modelFile(buildTopCornerInner(models, "cast_iron_tank_top_ci_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.TOP, true).condition(c.d1(), true).condition(c.d2(), true).end();

            builder.part().modelFile(buildBotCornerOuter(models, "cast_iron_tank_bot_co_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), false).condition(c.d2(), false).end();
            builder.part().modelFile(buildBotCornerD1Open(models, "cast_iron_tank_bot_cd1_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), true).condition(c.d2(), false).end();
            builder.part().modelFile(buildBotCornerD2Open(models, "cast_iron_tank_bot_cd2_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), false).condition(c.d2(), true).end();
            builder.part().modelFile(buildBotCornerInner(models, "cast_iron_tank_bot_ci_" + c.tag(), c.rot())).addModel()
                    .condition(CastIronTankBlock.BOTTOM, true).condition(c.d1(), true).condition(c.d2(), true).end();

            // Straight continuous 12x12 corner pillars (zero mid-height orange clamps!)
            builder.part().modelFile(buildPillar(models, "cast_iron_tank_pillar_" + c.tag() + "_single", c.rot(), true, true)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, true).condition(CastIronTankBlock.BOTTOM, true).end();
            builder.part().modelFile(buildPillar(models, "cast_iron_tank_pillar_" + c.tag() + "_top", c.rot(), true, false)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, true).condition(CastIronTankBlock.BOTTOM, false).end();
            builder.part().modelFile(buildPillar(models, "cast_iron_tank_pillar_" + c.tag() + "_middle", c.rot(), false, false)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, false).condition(CastIronTankBlock.BOTTOM, false).end();
            builder.part().modelFile(buildPillar(models, "cast_iron_tank_pillar_" + c.tag() + "_bottom", c.rot(), false, true)).addModel()
                    .condition(c.d1(), false).condition(c.d2(), false)
                    .condition(CastIronTankBlock.TOP, false).condition(CastIronTankBlock.BOTTOM, true).end();
        }

        // Dedicated 1x2 tall sculptural item model (14x32x14)
        buildTallItemModel(models, "cast_iron_tank_item");
    }

    // ------------------------------------------------------------------
    // Top crown parts (y=11..16, integer 1:1 explicit UVs)
    // ------------------------------------------------------------------
    private static ModelFile buildTopEdgeClosed(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        // Crown core drum edge (8x3x2)
        boxExplicit(m, rot, 4, 11, 2, 12, 14, 4, "#frame");
        // Center aged-copper gear-tooth stud (4x2x1) with explicit 1:1 bolt-hole UV [4..8, 0..2]
        int[] sb = rotBox(rot, 6, 11, 1, 10, 13, 2);
        var stud = m.element().from(sb[0], sb[1], sb[2]).to(sb[3], sb[4], sb[5]);
        stud.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(4, 0, 8, 2).end();
        stud.face(rotDir(rot, Direction.UP)).texture("#stud").uvs(9, 0, 12, 1).end();
        stud.face(rotDir(rot, Direction.DOWN)).texture("#stud").uvs(9, 2, 12, 3).end();
        stud.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 0, 1, 2).end();
        stud.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(2, 0, 3, 2).end();
        // Thick 2px sculpted crown hat edge (8x2x1)
        int[] hb = rotBox(rot, 4, 14, 3, 12, 16, 4);
        var hat = m.element().from(hb[0], hb[1], hb[2]).to(hb[3], hb[4], hb[5]);
        hat.face(Direction.UP).texture("#hat").uvs(4, 3, 12, 4).end();
        hat.face(rotDir(rot, Direction.NORTH)).texture("#hat").uvs(4, 0, 12, 2).end();
        return m;
    }

    private static ModelFile buildTopEdgeOpen(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 4, 11, 0, 12, 14, 4, "#frame");
        int[] hb = rotBox(rot, 4, 14, 0, 12, 16, 4);
        var hat = m.element().from(hb[0], hb[1], hb[2]).to(hb[3], hb[4], hb[5]);
        hat.face(Direction.UP).texture("#frame").uvs(4, 0, 12, 4).end();
        return m;
    }

    private static ModelFile buildTopCornerOuter(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 2, 11, 2, 4, 14, 4, "#frame");
        // Corner L-wrap aged-copper crown tooth (west 3x2 + north 3x2, strictly non-overlapping!)
        int[] wb = rotBox(rot, 1, 11, 1, 2, 13, 4);
        var wTooth = m.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
        wTooth.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 0, 3, 2).end();
        wTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(0, 0, 1, 2).end();
        wTooth.face(rotDir(rot, Direction.SOUTH)).texture("#stud").uvs(2, 0, 3, 2).end();
        wTooth.face(Direction.UP).texture("#stud").uvs(9, 0, 10, 3).end();
        wTooth.face(Direction.DOWN).texture("#stud").uvs(9, 0, 10, 3).end();

        int[] nb = rotBox(rot, 2, 11, 1, 4, 13, 2);
        var nTooth = m.element().from(nb[0], nb[1], nb[2]).to(nb[3], nb[4], nb[5]);
        nTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(1, 0, 3, 2).end();
        nTooth.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(2, 0, 3, 2).end();
        nTooth.face(Direction.UP).texture("#stud").uvs(10, 0, 12, 1).end();
        nTooth.face(Direction.DOWN).texture("#stud").uvs(10, 0, 12, 1).end();

        // Thick 2px hat corner (1x2x1)
        int[] hb = rotBox(rot, 3, 14, 3, 4, 16, 4);
        var hat = m.element().from(hb[0], hb[1], hb[2]).to(hb[3], hb[4], hb[5]);
        hat.face(Direction.UP).texture("#hat").uvs(3, 3, 4, 4).end();
        hat.face(rotDir(rot, Direction.NORTH)).texture("#hat").uvs(3, 0, 4, 2).end();
        hat.face(rotDir(rot, Direction.WEST)).texture("#hat").uvs(3, 0, 4, 2).end();
        return m;
    }

    private static ModelFile buildTopCornerD1Open(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 2, 11, 0, 4, 14, 4, "#frame");
        int[] hb = rotBox(rot, 3, 14, 0, 4, 16, 4);
        var hat = m.element().from(hb[0], hb[1], hb[2]).to(hb[3], hb[4], hb[5]);
        hat.face(Direction.UP).texture("#hat").uvs(3, 4, 4, 8).end();
        hat.face(rotDir(rot, Direction.WEST)).texture("#hat").uvs(4, 0, 8, 2).end();
        return m;
    }

    private static ModelFile buildTopCornerD2Open(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 0, 11, 2, 4, 14, 4, "#frame");
        int[] hb = rotBox(rot, 0, 14, 3, 4, 16, 4);
        var hat = m.element().from(hb[0], hb[1], hb[2]).to(hb[3], hb[4], hb[5]);
        hat.face(Direction.UP).texture("#hat").uvs(4, 3, 8, 4).end();
        hat.face(rotDir(rot, Direction.NORTH)).texture("#hat").uvs(4, 0, 8, 2).end();
        return m;
    }

    private static ModelFile buildTopCornerInner(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 0, 11, 0, 4, 14, 4, "#frame");
        int[] hb = rotBox(rot, 0, 14, 0, 4, 16, 4);
        var hat = m.element().from(hb[0], hb[1], hb[2]).to(hb[3], hb[4], hb[5]);
        hat.face(Direction.UP).texture("#frame").uvs(0, 0, 4, 4).end();
        return m;
    }

    // ------------------------------------------------------------------
    // Heavy sculpted bottom base & splayed feet (y=0..6, integer 1:1 UVs)
    // ------------------------------------------------------------------
    private static ModelFile buildBotEdgeClosed(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        // Heavy ornate base drum face (8x3x2) with twin alcoves & center copper drain port @ [4..12, 13..16]
        int[] db = rotBox(rot, 4, 2, 2, 12, 5, 4);
        var drum = m.element().from(db[0], db[1], db[2]).to(db[3], db[4], db[5]);
        drum.face(rotDir(rot, Direction.NORTH)).texture("#base").uvs(4, 13, 12, 16).end();
        drum.face(Direction.DOWN).texture("#frame").uvs(4, 2, 12, 4).end();
        // Flared base cornice lip (8x1x3, y=5..6)
        boxExplicit(m, rot, 4, 5, 1, 12, 6, 4, "#dark");
        return m;
    }

    private static ModelFile buildBotEdgeOpen(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 4, 2, 0, 12, 5, 4, "#frame");
        boxExplicit(m, rot, 4, 5, 0, 12, 6, 4, "#dark");
        return m;
    }

    private static ModelFile buildBotCornerOuter(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        // Splayed outer foot: 2x1x2 aged-copper shoe + 2x1x2 dark slate ankle
        int[] sb = rotBox(rot, 1, 0, 1, 3, 1, 3);
        var shoe = m.element().from(sb[0], sb[1], sb[2]).to(sb[3], sb[4], sb[5]);
        shoe.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(0, 3, 2, 4).end();
        shoe.face(rotDir(rot, Direction.SOUTH)).texture("#stud").uvs(0, 3, 2, 4).end();
        shoe.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 3, 2, 4).end();
        shoe.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(0, 3, 2, 4).end();
        shoe.face(Direction.DOWN).texture("#stud").uvs(9, 0, 11, 2).end();
        boxExplicit(m, rot, 1, 1, 1, 3, 2, 3, "#dark");

        // Heavy base corner drum (2x3x2) + outer L-buttress (non-overlapping!)
        int[] db = rotBox(rot, 2, 2, 2, 4, 5, 4);
        var drum = m.element().from(db[0], db[1], db[2]).to(db[3], db[4], db[5]);
        drum.face(rotDir(rot, Direction.NORTH)).texture("#base").uvs(2, 13, 4, 16).end();
        drum.face(rotDir(rot, Direction.WEST)).texture("#base").uvs(2, 13, 4, 16).end();
        drum.face(Direction.DOWN).texture("#frame").uvs(2, 2, 4, 4).end();
        boxExplicit(m, rot, 1, 2, 1, 2, 5, 3, "#dark");
        boxExplicit(m, rot, 2, 2, 1, 3, 5, 2, "#dark");

        // Flared base cornice lip corner (3x1x3, y=5..6)
        boxExplicit(m, rot, 1, 5, 1, 4, 6, 4, "#dark");
        return m;
    }

    private static ModelFile buildBotCornerD1Open(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 2, 2, 0, 4, 5, 4, "#frame");
        boxExplicit(m, rot, 1, 5, 0, 4, 6, 4, "#dark");
        return m;
    }

    private static ModelFile buildBotCornerD2Open(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 0, 2, 2, 4, 5, 4, "#frame");
        boxExplicit(m, rot, 0, 5, 1, 4, 6, 4, "#dark");
        return m;
    }

    private static ModelFile buildBotCornerInner(BlockModelProvider models, String name, int rot) {
        var m = base(models, name);
        boxExplicit(m, rot, 0, 2, 0, 4, 5, 4, "#frame");
        boxExplicit(m, rot, 0, 5, 0, 4, 6, 4, "#dark");
        return m;
    }

    // ------------------------------------------------------------------
    // Body: clean continuous 12x12 pillars & recessed sight glass
    // ------------------------------------------------------------------
    private static ModelFile buildPillar(BlockModelProvider models, String name, int rot,
            boolean hasTop, boolean hasBottom) {
        var m = base(models, name);
        int yMin = hasBottom ? 6 : 0;
        int yMax = hasTop ? 11 : 16;
        int v0 = 16 - yMax;
        int v1 = 16 - yMin;

        int[] pb = rotBox(rot, 2, yMin, 2, 4, yMax, 4);
        var col = m.element().from(pb[0], pb[1], pb[2]).to(pb[3], pb[4], pb[5]);
        col.face(rotDir(rot, Direction.NORTH)).texture("#frame").uvs(0, v0, 2, v1).end();
        col.face(rotDir(rot, Direction.SOUTH)).texture("#frame").uvs(14, v0, 16, v1).end();
        col.face(rotDir(rot, Direction.WEST)).texture("#frame").uvs(0, v0, 2, v1).end();
        col.face(rotDir(rot, Direction.EAST)).texture("#frame").uvs(14, v0, 16, v1).end();
        return m;
    }

    private static ModelFile buildWall(BlockModelProvider models, String name, int rot,
            boolean hasTop, boolean hasBottom, boolean windowed, int x0, int x1, int u0, int u1) {
        String glassTex = (hasTop && hasBottom) ? "cast_iron_tank_glass_single"
                : hasTop ? "cast_iron_tank_glass_top"
                : hasBottom ? "cast_iron_tank_glass_bottom"
                : "cast_iron_tank_glass_middle";
        var m = base(models, name);
        int yMin = hasBottom ? 6 : 0;
        int yMax = hasTop ? 11 : 16;
        int v0 = 16 - yMax;
        int v1 = 16 - yMin;

        Direction outDir = rotDir(rot, Direction.NORTH);
        Direction inDir = rotDir(rot, Direction.SOUTH);
        int[] wb = rotBox(rot, x0, yMin, 2, x1, yMax, 3);
        if (windowed) {
            m.renderType("cutout").texture("glass", tex(glassTex));
            var pane = m.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
            pane.face(outDir).texture("#glass").uvs(u0, v0, u1, v1).end();
            pane.face(inDir).texture("#glass").uvs(u0, v0, u1, v1).end();
        } else {
            var wall = m.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
            wall.face(outDir).texture("#closed").uvs(x0, v0, x1, v1).end();
            wall.face(inDir).texture("#closed").uvs(x0, v0, x1, v1).end();
        }
        return m;
    }

    private static void wireWalls(MultiPartBlockStateBuilder builder, BooleanProperty face,
            BooleanProperty sideOpen, boolean windowed,
            ModelFile single, ModelFile top, ModelFile mid, ModelFile bot) {
        ModelFile[] arr = {single, top, mid, bot};
        boolean[][] flags = {{true, true}, {true, false}, {false, false}, {false, true}};
        for (int i = 0; i < 4; i++) {
            var part = builder.part().modelFile(arr[i]).addModel()
                    .condition(face, false)
                    .condition(CastIronTankBlock.WINDOW, windowed)
                    .condition(CastIronTankBlock.TOP, flags[i][0])
                    .condition(CastIronTankBlock.BOTTOM, flags[i][1]);
            if (sideOpen != null) {
                part.condition(sideOpen, true);
            }
            part.end();
        }
    }

    // ------------------------------------------------------------------
    // Dedicated 1x2 tall sculptural item model (14x32x14, y=0..32)
    // ------------------------------------------------------------------
    private static void buildTallItemModel(BlockModelProvider models, String name) {
        var m = base(models, name)
                .renderType("cutout")
                .texture("glass_top", tex("cast_iron_tank_glass_top"))
                .texture("glass_bot", tex("cast_iron_tank_glass_bottom"));

        // 1. Heavy sculpted base (y=0..6)
        for (int rot : new int[] {0, 90, 180, 270}) {
            int[] sb = rotBox(rot, 1, 0, 1, 3, 1, 3);
            var shoe = m.element().from(sb[0], sb[1], sb[2]).to(sb[3], sb[4], sb[5]);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                shoe.face(d).texture("#stud").uvs(0, 3, 2, 4).end();
            }
            shoe.face(Direction.DOWN).texture("#stud").uvs(9, 0, 11, 2).end();
            boxExplicit(m, rot, 1, 1, 1, 3, 2, 3, "#dark");
            boxExplicit(m, rot, 1, 2, 1, 2, 5, 3, "#dark");
            boxExplicit(m, rot, 2, 2, 1, 3, 5, 2, "#dark");
        }
        var baseDrum = m.element().from(2, 2, 2).to(14, 5, 14);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            baseDrum.face(d).texture("#base").uvs(2, 13, 14, 16).end();
        }
        baseDrum.face(Direction.DOWN).texture("#frame").uvs(2, 2, 14, 14).end();
        boxExplicit(m, 0, 1, 5, 1, 15, 6, 15, "#dark");

        // 2. Slimmer 12x12 straight continuous pillars (y=6..27, zero mid clamps!)
        for (int rot : new int[] {0, 90, 180, 270}) {
            int[] pb1 = rotBox(rot, 2, 6, 2, 4, 16, 4);
            var p1 = m.element().from(pb1[0], pb1[1], pb1[2]).to(pb1[3], pb1[4], pb1[5]);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                p1.face(d).texture("#frame").uvs(0, 0, 2, 10).end();
            }
            int[] pb2 = rotBox(rot, 2, 16, 2, 4, 27, 4);
            var p2 = m.element().from(pb2[0], pb2[1], pb2[2]).to(pb2[3], pb2[4], pb2[5]);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                p2.face(d).texture("#frame").uvs(0, 5, 2, 16).end();
            }
            // Lower & upper glass panes (12x12 chamber, seamless across y=16!)
            int[] gb = rotBox(rot, 4, 6, 2, 12, 16, 3);
            var g1 = m.element().from(gb[0], gb[1], gb[2]).to(gb[3], gb[4], gb[5]);
            g1.face(rotDir(rot, Direction.NORTH)).texture("#glass_bot").uvs(4, 0, 12, 10).end();
            g1.face(rotDir(rot, Direction.SOUTH)).texture("#glass_bot").uvs(4, 0, 12, 10).end();

            int[] gt = rotBox(rot, 4, 16, 2, 12, 27, 3);
            var g2 = m.element().from(gt[0], gt[1], gt[2]).to(gt[3], gt[4], gt[5]);
            g2.face(rotDir(rot, Direction.NORTH)).texture("#glass_top").uvs(4, 5, 12, 16).end();
            g2.face(rotDir(rot, Direction.SOUTH)).texture("#glass_top").uvs(4, 5, 12, 16).end();
        }

        // 3. Sculpted gear-tooth crown + thick 2px hat (y=27..32)
        boxExplicit(m, 0, 2, 27, 2, 14, 30, 14, "#frame");
        for (int rot : new int[] {0, 90, 180, 270}) {
            int[] wb = rotBox(rot, 1, 27, 1, 2, 29, 4);
            var wTooth = m.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
            wTooth.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 0, 3, 2).end();
            wTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(0, 0, 1, 2).end();
            wTooth.face(rotDir(rot, Direction.SOUTH)).texture("#stud").uvs(2, 0, 3, 2).end();
            wTooth.face(Direction.UP).texture("#stud").uvs(9, 0, 10, 3).end();
            wTooth.face(Direction.DOWN).texture("#stud").uvs(9, 0, 10, 3).end();

            int[] nb = rotBox(rot, 2, 27, 1, 4, 29, 2);
            var nTooth = m.element().from(nb[0], nb[1], nb[2]).to(nb[3], nb[4], nb[5]);
            nTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(1, 0, 3, 2).end();
            nTooth.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(2, 0, 3, 2).end();
            nTooth.face(Direction.UP).texture("#stud").uvs(10, 0, 12, 1).end();
            nTooth.face(Direction.DOWN).texture("#stud").uvs(10, 0, 12, 1).end();

            int[] mb = rotBox(rot, 6, 27, 1, 10, 29, 2);
            var mTooth = m.element().from(mb[0], mb[1], mb[2]).to(mb[3], mb[4], mb[5]);
            mTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(4, 0, 8, 2).end();
            mTooth.face(Direction.UP).texture("#stud").uvs(9, 0, 12, 1).end();
            mTooth.face(Direction.DOWN).texture("#stud").uvs(9, 2, 12, 3).end();
            mTooth.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 0, 1, 2).end();
            mTooth.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(2, 0, 3, 2).end();
        }
        var hat = m.element().from(3, 30, 3).to(13, 32, 13);
        hat.face(Direction.UP).texture("#hat").uvs(3, 3, 13, 13).end();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            hat.face(d).texture("#hat").uvs(3, 0, 13, 2).end();
        }

        // Display transforms scaled cleanly for the 14x32x14 1x2 tall silhouette
        m.transforms()
                .transform(ItemDisplayContext.GUI)
                .rotation(30, 225, 0)
                .translation(0, -3.5F, 0)
                .scale(0.42F, 0.42F, 0.42F)
                .end()
                .transform(ItemDisplayContext.GROUND)
                .translation(0, 1.5F, 0)
                .scale(0.22F, 0.22F, 0.22F)
                .end()
                .transform(ItemDisplayContext.FIXED)
                .translation(0, -3.5F, 0)
                .scale(0.42F, 0.42F, 0.42F)
                .end()
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                .rotation(75, 45, 0)
                .translation(0, 1.5F, 0)
                .scale(0.28F, 0.28F, 0.28F)
                .end()
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                .rotation(75, 45, 0)
                .translation(0, 1.5F, 0)
                .scale(0.28F, 0.28F, 0.28F)
                .end()
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                .rotation(0, 45, 0)
                .translation(0, -1.0F, 0)
                .scale(0.30F, 0.30F, 0.30F)
                .end()
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                .rotation(0, 225, 0)
                .translation(0, -1.0F, 0)
                .scale(0.30F, 0.30F, 0.30F)
                .end();
    }

    // ------------------------------------------------------------------
    // Explicit 1:1 UV integer-box helpers
    // ------------------------------------------------------------------
    private static BlockModelBuilder base(BlockModelProvider models, String name) {
        return models.withExistingParent(name, BLOCK_PARENT)
                .texture("particle", tex("cast_iron_tank_frame"))
                .texture("frame", tex("cast_iron_tank_frame"))
                .texture("dark", tex("cast_iron_tank_dark"))
                .texture("stud", tex("cast_iron_tank_stud"))
                .texture("hat", tex("cast_iron_tank_hat"))
                .texture("base", tex("cast_iron_tank_base"))
                .texture("closed", tex("cast_iron_tank_side_closed"));
    }

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "block/" + name);
    }

    /** Adds an integer box with explicit 1:1 world-aligned UVs on all 6 faces (zero auto-UV stretching). */
    private static void boxExplicit(BlockModelBuilder m, int rot,
            int x0, int y0, int z0, int x1, int y1, int z1, String texKey) {
        int[] b = rotBox(rot, x0, y0, z0, x1, y1, z1);
        int bx0 = b[0], by0 = b[1], bz0 = b[2], bx1 = b[3], by1 = b[4], bz1 = b[5];
        int w = bx1 - bx0;
        int h = by1 - by0;
        int d = bz1 - bz0;
        int uX0 = Math.max(0, Math.min(16 - w, bx0));
        int uZ0 = Math.max(0, Math.min(16 - d, bz0));
        int vY0 = Math.max(0, Math.min(16 - h, 16 - (by1 % 16 == 0 ? 16 : by1 % 16)));
        var el = m.element().from(bx0, by0, bz0).to(bx1, by1, bz1);
        el.face(Direction.NORTH).texture(texKey).uvs(uX0, vY0, uX0 + w, vY0 + h).end();
        el.face(Direction.SOUTH).texture(texKey).uvs(uX0, vY0, uX0 + w, vY0 + h).end();
        el.face(Direction.WEST).texture(texKey).uvs(uZ0, vY0, uZ0 + d, vY0 + h).end();
        el.face(Direction.EAST).texture(texKey).uvs(uZ0, vY0, uZ0 + d, vY0 + h).end();
        el.face(Direction.UP).texture(texKey).uvs(uX0, uZ0, uX0 + w, uZ0 + d).end();
        el.face(Direction.DOWN).texture(texKey).uvs(uX0, uZ0, uX0 + w, uZ0 + d).end();
    }

    private static int[] rotBox(int rot, int x0, int y0, int z0, int x1, int y1, int z1) {
        return switch (rot) {
            case 90 -> new int[] {16 - z1, y0, x0, 16 - z0, y1, x1};
            case 180 -> new int[] {16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0};
            case 270 -> new int[] {z0, y0, 16 - x1, z1, y1, 16 - x0};
            default -> new int[] {x0, y0, z0, x1, y1, z1};
        };
    }

    private static Direction rotDir(int rot, Direction d) {
        if (d.getAxis() == Direction.Axis.Y) {
            return d;
        }
        return switch (rot) {
            case 90 -> d.getClockWise();
            case 180 -> d.getOpposite();
            case 270 -> d.getCounterClockWise();
            default -> d;
        };
    }
}
