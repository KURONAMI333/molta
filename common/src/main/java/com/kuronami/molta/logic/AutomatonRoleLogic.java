package com.kuronami.molta.logic;

/** Pure (MC-free) rules for the steam automaton role attachments. */
public final class AutomatonRoleLogic {

    public enum Role {
        NONE, STOKER, PORTER, MINER, GUARD
    }

    public static final double GUARD_MAX_HEALTH = 90.0;
    public static final double GUARD_ARMOR = 12.0;
    public static final double GUARD_ATTACK_DAMAGE = 12.0;

    public static final int MINE_BOX_MAX_X = 12;
    public static final int MINE_BOX_MAX_Y = 8;
    public static final int MINE_BOX_MAX_Z = 12;

    /** Exclusive hardness ceiling: vanilla bedrock/obsidian territory. */
    public static final float MAX_DESTROY_SPEED = 50.0f;

    private AutomatonRoleLogic() {
    }

    /**
     * True when the inclusive box between the two corners fits the
     * {@code 12 x 8 x 12} mining limit. Oversized boxes are rejected
     * outright (not clamped) so a mis-click never silently mines a
     * different volume than the operator marked.
     */
    public static boolean validateMineBox(int x1, int y1, int z1, int x2, int y2, int z2) {
        int dx = Math.abs(x2 - x1) + 1;
        int dy = Math.abs(y2 - y1) + 1;
        int dz = Math.abs(z2 - z1) + 1;
        return dx <= MINE_BOX_MAX_X && dy <= MINE_BOX_MAX_Y && dz <= MINE_BOX_MAX_Z;
    }

    /**
     * Hardness/BE/blacklist gate for the drill. Unbreakable blocks report a
     * negative destroy speed; anything at or above the ceiling, anything
     * carrying a block entity, and anything on the drill blacklist is
     * refused unconditionally.
     */
    public static boolean isMineableHardness(float destroySpeed, boolean hasBlockEntity, boolean blacklisted) {
        if (destroySpeed < 0.0f || destroySpeed >= MAX_DESTROY_SPEED) {
            return false;
        }
        return !hasBlockEntity && !blacklisted;
    }
}
