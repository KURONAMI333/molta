package com.kuronami.molta.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java routing helpers for the pneumatic item tube visual.
 *
 * <p>A route is a {@code byte[]} of direction ordinals (matching
 * {@code net.minecraft.core.Direction} ordinal order: DOWN, UP, NORTH,
 * SOUTH, WEST, EAST), at most {@link #MAX_STEPS} long. The client plays
 * every route back in a normalized duration of at most
 * {@link #MAX_DURATION_TICKS} ticks regardless of its length.
 *
 * <p>Coordinates are plain {@code (x, y, z)} triples so this class stays
 * free of any Minecraft dependency and is unit-testable in isolation.
 */
public final class TubePathLogic {

    /** Maximum number of direction steps in one tube route. */
    public static final int MAX_STEPS = 64;

    /** Maximum number of capsules drawn on the client at once. */
    public static final int MAX_CAPSULES = 64;

    /** Longest normalized transit duration, in ticks. */
    public static final int MAX_DURATION_TICKS = 10;

    /** Shortest normalized transit duration, in ticks. */
    public static final int MIN_DURATION_TICKS = 4;

    /** Direction ordinals, mirroring {@code Direction.ordinal()} order. */
    public static final int DIR_DOWN = 0;
    public static final int DIR_UP = 1;
    public static final int DIR_NORTH = 2;
    public static final int DIR_SOUTH = 3;
    public static final int DIR_WEST = 4;
    public static final int DIR_EAST = 5;

    /** An integer block position (pure-Java stand-in for a block pose). */
    public record P(int x, int y, int z) {
    }

    private TubePathLogic() {
    }

    /**
     * The direction ordinal from {@code from} to an orthogonally adjacent
     * {@code to}, or {@code -1} when they are not exactly one step apart.
     */
    public static int directionOrdinalBetween(P from, P to) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        int dz = to.z() - from.z();
        if (dx == 1 && dy == 0 && dz == 0) {
            return DIR_EAST;
        }
        if (dx == -1 && dy == 0 && dz == 0) {
            return DIR_WEST;
        }
        if (dx == 0 && dy == 1 && dz == 0) {
            return DIR_UP;
        }
        if (dx == 0 && dy == -1 && dz == 0) {
            return DIR_DOWN;
        }
        if (dx == 0 && dy == 0 && dz == 1) {
            return DIR_SOUTH;
        }
        if (dx == 0 && dy == 0 && dz == -1) {
            return DIR_NORTH;
        }
        return -1;
    }

    /** The position one step from {@code from} along {@code ordinal}; unchanged for an invalid ordinal. */
    public static P step(P from, int ordinal) {
        return switch (ordinal) {
            case DIR_DOWN -> new P(from.x(), from.y() - 1, from.z());
            case DIR_UP -> new P(from.x(), from.y() + 1, from.z());
            case DIR_NORTH -> new P(from.x(), from.y(), from.z() - 1);
            case DIR_SOUTH -> new P(from.x(), from.y(), from.z() + 1);
            case DIR_WEST -> new P(from.x() - 1, from.y(), from.z());
            case DIR_EAST -> new P(from.x() + 1, from.y(), from.z());
            default -> from;
        };
    }

    /**
     * Rebuilds the direction steps from {@code start} to {@code end} by
     * walking the BFS {@code parent} chain backwards from {@code end}.
     * Returns an empty array when {@code end} equals {@code start}, when the
     * chain never reaches {@code start}, or when a link is not adjacent.
     * The result is capped at {@link #MAX_STEPS} entries (the first steps
     * from {@code start} are kept).
     */
    public static byte[] reconstruct(Map<P, P> parent, P start, P end) {
        if (parent == null || start == null || end == null || start.equals(end)) {
            return new byte[0];
        }
        List<Byte> reversed = new ArrayList<>();
        Set<P> seen = new HashSet<>();
        P cursor = end;
        while (!cursor.equals(start)) {
            if (!seen.add(cursor)) {
                return new byte[0];
            }
            P prev = parent.get(cursor);
            if (prev == null) {
                return new byte[0];
            }
            int dir = directionOrdinalBetween(prev, cursor);
            if (dir < 0) {
                return new byte[0];
            }
            reversed.add((byte) dir);
            cursor = prev;
        }
        int len = Math.min(MAX_STEPS, reversed.size());
        byte[] steps = new byte[len];
        for (int i = 0; i < len; i++) {
            steps[i] = reversed.get(reversed.size() - 1 - i);
        }
        return steps;
    }

    /** Direction steps along an ordered node path; non-adjacent pairs are skipped. */
    public static byte[] dirSteps(List<P> path) {
        if (path == null || path.size() < 2) {
            return new byte[0];
        }
        List<Byte> steps = new ArrayList<>();
        for (int i = 1; i < path.size() && steps.size() < MAX_STEPS; i++) {
            int dir = directionOrdinalBetween(path.get(i - 1), path.get(i));
            if (dir >= 0) {
                steps.add((byte) dir);
            }
        }
        byte[] out = new byte[steps.size()];
        for (int i = 0; i < steps.size(); i++) {
            out[i] = steps.get(i);
        }
        return out;
    }

    /** A defensive copy of {@code steps} capped at {@link #MAX_STEPS}; {@code null} becomes empty. */
    public static byte[] clamp(byte[] steps) {
        if (steps == null || steps.length == 0) {
            return new byte[0];
        }
        return Arrays.copyOf(steps, Math.min(MAX_STEPS, steps.length));
    }

    /**
     * Normalized transit duration for a route of {@code steps} steps:
     * {@code min(10, max(4, steps * 2))} ticks, so every capsule crosses
     * its whole route within half a second.
     */
    public static int normalizedDurationTicks(int steps) {
        long scaled = Math.max(0L, (long) steps) * 2L;
        long duration = Math.min(MAX_DURATION_TICKS, Math.max(MIN_DURATION_TICKS, scaled));
        return (int) duration;
    }

    /**
     * Interpolates a route position at {@code progress} in {@code [0, 1]}.
     * Node {@code i} sits at {@code start} advanced by the first {@code i}
     * steps; the result is the block-space (uncentered) coordinate.
     */
    public static double[] interpolate(P start, byte[] steps, double progress) {
        double clamped = Math.max(0.0, Math.min(1.0, progress));
        if (start == null || steps == null || steps.length == 0) {
            return start == null ? new double[] {0.0, 0.0, 0.0}
                    : new double[] {start.x(), start.y(), start.z()};
        }
        double distance = clamped * steps.length;
        int whole = (int) Math.floor(distance);
        double frac = distance - whole;
        P base = start;
        for (int i = 0; i < whole; i++) {
            base = step(base, steps[i]);
        }
        if (frac <= 0.0 || whole >= steps.length) {
            return new double[] {base.x(), base.y(), base.z()};
        }
        P next = step(base, steps[whole]);
        return new double[] {
                base.x() + (next.x() - base.x()) * frac,
                base.y() + (next.y() - base.y()) * frac,
                base.z() + (next.z() - base.z()) * frac,
        };
    }
}
