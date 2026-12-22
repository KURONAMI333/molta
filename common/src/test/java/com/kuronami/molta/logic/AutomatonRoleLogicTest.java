package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutomatonRoleLogicTest {

    @Test
    void rolesExist() {
        assertEquals(5, AutomatonRoleLogic.Role.values().length);
        assertEquals(AutomatonRoleLogic.Role.NONE, AutomatonRoleLogic.Role.valueOf("NONE"));
        assertEquals(AutomatonRoleLogic.Role.STOKER, AutomatonRoleLogic.Role.valueOf("STOKER"));
        assertEquals(AutomatonRoleLogic.Role.PORTER, AutomatonRoleLogic.Role.valueOf("PORTER"));
        assertEquals(AutomatonRoleLogic.Role.MINER, AutomatonRoleLogic.Role.valueOf("MINER"));
        assertEquals(AutomatonRoleLogic.Role.GUARD, AutomatonRoleLogic.Role.valueOf("GUARD"));
    }

    @Test
    void guardStatsConstants() {
        assertEquals(90.0, AutomatonRoleLogic.GUARD_MAX_HEALTH, 0.0);
        assertEquals(12.0, AutomatonRoleLogic.GUARD_ARMOR, 0.0);
        assertEquals(12.0, AutomatonRoleLogic.GUARD_ATTACK_DAMAGE, 0.0);
    }

    @Test
    void mineBoxAtLimitAccepted() {
        // Inclusive 12 x 8 x 12 exactly.
        assertTrue(AutomatonRoleLogic.validateMineBox(0, 0, 0, 11, 7, 11));
        assertTrue(AutomatonRoleLogic.validateMineBox(11, 7, 11, 0, 0, 0));
        assertTrue(AutomatonRoleLogic.validateMineBox(-5, 64, -5, 6, 71, 6));
        // Single block.
        assertTrue(AutomatonRoleLogic.validateMineBox(3, 3, 3, 3, 3, 3));
    }

    @Test
    void mineBoxOverLimitRejected() {
        assertFalse(AutomatonRoleLogic.validateMineBox(0, 0, 0, 12, 7, 11)); // 13 wide
        assertFalse(AutomatonRoleLogic.validateMineBox(0, 0, 0, 11, 8, 11)); // 9 tall
        assertFalse(AutomatonRoleLogic.validateMineBox(0, 0, 0, 11, 7, 12)); // 13 deep
        assertFalse(AutomatonRoleLogic.validateMineBox(0, 0, 0, 100, 0, 0));
    }

    @Test
    void mineableHardnessBoundaries() {
        assertTrue(AutomatonRoleLogic.isMineableHardness(0.0f, false, false));
        assertTrue(AutomatonRoleLogic.isMineableHardness(7.5f, false, false));
        assertTrue(AutomatonRoleLogic.isMineableHardness(49.99f, false, false));
        // Unbreakable (negative) and at/above ceiling.
        assertFalse(AutomatonRoleLogic.isMineableHardness(-1.0f, false, false));
        assertFalse(AutomatonRoleLogic.isMineableHardness(50.0f, false, false));
        assertFalse(AutomatonRoleLogic.isMineableHardness(83.3f, false, false));
        // Block entity and blacklist are absolute refusals.
        assertFalse(AutomatonRoleLogic.isMineableHardness(2.0f, true, false));
        assertFalse(AutomatonRoleLogic.isMineableHardness(2.0f, false, true));
        assertFalse(AutomatonRoleLogic.isMineableHardness(2.0f, true, true));
        assertFalse(AutomatonRoleLogic.isMineableHardness(49.99f, true, false));
    }
}
