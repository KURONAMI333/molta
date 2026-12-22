package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelayModeTest {

    @Test
    void pairSetsOneSenderAndOneReceiver() {
        assertEquals(RelayMode.SEND, RelayMode.forPairOrigin());
        assertEquals(RelayMode.RECEIVE, RelayMode.forPairTarget());
    }

    @Test
    void togglingFlipsTheRole() {
        assertEquals(RelayMode.RECEIVE, RelayMode.SEND.toggled());
        assertEquals(RelayMode.SEND, RelayMode.RECEIVE.toggled());
        assertEquals(RelayMode.SEND, RelayMode.SEND.toggled().toggled());
    }

    @Test
    void onlyOneHalfMovesCargoSoItCannotBounce() {
        RelayMode origin = RelayMode.forPairOrigin();
        RelayMode target = RelayMode.forPairTarget();
        assertTrue(origin.transfersToPartner(true));
        assertFalse(origin.ejectsToNeighbors(true));
        assertTrue(target.ejectsToNeighbors(true));
        assertFalse(target.transfersToPartner(true));
    }

    @Test
    void idleBuffersDoNoWork() {
        for (RelayMode mode : RelayMode.values()) {
            assertFalse(mode.transfersToPartner(false));
            assertFalse(mode.ejectsToNeighbors(false));
        }
    }
}
