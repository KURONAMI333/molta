package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TagOutputResolverLogicTest {

    @Test
    void defaultPriorityOrderIsCreateFirst() {
        assertEquals(List.of("create", "immersiveengineering", "mekanism", "thermal", "alltheores"),
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES);
        assertEquals("create:brass_ingot", TagOutputResolverLogic.selectPreferred(
                List.of("mekanism:brass_ingot", "create:brass_ingot"),
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES));
    }

    @Test
    void earliestPreferredNamespaceWinsAmongMultipleMatches() {
        assertEquals("immersiveengineering:steel_ingot", TagOutputResolverLogic.selectPreferred(
                List.of("thermal:steel_ingot", "immersiveengineering:steel_ingot", "mekanism:steel_ingot"),
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES));
        assertEquals("mekanism:steel_ingot", TagOutputResolverLogic.selectPreferred(
                List.of("thermal:steel_ingot", "mekanism:steel_ingot"),
                List.of("mekanism", "thermal")));
    }

    @Test
    void fallsBackToFirstCandidateWhenNoNamespaceMatches() {
        assertEquals("someothermod:brass_ingot", TagOutputResolverLogic.selectPreferred(
                List.of("someothermod:brass_ingot", "another:brass_ingot"),
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES));
    }

    @Test
    void emptyCandidatesReturnNull() {
        assertNull(TagOutputResolverLogic.selectPreferred(List.of(),
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES));
        assertNull(TagOutputResolverLogic.selectPreferred(null,
                TagOutputResolverLogic.DEFAULT_PREFERRED_NAMESPACES));
    }

    @Test
    void emptyPreferredListUsesDefaultPriority() {
        assertEquals("create:x_ingot", TagOutputResolverLogic.selectPreferred(
                List.of("mekanism:x_ingot", "create:x_ingot"), List.of()));
    }
}
