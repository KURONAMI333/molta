package com.kuronami.molta.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure-Java model of one connected fluid pipe network.
 *
 * <p>Rules: one network carries a single fluid until it is completely empty,
 * a closed valve node logically separates the network, one transfer step is
 * capped at {@link #MAX_FLOW_PER_TICK_MB}, and fluid leaving a source node is
 * spread evenly over the reachable sink nodes. Fluid that cannot be placed
 * stays in the source node.
 *
 * <p>Fluids are identified by {@code String} ids so this class has no
 * Minecraft or NeoForge dependency.
 */
public final class PipeNetworkLogic {
    public static final int MAX_FLOW_PER_TICK_MB = 200;

    private static final class Node {
        private final String id;
        private final int capacity;
        private final boolean valve;
        private int amount;
        private String fluidId;
        private boolean closed;

        private Node(String id, int capacity, boolean valve) {
            this.id = id;
            this.capacity = capacity;
            this.valve = valve;
        }

        private int freeSpace() {
            return capacity - amount;
        }
    }

    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final Map<String, Set<String>> edges = new HashMap<>();

    public void addNode(String id, int capacity) {
        add(id, capacity, false);
    }

    public void addValve(String id, int capacity) {
        add(id, capacity, true);
    }

    private void add(String id, int capacity, boolean valve) {
        Objects.requireNonNull(id, "id");
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must not be negative");
        }
        if (nodes.containsKey(id)) {
            throw new IllegalArgumentException("duplicate node: " + id);
        }
        nodes.put(id, new Node(id, capacity, valve));
        edges.put(id, new LinkedHashSet<>());
    }

    public void connect(String a, String b) {
        Node first = requireNode(a);
        Node second = requireNode(b);
        edges.get(first.id).add(second.id);
        edges.get(second.id).add(first.id);
    }

    public void setValveClosed(String id, boolean closed) {
        Node node = requireNode(id);
        if (!node.valve) {
            throw new IllegalArgumentException("not a valve node: " + id);
        }
        node.closed = closed;
    }

    public boolean isValveClosed(String id) {
        Node node = requireNode(id);
        return node.valve && node.closed;
    }

    /** The fluid currently locked into this network, or {@code null} when empty. */
    public String getLockedFluidId() {
        for (Node node : nodes.values()) {
            if (node.amount > 0) {
                return node.fluidId;
            }
        }
        return null;
    }

    public boolean canAccept(String fluidId) {
        String locked = getLockedFluidId();
        return locked == null || locked.equals(fluidId);
    }

    /**
     * The fluid locked into the connected component containing {@code nodeId}
     * (closed valves separate components), or {@code null} when that component
     * is empty. Components on the other side of a closed valve lock their own
     * fluid independently.
     */
    public String getLockedFluidId(String nodeId) {
        for (String reachedId : reachableFrom(nodeId)) {
            Node node = nodes.get(reachedId);
            if (node != null && node.amount > 0) {
                return node.fluidId;
            }
        }
        return null;
    }

    public boolean canAccept(String fluidId, String nodeId) {
        String locked = getLockedFluidId(nodeId);
        return locked == null || locked.equals(fluidId);
    }

    public int getAmount(String id) {
        return requireNode(id).amount;
    }

    public String getFluidId(String id) {
        Node node = requireNode(id);
        return node.amount > 0 ? node.fluidId : null;
    }

    public int getCapacity(String id) {
        return requireNode(id).capacity;
    }

    public int getTotalAmount() {
        int total = 0;
        for (Node node : nodes.values()) {
            total += node.amount;
        }
        return total;
    }

    /**
     * Directly places fluid into one node (used to prime a network).
     *
     * @return the amount actually accepted
     */
    public int fillNode(String id, String fluidId, int amount) {
        Node node = requireNode(id);
        Objects.requireNonNull(fluidId, "fluidId");
        if (amount <= 0 || !canAccept(fluidId, id)) {
            return 0;
        }
        int accepted = Math.min(amount, node.freeSpace());
        if (accepted > 0) {
            node.fluidId = fluidId;
            node.amount += accepted;
        }
        return accepted;
    }

    /**
     * Removes fluid from one node.
     *
     * @return the amount actually removed
     */
    public int drainNode(String id, int amount) {
        Node node = requireNode(id);
        if (amount <= 0 || node.amount == 0) {
            return 0;
        }
        int removed = Math.min(amount, node.amount);
        node.amount -= removed;
        if (node.amount == 0) {
            node.fluidId = null;
        }
        return removed;
    }

    /**
     * Moves fluid out of {@code sourceId} for one tick: at most
     * {@link #MAX_FLOW_PER_TICK_MB}, spread evenly over every reachable
     * non-valve sink node. Closed valves block traversal. Anything that
     * cannot be placed remains in the source node.
     *
     * @return the amount moved out of the source node this tick
     */
    public int transferTick(String sourceId, int requestedAmount) {
        Node source = requireNode(sourceId);
        if (requestedAmount <= 0 || source.amount == 0) {
            return 0;
        }
        String fluidId = source.fluidId;
        if (fluidId == null || !canAccept(fluidId, source.id)) {
            return 0;
        }
        List<Node> sinks = new ArrayList<>();
        for (String reachedId : reachableFrom(source.id)) {
            if (reachedId.equals(source.id)) {
                continue;
            }
            Node node = nodes.get(reachedId);
            if (!node.valve && node.freeSpace() > 0) {
                sinks.add(node);
            }
        }
        if (sinks.isEmpty()) {
            return 0;
        }

        int budget = Math.min(Math.min(requestedAmount, MAX_FLOW_PER_TICK_MB), source.amount);
        int moved = 0;
        // Even split: repeatedly offer each sink an equal share of what is
        // left, then redistribute whatever a nearly-full sink could not take.
        while (budget > 0) {
            List<Node> open = new ArrayList<>();
            for (Node sink : sinks) {
                if (sink.freeSpace() > 0) {
                    open.add(sink);
                }
            }
            if (open.isEmpty()) {
                break;
            }
            int share = Math.max(1, budget / open.size());
            int progressed = 0;
            for (Node sink : open) {
                if (budget <= 0) {
                    break;
                }
                int give = Math.min(Math.min(share, sink.freeSpace()), budget);
                if (give > 0) {
                    sink.fluidId = fluidId;
                    sink.amount += give;
                    budget -= give;
                    moved += give;
                    progressed += give;
                }
            }
            if (progressed == 0) {
                break;
            }
        }
        if (moved > 0) {
            source.amount -= moved;
            if (source.amount == 0) {
                source.fluidId = null;
            }
        }
        return moved;
    }

    /** Node ids reachable from {@code id} without crossing a closed valve. */
    public Set<String> reachableFrom(String id) {
        requireNode(id);
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        seen.add(id);
        queue.add(id);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (String next : edges.getOrDefault(current, Set.of())) {
                if (seen.contains(next)) {
                    continue;
                }
                Node node = nodes.get(next);
                if (node != null && node.valve && node.closed) {
                    continue;
                }
                seen.add(next);
                queue.add(next);
            }
        }
        return seen;
    }

    private Node requireNode(String id) {
        Node node = nodes.get(id);
        if (node == null) {
            throw new IllegalArgumentException("unknown node: " + id);
        }
        return node;
    }
}
