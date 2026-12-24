package com.kuronami.molta.logic;

import com.kuronami.molta.item.HandheldNozzleItem;
import com.kuronami.molta.registry.blockentity.CopperPipeNozzleBlockEntity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoltenNozzleLogicTest {

    @Test
    void blockNozzleMoltenConstants() {
        assertEquals(5, CopperPipeNozzleBlockEntity.MOLTEN_RANGE);
        assertEquals(4.0F, CopperPipeNozzleBlockEntity.MOLTEN_DAMAGE, 1.0E-6F);
        assertEquals(4.0F, CopperPipeNozzleBlockEntity.MOLTEN_IGNITE_SECONDS, 1.0E-6F);
        assertEquals(40, CopperPipeNozzleBlockEntity.MOLTEN_SLOWNESS_TICKS);
        assertEquals(5, CopperPipeNozzleBlockEntity.JET_DAMAGE_INTERVAL);
        assertTrue(CopperPipeNozzleBlockEntity.MOLTEN_RANGE < CopperPipeNozzleBlockEntity.BLAZE_RANGE);
    }

    @Test
    void handheldMoltenConstants() {
        assertEquals(5, HandheldNozzleItem.MOLTEN_RANGE);
        assertEquals(4.0F, HandheldNozzleItem.MOLTEN_DAMAGE, 1.0E-6F);
        assertEquals(4.0F, HandheldNozzleItem.MOLTEN_IGNITE_SECONDS, 1.0E-6F);
        assertEquals(60, HandheldNozzleItem.MOLTEN_SLOWNESS_TICKS);
        assertEquals(16, HandheldNozzleItem.MOLTEN_MB_PER_SHOT);
        assertEquals(0xFF5A26, HandheldNozzleItem.MOLTEN_BAR_COLOR);
    }

    @Test
    void moltenShotCostDiffersFromSteamAndFitsTank() {
        int capacity = HandheldNozzleItem.TANK_CAPACITY_MB;
        assertEquals(1000, capacity);
        assertEquals(25, HandheldNozzleItem.MB_PER_SHOT);
        assertNotEquals(HandheldNozzleItem.MB_PER_SHOT, HandheldNozzleItem.MOLTEN_MB_PER_SHOT);
        assertTrue(HandheldNozzleItem.MOLTEN_MB_PER_SHOT < HandheldNozzleItem.MB_PER_SHOT);
        assertEquals(40, capacity / HandheldNozzleItem.MB_PER_SHOT);
        assertEquals(62, capacity / HandheldNozzleItem.MOLTEN_MB_PER_SHOT);
        assertEquals(8, capacity % HandheldNozzleItem.MOLTEN_MB_PER_SHOT);
    }

    @Test
    void moltenBarColorIsDistinct() {
        assertNotEquals(HandheldNozzleItem.MOLTEN_BAR_COLOR, 0xFFB347);
        assertNotEquals(HandheldNozzleItem.MOLTEN_BAR_COLOR, 0xB8DCE8);
        assertTrue(HandheldNozzleItem.MOLTEN_BAR_COLOR != 0);
    }
}
