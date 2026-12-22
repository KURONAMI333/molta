package com.kuronami.molta.logic;

/**
 * Dwarven forge-tempering rules (pure Java, no Minecraft types).
 *
 * <p>Quenching a fresh tool, weapon or armour piece in coolant or catalyst oil
 * tempers it: the item carries a permanent tempered flag that adds a small
 * combat or mining bonus and heals a quarter of its maximum durability. A
 * piece that is already tempered only receives the old coolant repair.
 */
public final class ForgeTemperLogic {

    /** Fluid consumed from the quenching bath for one tempering. */
    public static final int TEMPER_FLUID_MB = 250;
    /** Golden sparks thrown when a fresh piece tempers. */
    public static final int TEMPER_SPARK_COUNT = 4;
    /** Attack damage added to tempered weapons. */
    public static final double WEAPON_DAMAGE_BONUS = 1.5D;
    /** Mining speed factor of tempered tools. */
    public static final float TOOL_SPEED_BONUS = 1.15F;
    /** Armour toughness added to tempered armour. */
    public static final double ARMOR_TOUGHNESS_BONUS = 1.0D;
    /** Share of maximum durability restored when a fresh piece tempers. */
    public static final double TEMPER_REPAIR_FRACTION = 0.25D;

    private ForgeTemperLogic() {
    }

    /** True when the item belongs to a gear category that benefits from tempering. */
    public static boolean isTemperableGear(boolean weapon, boolean miningTool, boolean armor) {
        return weapon || miningTool || armor;
    }

    /** An eligible gear item that is not tempered yet becomes tempered on a quench. */
    public static boolean isTemperCandidate(boolean eligibleGear, boolean alreadyTempered) {
        return eligibleGear && !alreadyTempered;
    }

    /** Durability restored when a fresh piece tempers. */
    public static int temperedDurabilityHeal(int maxDamage) {
        if (maxDamage <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(maxDamage * TEMPER_REPAIR_FRACTION));
    }

    /** Extra main-hand attack damage for a tempered weapon, 0 for anything else. */
    public static double weaponDamageBonus(boolean weapon, boolean tempered) {
        return weapon && tempered ? WEAPON_DAMAGE_BONUS : 0.0D;
    }

    /** Extra armour toughness for tempered armour, 0 for anything else. */
    public static double armorToughnessBonus(boolean armor, boolean tempered) {
        return armor && tempered ? ARMOR_TOUGHNESS_BONUS : 0.0D;
    }

    /** Mining speed of a tempered tool; other items and non-positive speeds stay unchanged. */
    public static float miningSpeed(boolean tool, boolean tempered, float baseSpeed) {
        return tool && tempered && baseSpeed > 0.0F ? baseSpeed * TOOL_SPEED_BONUS : baseSpeed;
    }

    /** True when the quench fluid can temper or repair a piece. */
    public static boolean acceptsQuenchFluid(boolean coolantFluid, boolean catalystOil, int availableMb) {
        return (coolantFluid || catalystOil) && availableMb >= TEMPER_FLUID_MB;
    }
}
