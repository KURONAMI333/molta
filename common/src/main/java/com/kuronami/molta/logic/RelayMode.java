package com.kuronami.molta.logic;

/**
 * Transfer role of one half of a hammer-paired subterranean relay.
 * Exactly one half of a pair sends and the other receives, so cargo can
 * never bounce back and forth between the two buffers.
 */
public enum RelayMode {
    SEND,
    RECEIVE;

    public RelayMode toggled() {
        return this == SEND ? RECEIVE : SEND;
    }

    /** The relay struck second with the memorised hammer becomes the sender. */
    public static RelayMode forPairOrigin() {
        return SEND;
    }

    /** The relay memorised first becomes the receiver. */
    public static RelayMode forPairTarget() {
        return RECEIVE;
    }

    /** Whether this relay should move its buffers into the partner this tick. */
    public boolean transfersToPartner(boolean hasCargo) {
        return this == SEND && hasCargo;
    }

    /** Whether this relay should push its buffers into neighbouring handlers this tick. */
    public boolean ejectsToNeighbors(boolean hasCargo) {
        return this == RECEIVE && hasCargo;
    }
}
