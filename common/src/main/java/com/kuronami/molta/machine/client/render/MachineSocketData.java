package com.kuronami.molta.machine.client.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuronami.molta.machine.MachineFootprint;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * Pipe-socket depths of one machine, read from {@code assets/<modid>/machine_sockets/<machine>.json}.
 *
 * <p>A pipe may join a machine through any face of any cell. Where a pipe actually arrives, a short
 * socket tube fills the gap between the block boundary and the machine body; how deep that body sits
 * behind the boundary differs per cell and face, so the generator writes one length (in pixels,
 * measured inward from the boundary) per cell face. A length of {@code 0} means the body already
 * reaches the boundary and nothing is drawn. Faces missing from the JSON do not look outside the
 * machine.
 *
 * <p>Cells use the same {@code (right, up, back)} local offset as {@link MachineFootprint} and faces
 * are named against the machine's own facing: {@code front} is the facing direction, {@code right}
 * is {@link Direction#getClockWise()}, {@code back} is its opposite.
 */
public final class MachineSocketData {

    /** Default half width of a socket tube, in pixels (an 8x8 tube). */
    public static final double DEFAULT_SOCKET_HALF_PX = 4.0;

    private MachineSocketData() {
    }

    /** One machine face, named against the machine's facing rather than the world. */
    public enum LocalFace {
        FRONT,
        BACK,
        LEFT,
        RIGHT,
        UP,
        DOWN;

        /** The world direction this face points to when the machine faces {@code facing}. */
        public Direction worldDirection(Direction facing) {
            return switch (this) {
                case FRONT -> facing;
                case BACK -> facing.getOpposite();
                case RIGHT -> facing.getClockWise();
                case LEFT -> facing.getCounterClockWise();
                case UP -> Direction.UP;
                case DOWN -> Direction.DOWN;
            };
        }

        /** Parses a JSON face name; returns {@code null} for names this build does not know. */
        static LocalFace fromJsonName(String name) {
            return switch (name) {
                case "front" -> FRONT;
                case "back" -> BACK;
                case "left" -> LEFT;
                case "right" -> RIGHT;
                case "up" -> UP;
                case "down" -> DOWN;
                default -> null;
            };
        }
    }

    /** Socket depths of the six faces of one occupied cell. */
    public record Cell(int right, int up, int back, Map<LocalFace, Double> faceLengthsPx) {

        public Cell {
            Map<LocalFace, Double> copy = new EnumMap<>(LocalFace.class);
            if (faceLengthsPx != null) {
                copy.putAll(faceLengthsPx);
            }
            faceLengthsPx = Map.copyOf(copy);
        }

        /** Socket length of one face in pixels, or {@code -1} when the face does not look outside. */
        public double lengthAt(LocalFace face) {
            return faceLengthsPx.getOrDefault(face, -1.0);
        }

        /** World offset of this cell from the controller, exactly as {@link MachineFootprint} places it. */
        public Vec3i worldOffset(Direction facing) {
            return MachineFootprint.toWorldOffset(new Vec3i(right, up, back), facing);
        }
    }

    /** Every socket depth of one machine. */
    public record MachineSockets(String machine, double socketHalfPx, List<Cell> cells) {

        public MachineSockets {
            cells = cells == null ? List.of() : List.copyOf(cells);
        }
    }

    /** Parses one machine's socket JSON text. Throws when the text is not a JSON object. */
    public static MachineSockets parse(String json) {
        JsonElement element = JsonParser.parseString(json);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("machine socket data must be a JSON object");
        }
        return parse(element.getAsJsonObject());
    }

    /** Parses one machine's socket JSON. Unknown face names are skipped, never fatal. */
    public static MachineSockets parse(JsonObject json) {
        String machine = json.has("machine") ? json.get("machine").getAsString() : "";
        double halfPx = json.has("socket_half_px")
                ? json.get("socket_half_px").getAsDouble()
                : DEFAULT_SOCKET_HALF_PX;
        List<Cell> cells = new java.util.ArrayList<>();
        if (json.has("cells") && json.get("cells").isJsonArray()) {
            for (JsonElement cellElement : json.getAsJsonArray("cells")) {
                if (!cellElement.isJsonObject()) {
                    continue;
                }
                JsonObject cellJson = cellElement.getAsJsonObject();
                Map<LocalFace, Double> faces = new EnumMap<>(LocalFace.class);
                if (cellJson.has("faces") && cellJson.get("faces").isJsonObject()) {
                    for (Map.Entry<String, JsonElement> face : cellJson.getAsJsonObject("faces").entrySet()) {
                        LocalFace localFace = LocalFace.fromJsonName(face.getKey());
                        if (localFace != null && face.getValue().isJsonPrimitive()) {
                            faces.put(localFace, face.getValue().getAsDouble());
                        }
                    }
                }
                cells.add(new Cell(
                        intOr(cellJson, "right", 0),
                        intOr(cellJson, "up", 0),
                        intOr(cellJson, "back", 0),
                        faces));
            }
        }
        return new MachineSockets(machine, halfPx, cells);
    }

    private static int intOr(JsonObject json, String name, int fallback) {
        return json.has(name) && json.get(name).isJsonPrimitive()
                ? json.get(name).getAsInt()
                : fallback;
    }
}
