package com.kuronami.molta.logic;

import java.util.List;

/**
 * Pure priority resolution for tag-resolved outputs (no Minecraft dependencies).
 * Picks the candidate whose namespace appears earliest in the preferred list;
 * falls back deterministically to the first candidate.
 */
public final class TagOutputResolverLogic {
    public static final List<String> DEFAULT_PREFERRED_NAMESPACES =
            List.of("create", "immersiveengineering", "mekanism", "thermal", "alltheores");

    private TagOutputResolverLogic() {
    }

    public static String selectPreferred(List<String> candidateItemIds, List<String> preferredNamespaces) {
        if (candidateItemIds == null || candidateItemIds.isEmpty()) {
            return null;
        }
        List<String> preferred = (preferredNamespaces == null || preferredNamespaces.isEmpty())
                ? DEFAULT_PREFERRED_NAMESPACES : preferredNamespaces;
        for (String namespace : preferred) {
            for (String candidate : candidateItemIds) {
                if (candidate != null && namespaceOf(candidate).equals(namespace)) {
                    return candidate;
                }
            }
        }
        return candidateItemIds.get(0);
    }

    private static String namespaceOf(String itemId) {
        int colon = itemId.indexOf(':');
        return colon < 0 ? itemId : itemId.substring(0, colon);
    }
}
