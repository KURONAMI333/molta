package com.kuronami.molta.logic;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StonecuttingSelectionLogicTest {

    @Test
    void emptyOrNullTargetKeepsFirstMatch() {
        List<String> candidates = Arrays.asList("minecraft:stone_bricks", "minecraft:stone_slab");
        assertEquals(0, StonecuttingSelectionLogic.selectIndex(candidates, null));
        assertEquals(0, StonecuttingSelectionLogic.selectIndex(candidates, ""));
    }

    @Test
    void exactMatchReturnsItsIndex() {
        List<String> candidates = Arrays.asList("minecraft:stone_bricks", "minecraft:stone_slab",
                "minecraft:stone_wall");
        assertEquals(0, StonecuttingSelectionLogic.selectIndex(candidates, "minecraft:stone_bricks"));
        assertEquals(1, StonecuttingSelectionLogic.selectIndex(candidates, "minecraft:stone_slab"));
        assertEquals(2, StonecuttingSelectionLogic.selectIndex(candidates, "minecraft:stone_wall"));
    }

    @Test
    void missingTargetReturnsMinusOne() {
        List<String> candidates = Arrays.asList("minecraft:stone_bricks", "minecraft:stone_slab");
        assertEquals(-1, StonecuttingSelectionLogic.selectIndex(candidates, "minecraft:stone_wall"));
        assertEquals(-1, StonecuttingSelectionLogic.selectIndex(List.of(), "minecraft:stone_bricks"));
    }
}
