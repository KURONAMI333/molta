package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipeNetworkLogicTest {

    private static PipeNetworkLogic twoNodes() {
        PipeNetworkLogic net = new PipeNetworkLogic();
        net.addNode("source", 1000);
        net.addNode("sink", 1000);
        net.connect("source", "sink");
        return net;
    }

    @Test
    void normalTransferMovesRequestedAmount() {
        PipeNetworkLogic net = twoNodes();
        assertEquals(500, net.fillNode("source", "water", 500));

        int moved = net.transferTick("source", 100);

        assertEquals(100, moved);
        assertEquals(400, net.getAmount("source"));
        assertEquals(100, net.getAmount("sink"));
        assertEquals("water", net.getFluidId("sink"));
        assertEquals(500, net.getTotalAmount());
    }

    @Test
    void transferIsCappedAt200MbPerTick() {
        PipeNetworkLogic net = twoNodes();
        net.fillNode("source", "water", 1000);

        int moved = net.transferTick("source", 1000);

        assertEquals(PipeNetworkLogic.MAX_FLOW_PER_TICK_MB, moved);
        assertEquals(200, moved);
        assertEquals(800, net.getAmount("source"));
        assertEquals(200, net.getAmount("sink"));
    }

    @Test
    void mixedFluidIsRejected() {
        PipeNetworkLogic net = twoNodes();
        net.fillNode("source", "water", 100);

        assertEquals(0, net.fillNode("sink", "lava", 100));
        assertEquals(0, net.getAmount("sink"));
        assertFalse(net.canAccept("lava"));
        assertTrue(net.canAccept("water"));
        assertEquals("water", net.getLockedFluidId());
    }

    @Test
    void closedValveSeparatesComponentsAndLocksFluidPerSide() {
        PipeNetworkLogic net = new PipeNetworkLogic();
        net.addNode("a", 1000);
        net.addValve("valve", 0);
        net.addNode("b", 1000);
        net.connect("a", "valve");
        net.connect("valve", "b");
        net.setValveClosed("valve", true);
        net.fillNode("a", "water", 300);

        assertEquals("water", net.getLockedFluidId("a"));
        assertNull(net.getLockedFluidId("b"));
        // The far side of the closed valve is its own component: lava is fine there.
        assertEquals(200, net.fillNode("b", "lava", 200));
        assertEquals("lava", net.getLockedFluidId("b"));

        int moved = net.transferTick("a", 200);
        assertEquals(0, moved);
        assertEquals(300, net.getAmount("a"));
        assertEquals(200, net.getAmount("b"));
        assertEquals("lava", net.getFluidId("b"));
    }

    @Test
    void openValveLetsFluidThrough() {
        PipeNetworkLogic net = new PipeNetworkLogic();
        net.addNode("a", 1000);
        net.addValve("valve", 0);
        net.addNode("b", 1000);
        net.connect("a", "valve");
        net.connect("valve", "b");
        net.fillNode("a", "water", 300);

        int moved = net.transferTick("a", 150);

        assertEquals(150, moved);
        assertEquals(150, net.getAmount("b"));
        assertEquals("water", net.getFluidId("b"));
    }

    @Test
    void multipleSinksShareEvenly() {
        PipeNetworkLogic net = new PipeNetworkLogic();
        net.addNode("source", 1000);
        net.addNode("s1", 1000);
        net.addNode("s2", 1000);
        net.addNode("s3", 1000);
        net.connect("source", "s1");
        net.connect("source", "s2");
        net.connect("source", "s3");
        net.fillNode("source", "water", 1000);

        int moved = net.transferTick("source", 200);

        assertEquals(200, moved);
        int a = net.getAmount("s1");
        int b = net.getAmount("s2");
        int c = net.getAmount("s3");
        assertEquals(200, a + b + c);
        int max = Math.max(a, Math.max(b, c));
        int min = Math.min(a, Math.min(b, c));
        assertTrue(min >= 66, "each sink should get at least 66, got " + min);
        assertTrue(max - min <= 1, "split should differ by at most 1, got max=" + max + " min=" + min);
    }

    @Test
    void fullSinksLeaveRemainderInSource() {
        PipeNetworkLogic net = new PipeNetworkLogic();
        net.addNode("source", 1000);
        net.addNode("s1", 50);
        net.addNode("s2", 50);
        net.connect("source", "s1");
        net.connect("source", "s2");
        net.fillNode("source", "water", 500);

        int moved = net.transferTick("source", 200);

        assertEquals(100, moved);
        assertEquals(400, net.getAmount("source"));
        assertEquals(50, net.getAmount("s1"));
        assertEquals(50, net.getAmount("s2"));
        assertEquals(500, net.getTotalAmount());
    }
}
