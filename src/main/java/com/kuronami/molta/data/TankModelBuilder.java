package com.kuronami.molta.data;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.block.CastIronTankBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;

/**
 * Generates strictly integer-unit, 1:1 explicit-UV block models for
 * {@link CastIronTankBlock} (Design 2: Slate/Copper, slimmer 14x14 crown /
 * 12x12 body, zero mid-height clamps) as a multipart: four frame pillars,
 * a sculpted base, a crown, and per-side walls that disappear when the
 * neighbouring cell is another tank block. Any 1x1..3x3x16 cuboid therefore
 * shows a clean outer shell with no internal walls.
 */
final class TankModelBuilder {
    private static final ResourceLocation BLOCK_PARENT =
            ResourceLocation.fromNamespaceAndPath("minecraft", "block/block");

    private TankModelBuilder() {
    }

    static void build(BlockModelProvider models, MultiPartBlockStateBuilder builder) {
        ModelFile base = buildBase(models);
        ModelFile crown = buildCrown(models);

        builder.part().modelFile(base).addModel()
                .condition(CastIronTankBlock.BOTTOM, true);
        builder.part().modelFile(crown).addModel()
                .condition(CastIronTankBlock.TOP, true);
        // One pillar model per outer corner, drawn only where both walls of that
        // corner exist: a 1x1 tank still shows all four, while the inner grid of
        // a 2x2/3x3 tank disappears and leaves one big glass tank.
        for (BuildVariant variant : BuildVariant.values()) {
            for (PillarCorner corner : PillarCorner.values()) {
                ModelFile pillar = buildPillar(models, variant, corner);
                builder.part().modelFile(pillar).addModel()
                        .condition(CastIronTankBlock.TOP, variant.top)
                        .condition(CastIronTankBlock.BOTTOM, variant.bottom)
                        .condition(CastIronTankBlock.wallProperty(corner.sideA), true)
                        .condition(CastIronTankBlock.wallProperty(corner.sideB), true);
            }
        }

        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        java.util.Map<String, ModelFile> wallModels = new java.util.HashMap<>();
        for (int i = 0; i < sides.length; i++) {
            Direction side = sides[i];
            // The model's x=0 end lands on the counter-clockwise neighbour side
            // and its x=16 end on the clockwise one after the y rotation.
            Direction startSide = sides[(i + 3) % 4];
            Direction endSide = sides[(i + 1) % 4];
            int rotation = i * 90;
            var wall = CastIronTankBlock.wallProperty(side);
            for (boolean window : new boolean[] {true, false}) {
                for (BuildVariant variant : BuildVariant.values()) {
                    for (boolean startPillar : new boolean[] {true, false}) {
                        for (boolean endPillar : new boolean[] {true, false}) {
                            String modelName = "cast_iron_tank_wall_" + variant.name + "_"
                                    + (window ? "open" : "closed")
                                    + (startPillar ? "_sp" : "_sf")
                                    + (endPillar ? "_ep" : "_ef");
                            ModelFile model = wallModels.computeIfAbsent(modelName,
                                    key -> buildWall(models, key, variant, window, startPillar, endPillar));
                            builder.part().modelFile(model).rotationY(rotation).addModel()
                                    .condition(wall, true)
                                    .condition(CastIronTankBlock.WINDOW, window)
                                    .condition(CastIronTankBlock.TOP, variant.top)
                                    .condition(CastIronTankBlock.BOTTOM, variant.bottom)
                                    .condition(CastIronTankBlock.wallProperty(startSide), startPillar)
                                    .condition(CastIronTankBlock.wallProperty(endSide), endPillar);
                        }
                    }
                }
            }
        }

        buildTallItemModel(models, "cast_iron_tank_item");
    }

    /**
     * The four outer corners of a cell with the y rotation that puts the
     * pillar there, plus the two walls that must both exist for it to show.
     */
    private enum PillarCorner {
        NW("nw", 0, Direction.NORTH, Direction.WEST),
        NE("ne", 90, Direction.NORTH, Direction.EAST),
        SE("se", 180, Direction.SOUTH, Direction.EAST),
        SW("sw", 270, Direction.SOUTH, Direction.WEST);

        final String name;
        final int rotation;
        final Direction sideA;
        final Direction sideB;

        PillarCorner(String name, int rotation, Direction sideA, Direction sideB) {
            this.name = name;
            this.rotation = rotation;
            this.sideA = sideA;
            this.sideB = sideB;
        }
    }

    private enum BuildVariant {
        FULL("full", true, true, 6, 11),
        TOP("top", true, false, 0, 11),
        BOTTOM("bottom", false, true, 6, 16),
        MID("mid", false, false, 0, 16);

        final String name;
        final boolean top;
        final boolean bottom;
        final int yMin;
        final int yMax;

        BuildVariant(String name, boolean top, boolean bottom, int yMin, int yMax) {
            this.name = name;
            this.top = top;
            this.bottom = bottom;
            this.yMin = yMin;
            this.yMax = yMax;
        }
    }

    private static ModelFile buildWall(BlockModelProvider models, String name, BuildVariant variant,
            boolean window, boolean startPillar, boolean endPillar) {
        var m = base(models, name);
        if (window) {
            String glassTex = (variant.top && variant.bottom) ? "cast_iron_tank_glass_single"
                    : variant.top ? "cast_iron_tank_glass_top"
                    : variant.bottom ? "cast_iron_tank_glass_bottom"
                    : "cast_iron_tank_glass_middle";
            m.renderType("cutout").texture("glass", tex(glassTex));
        }
        int v0 = 16 - variant.yMax;
        int v1 = 16 - variant.yMin;
        String texKey = window ? "#glass" : "#closed";
        // The wall runs around the 2 px corner pillars: 0..2, 4..12, 14..16 so
        // no element ever overlaps a pillar face. Where no pillar is drawn the
        // neighbouring spans merge into a continuous wall. Only the outer and
        // inner faces exist: side slivers would z-fight between cells.
        int[][] spans = startPillar && endPillar
                ? new int[][] {{0, 2}, {4, 12}, {14, 16}}
                : startPillar
                        ? new int[][] {{0, 2}, {4, 16}}
                        : endPillar
                                ? new int[][] {{0, 12}, {14, 16}}
                                : new int[][] {{0, 16}};
        for (int[] span : spans) {
            var wall = m.element().from(span[0], variant.yMin, 2).to(span[1], variant.yMax, 3);
            wall.face(Direction.NORTH).texture(texKey).uvs(span[0], v0, span[1], v1).end();
            wall.face(Direction.SOUTH).texture(texKey).uvs(span[0], v0, span[1], v1).end();
        }
        return m;
    }

    private static ModelFile buildPillar(BlockModelProvider models, BuildVariant variant,
            PillarCorner corner) {
        var m = base(models, "cast_iron_tank_pillars_" + corner.name + "_" + variant.name);
        int v0 = 16 - variant.yMax;
        int v1 = 16 - variant.yMin;
        int rot = corner.rotation;
        int[] pb = rotBox(rot, 2, variant.yMin, 2, 4, variant.yMax, 4);
        var col = m.element().from(pb[0], pb[1], pb[2]).to(pb[3], pb[4], pb[5]);
        col.face(rotDir(rot, Direction.NORTH)).texture("#frame").uvs(0, v0, 2, v1).end();
        col.face(rotDir(rot, Direction.SOUTH)).texture("#frame").uvs(14, v0, 16, v1).end();
        col.face(rotDir(rot, Direction.WEST)).texture("#frame").uvs(0, v0, 2, v1).end();
        col.face(rotDir(rot, Direction.EAST)).texture("#frame").uvs(14, v0, 16, v1).end();
        return m;
    }

    private static ModelFile buildBase(BlockModelProvider models) {
        var m = base(models, "cast_iron_tank_base");
        addBase(m, 0);
        return m;
    }

    private static ModelFile buildCrown(BlockModelProvider models) {
        var m = base(models, "cast_iron_tank_crown");
        addCrown(m, 11);
        return m;
    }

    private static void buildTallItemModel(BlockModelProvider models, String name) {
        var m = base(models, name)
                .renderType("cutout")
                .texture("glass_top", tex("cast_iron_tank_glass_top"))
                .texture("glass_bot", tex("cast_iron_tank_glass_bottom"));

        addBase(m, 0);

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

            int[] gb = rotBox(rot, 4, 6, 2, 12, 16, 3);
            var g1 = m.element().from(gb[0], gb[1], gb[2]).to(gb[3], gb[4], gb[5]);
            g1.face(rotDir(rot, Direction.NORTH)).texture("#glass_bot").uvs(4, 0, 12, 10).end();
            g1.face(rotDir(rot, Direction.SOUTH)).texture("#glass_bot").uvs(4, 0, 12, 10).end();

            int[] gt = rotBox(rot, 4, 16, 2, 12, 27, 3);
            var g2 = m.element().from(gt[0], gt[1], gt[2]).to(gt[3], gt[4], gt[5]);
            g2.face(rotDir(rot, Direction.NORTH)).texture("#glass_top").uvs(4, 5, 12, 16).end();
            g2.face(rotDir(rot, Direction.SOUTH)).texture("#glass_top").uvs(4, 5, 12, 16).end();
        }

        addCrown(m, 27);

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

    /** Heavy sculpted base & 4 outward-splayed feet occupying yBase..yBase+6. */
    private static void addBase(BlockModelBuilder m, int yBase) {
        for (int rot : new int[] {0, 90, 180, 270}) {
            int[] sb = rotBox(rot, 1, yBase, 1, 3, yBase + 1, 3);
            var shoe = m.element().from(sb[0], sb[1], sb[2]).to(sb[3], sb[4], sb[5]);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                shoe.face(d).texture("#stud").uvs(0, 3, 2, 4).end();
            }
            shoe.face(Direction.DOWN).texture("#stud").uvs(9, 0, 11, 2).end();
            boxExplicit(m, rot, 1, yBase + 1, 1, 3, yBase + 2, 3, "#dark");
            boxExplicit(m, rot, 1, yBase + 2, 1, 2, yBase + 5, 3, "#dark");
            boxExplicit(m, rot, 2, yBase + 2, 1, 3, yBase + 5, 2, "#dark");
        }
        var baseDrum = m.element().from(2, yBase + 2, 2).to(14, yBase + 5, 14);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            baseDrum.face(d).texture("#base").uvs(2, 13, 14, 16).end();
        }
        baseDrum.face(Direction.DOWN).texture("#frame").uvs(2, 2, 14, 14).end();
        boxExplicit(m, 0, 1, yBase + 5, 1, 15, yBase + 6, 15, "#dark");
    }

    /** Sculpted gear-tooth crown (3 per side) + thick 2px top hat occupying yCrown..yCrown+5. */
    private static void addCrown(BlockModelBuilder m, int yCrown) {
        boxExplicit(m, 0, 2, yCrown, 2, 14, yCrown + 3, 14, "#frame");
        for (int rot : new int[] {0, 90, 180, 270}) {
            int[] wb = rotBox(rot, 1, yCrown, 1, 2, yCrown + 2, 4);
            var wTooth = m.element().from(wb[0], wb[1], wb[2]).to(wb[3], wb[4], wb[5]);
            wTooth.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 0, 3, 2).end();
            wTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(0, 0, 1, 2).end();
            wTooth.face(rotDir(rot, Direction.SOUTH)).texture("#stud").uvs(2, 0, 3, 2).end();
            wTooth.face(Direction.UP).texture("#stud").uvs(9, 0, 10, 3).end();
            wTooth.face(Direction.DOWN).texture("#stud").uvs(9, 0, 10, 3).end();

            int[] nb = rotBox(rot, 2, yCrown, 1, 4, yCrown + 2, 2);
            var nTooth = m.element().from(nb[0], nb[1], nb[2]).to(nb[3], nb[4], nb[5]);
            nTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(1, 0, 3, 2).end();
            nTooth.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(2, 0, 3, 2).end();
            nTooth.face(Direction.UP).texture("#stud").uvs(10, 0, 12, 1).end();
            nTooth.face(Direction.DOWN).texture("#stud").uvs(10, 0, 12, 1).end();

            int[] mb = rotBox(rot, 6, yCrown, 1, 10, yCrown + 2, 2);
            var mTooth = m.element().from(mb[0], mb[1], mb[2]).to(mb[3], mb[4], mb[5]);
            mTooth.face(rotDir(rot, Direction.NORTH)).texture("#stud").uvs(4, 0, 8, 2).end();
            mTooth.face(Direction.UP).texture("#stud").uvs(9, 0, 12, 1).end();
            mTooth.face(Direction.DOWN).texture("#stud").uvs(9, 2, 12, 3).end();
            mTooth.face(rotDir(rot, Direction.WEST)).texture("#stud").uvs(0, 0, 1, 2).end();
            mTooth.face(rotDir(rot, Direction.EAST)).texture("#stud").uvs(2, 0, 3, 2).end();
        }
        var hat = m.element().from(3, yCrown + 3, 3).to(13, yCrown + 5, 13);
        hat.face(Direction.UP).texture("#hat").uvs(3, 3, 13, 13).end();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            hat.face(d).texture("#hat").uvs(3, 0, 13, 2).end();
        }
    }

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
