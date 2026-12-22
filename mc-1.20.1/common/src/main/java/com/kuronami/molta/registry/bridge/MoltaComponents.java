package com.kuronami.molta.registry.bridge;

/**
 * NBT key names backing Molta's 7 item data values on 1.20.1. All item reads
 * and writes go through {@link MoltaItemData}.
 */
public final class MoltaComponents {

    /** Fluid saved on a dropped tank block's item (the broken block's share). */
    public static final String TANK_FLUID = "molta_tank_fluid";

    /** Steam charge (mB) held by a steam backtank or buggy item. */
    public static final String STEAM_MB = "molta_steam_mb";

    /** Supercharged state carried by a picked-up steam buggy item. */
    public static final String BUGGY_SUPERCHARGED = "molta_buggy_supercharged";

    /** Night-vision toggle state stored on the dwarven goggles. */
    public static final String GOGGLES_NIGHT_VISION = "molta_goggles_nv";

    /** Subterranean relay link memorised on the smithing hammer ("dimension@x,y,z"). */
    public static final String RELAY_STORED = "molta_relay_stored";

    /** Fluid charge held by the handheld nozzle's built-in tank (type + amount). */
    public static final String NOZZLE_FLUID = "molta_nozzle_fluid";

    /** Permanent dwarven forge-tempered flag carried by a quenched tool, weapon or armour piece. */
    public static final String FORGE_TEMPERED = "molta_forge_tempered";

    /** Vanilla 1.20.1 block entity data key ({@code BlockEntityTag}). */
    public static final String BLOCK_ENTITY_DATA = "BlockEntityTag";

    /** Custom payload key used for arbitrary item tag data. */
    public static final String CUSTOM_DATA = "CustomData";

    private MoltaComponents() {
    }
}
