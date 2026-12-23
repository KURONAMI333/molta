package com.kuronami.molta.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure flow-direction resolver for pipes inside one pool segment. Given the
 * member cells, the cells where fluid enters the pool and the cells where
 * fluid leaves it, it returns for each member on a supply-to-demand path the
 * vanilla {@code Direction} ordinal (0=DOWN, 1=UP, 2=NORTH, 3=SOUTH,
 * 4=WEST, 5=EAST) that points toward the demand. Members without a path are
 * absent (callers use -1). No Minecraft references.
 */
public final class PipeFlowDirectionLogic {

    public static final int NONE = -1;

    public record Pos(int x, int y, int z) {
        public Pos relative(int dx, int dy, int dz) {
            return new Pos(x + dx, y + dy, z + dz);
        }
    }

    // Offsets indexed by the vanilla Direction ordinal.
    private static final int[][] OFFSETS = {
            {0, -1, 0},  // DOWN
            {0, 1, 0},   // UP
            {0, 0, -1},  // NORTH
            {0, 0, 1},   // SOUTH
            {-1, 0, 0},  // WEST
            {1, 0, 0},   // EAST
    };

    private PipeFlowDirectionLogic() {
    }

    public static Map<Pos, Integer> computeFlowDirections(Set<Pos> memberPositions,
            Set<Pos> supplyPositions, Set<Pos> demandPositions) {
        if (memberPositions == null || memberPositions.isEmpty()
                || supplyPositions == null || supplyPositions.isEmpty()
                || demandPositions == null || demandPositions.isEmpty()) {
            return Map.of();
        }
        Set<Pos> members = new HashSet<>(memberPositions);
        Set<Pos> supplies = new HashSet<>();
        for (Pos pos : supplyPositions) {
            if (members.contains(pos)) {
                supplies.add(pos);
            }
        }
        Set<Pos> demands = new HashSet<>();
        for (Pos pos : demandPositions) {
            if (members.contains(pos)) {
                demands.add(pos);
            }
        }
        if (supplies.isEmpty() || demands.isEmpty()) {
            return Map.of();
        }
        Map<Pos, Integer> distFromSupply = bfs(members, supplies);
        Map<Pos, Integer> distFromDemand = bfs(members, demands);
        int shortestPath = Integer.MAX_VALUE;
        for (Pos demand : demands) {
            Integer d = distFromSupply.get(demand);
            if (d != null && d < shortestPath) {
                shortestPath = d;
            }
        }
        if (shortestPath == Integer.MAX_VALUE) {
            return Map.of();
        }
        Map<Pos, Integer> result = new HashMap<>();
        for (Pos member : members) {
            Integer ds = distFromSupply.get(member);
            Integer dd = distFromDemand.get(member);
            if (ds == null || dd == null || dd <= 0 || ds + dd != shortestPath) {
                continue;
            }
            for (int dir = 0; dir < OFFSETS.length; dir++) {
                int[] offset = OFFSETS[dir];
                Pos neighbor = member.relative(offset[0], offset[1], offset[2]);
                Integer nd = distFromDemand.get(neighbor);
                Integer ns = distFromSupply.get(neighbor);
                if (nd != null && ns != null && nd == dd - 1 && ns == ds + 1) {
                    result.put(member, dir);
                    break;
                }
            }
        }
        return result;
    }

    private static Map<Pos, Integer> bfs(Set<Pos> members, Set<Pos> sources) {
        Map<Pos, Integer> dist = new HashMap<>();
        Deque<Pos> queue = new ArrayDeque<>();
        for (Pos source : sources) {
            if (members.contains(source) && dist.putIfAbsent(source, 0) == null) {
                queue.add(source);
            }
        }
        List<Pos> next = new ArrayList<>();
        while (!queue.isEmpty()) {
            Pos current = queue.poll();
            int d = dist.get(current);
            next.clear();
            for (int[] offset : OFFSETS) {
                Pos neighbor = current.relative(offset[0], offset[1], offset[2]);
                if (members.contains(neighbor) && !dist.containsKey(neighbor)) {
                    dist.put(neighbor, d + 1);
                    queue.add(neighbor);
                }
            }
        }
        return dist;
    }
}
