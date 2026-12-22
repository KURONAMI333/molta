package com.kuronami.molta.machine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MachineAnimation.DeploySyncGate} must keep {@code Deployed} out of sync
 * update tags while a freshly placed machine is still deploying, then let it
 * through permanently. The disk-loaded case ({@code onLoadedDeployed}) takes a
 * Minecraft {@code Level}, which is not on the unit-test classpath, so it is
 * covered by the GameTest disk round-trip instead.
 */
class MachineDeploySyncGateTest {

    @Test
    void freshPlacementSuppressesDeployedForGraceWindow() {
        MachineAnimation.DeploySyncGate gate = new MachineAnimation.DeploySyncGate();
        long placed = 1000L;
        // First call records the placement tick.
        for (long tick = placed; tick < placed + MachineAnimation.DEPLOY_TICKS + 12L; tick++) {
            assertFalse(gate.shouldSyncDeployed(tick),
                    "Deployed must not sync during the deploy grace window at tick " + tick);
        }
    }

    @Test
    void deployedSyncsAfterGraceWindowAndStaysTrue() {
        MachineAnimation.DeploySyncGate gate = new MachineAnimation.DeploySyncGate();
        long placed = 1000L;
        assertFalse(gate.shouldSyncDeployed(placed));
        long afterGrace = placed + MachineAnimation.DEPLOY_TICKS + 12L;
        assertTrue(gate.shouldSyncDeployed(afterGrace),
                "Deployed must sync once the grace window has elapsed");
        assertTrue(gate.shouldSyncDeployed(afterGrace + 1));
        assertTrue(gate.shouldSyncDeployed(afterGrace + 10_000L),
                "Deployed must stay synced after the grace window");
    }

}
