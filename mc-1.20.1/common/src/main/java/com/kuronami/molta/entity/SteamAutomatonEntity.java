package com.kuronami.molta.entity;

import com.kuronami.molta.Molta;
import com.kuronami.molta.item.HandheldNozzleItem;
import com.kuronami.molta.item.PortableSteamBoilerItem;
import com.kuronami.molta.item.SteamPileHammerItem;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.menu.SteamAutomatonMenu;
import com.kuronami.molta.sound.MoltaSoundCues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.logic.MoltaItemPayload;
import com.kuronami.molta.transfer.MoltaItemInventory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.keyframe.event.SoundKeyframeEvent;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Steam automaton: a combat-focused steam golem with a 24-slot loadout
 * (weapon, shield, solid fuel, three free modules, eighteen satchel slots).
 * Behavior follows/guards/waits according to its {@link BehaviorMode}.
 * Owned automatons that take lethal damage fall into broken dormancy
 * instead of dying and are repaired with iron or cast iron ingots.
 */
public class SteamAutomatonEntity extends PathfinderMob implements GeoEntity, MenuProvider {

    /** Internal steam capacity (mB). Freshly summoned automatons start full. */
    public static final int STEAM_CAPACITY_MB = 4_000;
    /** Steam spent per work action (a melee hit). */
    public static final int WORK_STEAM_MB = 60;
    /** Steam spent per 20 ticks while moving. */
    public static final int MOVE_STEAM_PER_20_TICKS = 2;
    /** Below this charge the automaton seeks a charging stand. */
    public static final int LOW_STEAM_MB = STEAM_CAPACITY_MB / 5;
    /** Steam restored by one fuel item consumed from the fuel slot. */
    public static final int FUEL_STEAM_MB = 1_200;
    /** Emergency steam from a hammer strike on a dormant unowned automaton. */
    public static final int EMERGENCY_STEAM_MB = 800;
    /** Ranged nozzle attack parameters. */
    public static final int NOZZLE_RANGE_BLOCKS = 12;
    public static final int NOZZLE_STEAM_MB = 25;
    public static final float NOZZLE_DAMAGE = 5.0F;
    public static final int NOZZLE_COOLDOWN_TICKS = 30;
    public static final double HAMMER_SWEEP_RADIUS = 3.5D;
    /** Cached block-entity scan interval (ticks). */
    public static final long CACHE_REFRESH_TICKS = 60L;
    /** Charging-stand cache radius around home (blocks). */
    public static final int STAND_CACHE_RADIUS_BLOCKS = 16;
    /** Follow distances for FOLLOW mode. */
    private static final double FOLLOW_START_DISTANCE_SQ = 5.0D * 5.0D;
    private static final double FOLLOW_TELEPORT_DISTANCE_SQ = 16.0D * 16.0D;
    /** Guard patrol radius around home (blocks). */
    private static final double GUARD_RADIUS_SQ = 14.0D * 14.0D;
    /** Shield taunt radius (blocks). */
    private static final double TAUNT_RADIUS = 8.0D;
    /** Creeper safe nozzle push minimum distance (blocks). */
    private static final double CREEPER_SAFE_DISTANCE_SQ = 6.0D * 6.0D;

    /** Loadout slot indices. */
    public static final int SLOT_WEAPON = 0;
    public static final int SLOT_SHIELD = 1;
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_MODULE_START = 3;
    public static final int SLOT_MODULE_COUNT = 3;
    public static final int SLOT_SATCHEL_START = 6;
    public static final int SLOT_SATCHEL_COUNT = 18;
    public static final int TOTAL_SLOTS = 24;

    /** Item NBT key storing the automaton snapshot inside a recovered core. */
    public static final String CORE_SNAPSHOT_KEY = "MoltaAutomatonSnapshot";

    /** Block tag the drill arm refuses to touch (see ModBlockTagsProvider). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> DRILL_BLACKLIST =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    new ResourceLocation(Molta.MODID, "drill_blacklist"));

    /** Behavior modes selected from the automaton menu. */
    public enum BehaviorMode {
        FOLLOW,
        GUARD,
        WAIT;

        public BehaviorMode next() {
            BehaviorMode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    /** Equipment summary shown as GeckoLib bones and on the Jade tooltip. */
    public enum Attachment {
        NONE,
        GUARD,
        NOZZLE,
        HAMMER
    }

    public static final double BASE_ATTACK_DAMAGE = 8.0D;

    private static final ResourceLocation SHIELD_ARMOR_MODIFIER =
            new ResourceLocation(Molta.MODID, "shield_armor");
    private static final ResourceLocation SHIELD_KNOCKBACK_MODIFIER =
            new ResourceLocation(Molta.MODID, "shield_knockback");
    private static final ResourceLocation WEAPON_ATTACK_MODIFIER =
            new ResourceLocation(Molta.MODID, "weapon_attack_damage");
    private static final ResourceLocation AUTO_EJECT_SPEED_MODIFIER =
            new ResourceLocation(Molta.MODID, "auto_eject_speed");

    private static final EntityDataAccessor<Boolean> PLAYER_CREATED =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_ANIM_TICKS =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> HOME_POS =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> STEAM_MB =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DORMANT =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BROKEN_DORMANT =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGING =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACHMENT =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CORE_UPGRADED =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BEHAVIOR_MODE =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HAS_SHIELD =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ATTACK_ANIM_DURATION = 12;

    /** Guide-screen preview: loop the walk animation and stay silent. */
    private boolean previewWalk;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.steam_automaton.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.steam_automaton.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.steam_automaton.attack");
    private static final RawAnimation DORMANT_ANIM = RawAnimation.begin().thenLoop("animation.steam_automaton.dormant");
    private static final RawAnimation CHARGE_ANIM = RawAnimation.begin().thenLoop("animation.steam_automaton.charge");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private UUID ownerUuid;
    private int nozzleCooldown;
    private final java.util.List<BlockPos> cachedChargingStandPositions = new java.util.ArrayList<>();

    private final MoltaItemInventory loadout = new MoltaItemInventory(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            super.onContentsChanged(slot);
            refreshEquipmentModifiers();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isSlotValid(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            if (slot == SLOT_FUEL || (slot >= SLOT_SATCHEL_START && slot < SLOT_SATCHEL_START + SLOT_SATCHEL_COUNT)) {
                return 64;
            }
            return 1;
        }
    };

    public SteamAutomatonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 20.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(PLAYER_CREATED, false);
        this.entityData.define(ATTACK_ANIM_TICKS, 0);
        this.entityData.define(HOME_POS, Optional.empty());
        this.entityData.define(STEAM_MB, STEAM_CAPACITY_MB);
        this.entityData.define(DORMANT, false);
        this.entityData.define(BROKEN_DORMANT, false);
        this.entityData.define(CHARGING, false);
        this.entityData.define(ATTACHMENT, Attachment.NONE.ordinal());
        this.entityData.define(CORE_UPGRADED, false);
        this.entityData.define(BEHAVIOR_MODE, BehaviorMode.GUARD.ordinal());
        this.entityData.define(HAS_SHIELD, false);
    }

    // -- loadout API -----------------------------------------------------------

    /** Mutable 24-slot loadout backing the automaton menu. */
    public MoltaItemInventory getLoadout() {
        return loadout;
    }

    public boolean isSlotValid(int slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return true;
        }
        if (slot == SLOT_WEAPON) {
            return isWeaponItem(stack);
        }
        if (slot == SLOT_SHIELD) {
            return isShieldItem(stack);
        }
        if (slot == SLOT_FUEL) {
            return isSolidFuel(stack);
        }
        if (slot >= SLOT_MODULE_START && slot < SLOT_MODULE_START + SLOT_MODULE_COUNT) {
            return isModuleItem(stack);
        }
        if (slot >= SLOT_SATCHEL_START && slot < SLOT_SATCHEL_START + SLOT_SATCHEL_COUNT) {
            return isSatchelItem(stack);
        }
        return false;
    }

    public boolean isWeaponItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof SwordItem
                || item instanceof AxeItem
                || item instanceof TridentItem
                || item instanceof SteamPileHammerItem
                || item instanceof HandheldNozzleItem;
    }

    public boolean isShieldItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof ShieldItem;
    }

    public boolean isModuleItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(ModItems.STEAM_SAVER_VALVE.get())
                || stack.is(ModItems.COOLING_JACKET.get())
                || stack.is(ModItems.AUTO_EJECT_GEAR.get())
                || stack.is(ModItems.CORE_AUTOMATON_UPGRADE.get());
    }

    private boolean isSatchelItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (MoltaItemData.getBlockEntityData(stack) != null) {
            return false;
        }
        if (stack.getItem() instanceof com.kuronami.molta.item.SteamAutomatonCoreItem) {
            return false;
        }
        if (!stack.getItem().canFitInsideContainerItems()) {
            return false;
        }
        return true;
    }

    private boolean hasModule(Item item) {
        for (int slot = SLOT_MODULE_START; slot < SLOT_MODULE_START + SLOT_MODULE_COUNT; slot++) {
            if (loadout.getStackInSlot(slot).is(item)) {
                return true;
            }
        }
        return false;
    }

    private int countModule(Item item) {
        int count = 0;
        for (int slot = SLOT_MODULE_START; slot < SLOT_MODULE_START + SLOT_MODULE_COUNT; slot++) {
            if (loadout.getStackInSlot(slot).is(item)) {
                count++;
            }
        }
        return count;
    }

    private boolean hasCoolingJacket() {
        return hasModule(ModItems.COOLING_JACKET.get());
    }

    private boolean hasNozzleWeapon() {
        return loadout.getStackInSlot(SLOT_WEAPON).getItem() instanceof HandheldNozzleItem;
    }

    private boolean isSteamPileHammer(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof SteamPileHammerItem;
    }

    /** True when a shield is fitted in the shield slot. */
    public boolean hasShield() {
        return entityData.get(HAS_SHIELD);
    }

    /** True when a core automaton upgrade module is fitted. */
    public boolean isCoreUpgraded() {
        return entityData.get(CORE_UPGRADED);
    }

    public void setCoreUpgraded(boolean upgraded) {
        // Kept for compatibility; the module slot is the single source of truth.
        entityData.set(CORE_UPGRADED, upgraded);
    }

    /** Recomputes attribute modifiers and synced equipment state from the loadout. */
    public void refreshEquipmentModifiers() {
        ItemStack weapon = loadout.getStackInSlot(SLOT_WEAPON);
        ItemStack shield = loadout.getStackInSlot(SLOT_SHIELD);
        boolean equippedShield = isShieldItem(shield);

        Attachment attachment = Attachment.NONE;
        if (equippedShield) {
            attachment = Attachment.GUARD;
        } else if (weapon.getItem() instanceof HandheldNozzleItem) {
            attachment = Attachment.NOZZLE;
        } else if (weapon.getItem() instanceof SteamPileHammerItem) {
            attachment = Attachment.HAMMER;
        }
        entityData.set(ATTACHMENT, attachment.ordinal());
        entityData.set(HAS_SHIELD, equippedShield);
        entityData.set(CORE_UPGRADED, hasModule(ModItems.CORE_AUTOMATON_UPGRADE.get()));

        double weaponAttack = computeWeaponAttackDamage(weapon);
        double attackDelta = weaponAttack - BASE_ATTACK_DAMAGE;

        double armorDelta = equippedShield ? 3.0D : 0.0D;
        setModifier(getAttribute(Attributes.ARMOR), SHIELD_ARMOR_MODIFIER, armorDelta);
        double knockbackDelta = equippedShield ? 0.15D : 0.0D;
        setModifier(getAttribute(Attributes.KNOCKBACK_RESISTANCE), SHIELD_KNOCKBACK_MODIFIER, knockbackDelta);
        setModifier(getAttribute(Attributes.ATTACK_DAMAGE), WEAPON_ATTACK_MODIFIER, attackDelta);
        int gears = countModule(ModItems.AUTO_EJECT_GEAR.get());
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(modifierUuid(AUTO_EJECT_SPEED_MODIFIER));
            if (gears > 0) {
                speed.addPermanentModifier(new AttributeModifier(modifierUuid(AUTO_EJECT_SPEED_MODIFIER),
                        AUTO_EJECT_SPEED_MODIFIER.toString(), 0.12D * gears,
                        AttributeModifier.Operation.MULTIPLY_BASE));
            }
        }

        if (getHealth() > getMaxHealth()) {
            setHealth(getMaxHealth());
        }
        int capacity = getMaxSteamMb();
        if (getSteamMb() > capacity) {
            entityData.set(STEAM_MB, capacity);
        }
    }

    private double computeWeaponAttackDamage(ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) {
            return BASE_ATTACK_DAMAGE;
        }
        if (isSteamPileHammer(weapon)) {
            return 11.0D;
        }
        if (weapon.getItem() instanceof SwordItem
                || weapon.getItem() instanceof AxeItem
                || weapon.getItem() instanceof TridentItem) {
            double bonus = weaponAttackBonus(weapon);
            return Math.min(13.0D, 4.0D + bonus * 0.75D);
        }
        return BASE_ATTACK_DAMAGE;
    }

    private static double weaponAttackBonus(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0D;
        }
        var modifiers = stack.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        double[] bonus = {0.0D};
        modifiers.forEach((attribute, modifier) -> {
            if (attribute == Attributes.ATTACK_DAMAGE
                    && modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                bonus[0] += modifier.getAmount();
            }
        });
        return bonus[0];
    }

    private static void setModifier(@Nullable AttributeInstance instance,
            ResourceLocation id, double amount) {
        if (instance == null) {
            return;
        }
        instance.removeModifier(modifierUuid(id));
        if (Math.abs(amount) > 1.0E-6D) {
            instance.addPermanentModifier(new AttributeModifier(modifierUuid(id), id.toString(),
                    amount, AttributeModifier.Operation.ADDITION));
        }
    }

    private static UUID modifierUuid(ResourceLocation id) {
        return UUID.nameUUIDFromBytes(id.toString().getBytes(StandardCharsets.UTF_8));
    }

    // -- behavior mode ---------------------------------------------------------

    public BehaviorMode getBehaviorMode() {
        BehaviorMode[] values = BehaviorMode.values();
        int ordinal = entityData.get(BEHAVIOR_MODE);
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : BehaviorMode.GUARD;
    }

    public void setBehaviorMode(BehaviorMode mode) {
        BehaviorMode next = mode == null ? BehaviorMode.GUARD : mode;
        entityData.set(BEHAVIOR_MODE, next.ordinal());
    }

    public BehaviorMode cycleBehaviorMode() {
        BehaviorMode next = getBehaviorMode().next();
        setBehaviorMode(next);
        return next;
    }

    /** True while standing in WAIT mode (used as the waiting state for tooltips). */
    public boolean isWaiting() {
        return getBehaviorMode() == BehaviorMode.WAIT;
    }

    public boolean isGuarding() {
        return getBehaviorMode() == BehaviorMode.GUARD;
    }

    // -- synced state ---------------------------------------------------------

    /** True when a player placed this automaton from a core. */
    public boolean isPlayerCreated() {
        return entityData.get(PLAYER_CREATED);
    }

    public void setPlayerCreated(boolean playerCreated) {
        entityData.set(PLAYER_CREATED, playerCreated);
    }

    /** Home position the automaton guards and patrols around, when set. */
    public Optional<BlockPos> getHomePos() {
        return entityData.get(HOME_POS);
    }

    public void setHomePos(@Nullable BlockPos homePos) {
        entityData.set(HOME_POS, Optional.ofNullable(homePos));
    }

    /** Remaining ticks of the attack animation (synced for the client). */
    public int getAttackAnimTicks() {
        return entityData.get(ATTACK_ANIM_TICKS);
    }

    // -- internal steam / dormancy --------------------------------------------

    public int getSteamMb() {
        return entityData.get(STEAM_MB);
    }

    /** Internal steam capacity, doubled by the core automaton upgrade module. */
    public int getMaxSteamMb() {
        return isCoreUpgraded() ? STEAM_CAPACITY_MB * 2 : STEAM_CAPACITY_MB;
    }

    /** Low-steam threshold scaled to the current capacity. */
    public int getLowSteamMb() {
        return getMaxSteamMb() / 5;
    }

    /** Steam-cost multiplier from fitted steam saver valves (max -60%). */
    public double getSteamCostMultiplier() {
        int valves = countModule(ModItems.STEAM_SAVER_VALVE.get());
        return 1.0D - Math.min(0.60D, 0.25D * valves);
    }

    /** Applies the steam saver valve discount to a base steam cost. */
    public int getEffectiveSteamCost(int baseCost) {
        if (baseCost <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(baseCost * getSteamCostMultiplier()));
    }

    /** Goal interval multiplier: configured work speed. */
    public double getWorkSpeedMultiplier() {
        return com.kuronami.molta.config.MoltaConfig.automatonWorkSpeedPercent() / 100.0D;
    }

    /**
     * Work interval scaled by the configured work speed: 100 keeps the base
     * ticks, never below one tick.
     */
    public int effectiveWorkDelay(int baseTicks) {
        int percent = (int) Math.round(100.0D * getWorkSpeedMultiplier());
        return com.kuronami.molta.config.MoltaConfig.scaleWorkInterval(baseTicks, percent);
    }

    /** Sets internal steam; reaching zero drops the automaton into dormancy. */
    public void setSteamMb(int steamMb) {
        int clamped = Math.max(0, Math.min(getMaxSteamMb(), steamMb));
        entityData.set(STEAM_MB, clamped);
        if (clamped <= 0) {
            setDormant(true);
        }
    }

    /** Adds steam up to capacity; returns the amount actually added. */
    public int addSteamMb(int amount) {
        if (amount <= 0) {
            return 0;
        }
        int before = getSteamMb();
        int after = Math.min(getMaxSteamMb(), before + amount);
        entityData.set(STEAM_MB, after);
        return after - before;
    }

    /** Spends steam (with valve discount); at zero it goes dormant. */
    public int consumeSteamMb(int amount) {
        if (amount <= 0 || isDormant() || getSteamMb() <= 0) {
            return 0;
        }
        int cost = getEffectiveSteamCost(amount);
        int spent = Math.min(cost, getSteamMb());
        int remaining = getSteamMb() - spent;
        entityData.set(STEAM_MB, remaining);
        if (remaining <= 0) {
            setDormant(true);
        }
        return spent;
    }

    public boolean isDormant() {
        return entityData.get(DORMANT);
    }

    public void setDormant(boolean dormant) {
        entityData.set(DORMANT, dormant);
        if (dormant && !level().isClientSide) {
            getNavigation().stop();
            setTarget(null);
            setCharging(false);
        }
    }

    /** True when the automaton took lethal damage and fell into broken dormancy. */
    public boolean isBrokenDormant() {
        return entityData.get(BROKEN_DORMANT);
    }

    private void setBrokenDormant(boolean broken) {
        entityData.set(BROKEN_DORMANT, broken);
    }

    public boolean isCharging() {
        return entityData.get(CHARGING);
    }

    public void setCharging(boolean charging) {
        entityData.set(CHARGING, charging);
    }

    // -- ownership / attachment -------------------------------------------------

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public boolean isOwner(Player player) {
        return player != null && ownerUuid != null && ownerUuid.equals(player.getUUID());
    }

    public Attachment getAttachment() {
        Attachment[] values = Attachment.values();
        int ordinal = entityData.get(ATTACHMENT);
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : Attachment.NONE;
    }

    // -- nearby charging stand cache -------------------------------------------

    public List<BlockPos> getCachedChargingStandPositions() {
        return List.copyOf(cachedChargingStandPositions);
    }

    /** Refreshes cached charging stands in the 3x3 chunks around home. */
    public void refreshNearbyCache() {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        cachedChargingStandPositions.clear();
        BlockPos center = getHomePos().orElseGet(this::blockPosition);
        int centerChunkX = net.minecraft.core.SectionPos.blockToSectionCoord(center.getX());
        int centerChunkZ = net.minecraft.core.SectionPos.blockToSectionCoord(center.getZ());
        for (int cx = centerChunkX - 1; cx <= centerChunkX + 1; cx++) {
            for (int cz = centerChunkZ - 1; cz <= centerChunkZ + 1; cz++) {
                if (!serverLevel.hasChunk(cx, cz)) {
                    continue;
                }
                ChunkAccess chunk = serverLevel.getChunk(cx, cz,
                        net.minecraft.world.level.chunk.ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                    if (chunk.getBlockEntity(pos) instanceof com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity) {
                        int dx = pos.getX() - center.getX();
                        int dy = pos.getY() - center.getY();
                        int dz = pos.getZ() - center.getZ();
                        if (dx * dx + dy * dy + dz * dz <= STAND_CACHE_RADIUS_BLOCKS * STAND_CACHE_RADIUS_BLOCKS) {
                            cachedChargingStandPositions.add(pos.immutable());
                        }
                    }
                }
            }
        }
    }

    /** True for solid furnace fuels (items a boiler slot accepts). */
    public static boolean isSolidFuel(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && MoltaPlatform.get().getBurnTime(stack, RecipeType.SMELTING) > 0;
    }

    // -- AI -------------------------------------------------------------------

    private boolean canAct() {
        return !isDormant() && !isBrokenDormant();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.canAct() && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.canAct()
                        && SteamAutomatonEntity.this.getBehaviorMode() != BehaviorMode.WAIT
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return SteamAutomatonEntity.this.canAct()
                        && SteamAutomatonEntity.this.getBehaviorMode() != BehaviorMode.WAIT
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new AutomatonRefillSteamGoal(this));
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this));
        this.goalSelector.addGoal(4, new MoveTowardsTargetGoal(this, 0.9D, 32.0F) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.canAct()
                        && SteamAutomatonEntity.this.getBehaviorMode() != BehaviorMode.WAIT
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return SteamAutomatonEntity.this.canAct()
                        && SteamAutomatonEntity.this.getBehaviorMode() != BehaviorMode.WAIT
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new ReturnHomeGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.canAct()
                        && SteamAutomatonEntity.this.getBehaviorMode() == BehaviorMode.GUARD
                        && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.canAct() && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.canAct() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, SteamAutomatonEntity.class) {
            @Override
            public boolean canUse() {
                return SteamAutomatonEntity.this.getBehaviorMode() != BehaviorMode.WAIT && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> e instanceof Enemy && !(e instanceof Creeper)
                        && SteamAutomatonEntity.this.canAct()
                        && SteamAutomatonEntity.this.getBehaviorMode() != BehaviorMode.WAIT));
    }

    /** Follows the owner in FOLLOW mode and returns home in GUARD mode. */
    private static class FollowOwnerGoal extends Goal {
        private final SteamAutomatonEntity automaton;

        FollowOwnerGoal(SteamAutomatonEntity automaton) {
            this.automaton = automaton;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!automaton.canAct() || automaton.getBehaviorMode() != BehaviorMode.FOLLOW) {
                return false;
            }
            if (automaton.getTarget() != null || automaton.ownerUuid == null) {
                return false;
            }
            Player owner = automaton.getOwnerPlayer();
            return owner != null && owner.isAlive()
                    && automaton.distanceToSqr(owner) > FOLLOW_START_DISTANCE_SQ;
        }

        @Override
        public boolean canContinueToUse() {
            if (!automaton.canAct() || automaton.getBehaviorMode() != BehaviorMode.FOLLOW) {
                return false;
            }
            if (automaton.getTarget() != null || automaton.ownerUuid == null) {
                return false;
            }
            Player owner = automaton.getOwnerPlayer();
            return owner != null && owner.isAlive()
                    && automaton.distanceToSqr(owner) > 2.5D * 2.5D;
        }

        @Override
        public void start() {
            moveTowardOwner();
        }

        @Override
        public void tick() {
            Player owner = automaton.getOwnerPlayer();
            if (owner == null) {
                return;
            }
            if (automaton.distanceToSqr(owner) > FOLLOW_TELEPORT_DISTANCE_SQ) {
                automaton.teleportNear(owner);
            } else if (automaton.getNavigation().isDone()) {
                moveTowardOwner();
            }
        }

        private void moveTowardOwner() {
            Player owner = automaton.getOwnerPlayer();
            if (owner != null) {
                automaton.getNavigation().moveTo(owner.getX(), owner.getY(), owner.getZ(), 1.15D);
            }
        }
    }

    /** Walks back home once it has drifted more than 14 blocks away in GUARD mode. */
    private static class ReturnHomeGoal extends Goal {
        private final SteamAutomatonEntity automaton;

        ReturnHomeGoal(SteamAutomatonEntity automaton) {
            this.automaton = automaton;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!automaton.canAct() || automaton.getBehaviorMode() != BehaviorMode.GUARD) {
                return false;
            }
            if (automaton.getTarget() != null) {
                return false;
            }
            Optional<BlockPos> home = automaton.getHomePos();
            if (home.isEmpty()) {
                return false;
            }
            return automaton.distanceToSqr(Vec3.atCenterOf(home.get())) > GUARD_RADIUS_SQ;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            moveHome();
        }

        @Override
        public void tick() {
            if (automaton.getNavigation().isDone()) {
                moveHome();
            }
        }

        private void moveHome() {
            automaton.getHomePos().ifPresent(home -> {
                PathNavigation navigation = automaton.getNavigation();
                navigation.moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 1.0D);
            });
        }
    }

    @Nullable
    private Player getOwnerPlayer() {
        if (ownerUuid == null || level().isClientSide) {
            return null;
        }
        return level().getPlayerByUUID(ownerUuid);
    }

    /** Teleports beside the owner at a safe spot and resets fall distance. */
    private void teleportNear(Player owner) {
        for (int attempt = 0; attempt < 12; attempt++) {
            int dx = random.nextInt(7) - 3;
            int dz = random.nextInt(7) - 3;
            BlockPos candidate = owner.blockPosition().offset(dx, 0, dz);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos feet = candidate.above(dy);
                if (!level().getBlockState(feet).isAir() || !level().getBlockState(feet.above()).isAir()) {
                    continue;
                }
                if (!level().getBlockState(feet.below()).isSolid()) {
                    continue;
                }
                if (randomTeleport(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D, false)) {
                    setHomePos(blockPosition());
                    return;
                }
            }
        }
        moveTo(owner.getX(), owner.getY(), owner.getZ(), getYRot(), getXRot());
    }

    // -- tick / effects ---------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!isDormant()) {
                tickClientSteam();
            }
            return;
        }
        int ticks = entityData.get(ATTACK_ANIM_TICKS);
        if (ticks > 0) {
            entityData.set(ATTACK_ANIM_TICKS, ticks - 1);
        }
        if (nozzleCooldown > 0) {
            nozzleCooldown--;
        }
        if (isBrokenDormant()) {
            getNavigation().stop();
            setDeltaMovement(Vec3.ZERO);
            setRemainingFireTicks(0);
            if (tickCount % 20 == 0) {
                setTarget(null);
            }
            return;
        }
        if (tickCount % 10 == 0 && !isCharging() && getSteamMb() <= getMaxSteamMb() / 4) {
            tryAutoFuel();
        }
        if (isCoreUpgraded() && getHealth() < getMaxHealth() && tickCount % 60 == 0) {
            heal(1.0F);
        }
        if (isCharging() && getHealth() < getMaxHealth() && tickCount % 60 == 0) {
            heal(1.0F);
        }
        if (isDormant()) {
            getNavigation().stop();
            if (tickCount % 20 == 0) {
                setTarget(null);
            }
            return;
        }
        if (tickCount % 20 == 0) {
            if (!isWaiting()) {
                tickShieldTaunt();
            }
            if (getNavigation().isInProgress()) {
                consumeSteamMb(MOVE_STEAM_PER_20_TICKS);
            }
        }
        if (!isWaiting() && hasNozzleWeapon() && nozzleCooldown <= 0) {
            tickNozzleAttack();
        }
        if (level().getGameTime() % CACHE_REFRESH_TICKS == 0L) {
            refreshNearbyCache();
        }
    }

    /** Consumes one solid fuel item from the fuel slot when steam runs low. */
    private void tryAutoFuel() {
        ItemStack fuel = loadout.getStackInSlot(SLOT_FUEL);
        if (!isSolidFuel(fuel)) {
            return;
        }
        boolean wasDormant = isDormant();
        ItemStack remaining = fuel.copy();
        remaining.shrink(1);
        loadout.setStackInSlot(SLOT_FUEL, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
        addSteamMb(FUEL_STEAM_MB);
        if (wasDormant && getSteamMb() > 0) {
            setDormant(false);
        }
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.2D, getZ(),
                    8, 0.3D, 0.3D, 0.3D, 0.05D);
        }
        MoltaSoundCues.playSteamPuff(level(), blockPosition(), SoundSource.PLAYERS, 0.35F, 1.0F);
    }

    /** Pulls nearby hostile mobs onto this automaton while a shield is fitted. */
    private void tickShieldTaunt() {
        if (!hasShield()) {
            return;
        }
        List<Mob> nearby = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(TAUNT_RADIUS),
                mob -> mob instanceof Enemy && mob.isAlive() && mob != this
                        && distanceToSqr(mob) <= TAUNT_RADIUS * TAUNT_RADIUS);
        for (Mob mob : nearby) {
            if (mob.getTarget() != this) {
                mob.setTarget(this);
            }
        }
    }

    /** Fires a steam jet at a valid enemy in range when the nozzle is equipped. */
    private void tickNozzleAttack() {
        if (getSteamMb() < getEffectiveSteamCost(NOZZLE_STEAM_MB)) {
            return;
        }
        LivingEntity target = findNozzleTarget();
        if (target != null && hasLineOfSight(target)) {
            lookAt(target, 30.0F, 30.0F);
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            fireNozzleAt(target);
        }
    }

    @Nullable
    private LivingEntity findNozzleTarget() {
        double rangeSq = (double) NOZZLE_RANGE_BLOCKS * NOZZLE_RANGE_BLOCKS;
        List<LivingEntity> candidates = level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(NOZZLE_RANGE_BLOCKS, 8.0D, NOZZLE_RANGE_BLOCKS),
                e -> e != this && e.isAlive() && e instanceof Enemy && distanceToSqr(e) <= rangeSq);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : candidates) {
            double distSq = distanceToSqr(candidate);
            double score = distSq;
            if (candidate instanceof Creeper) {
                if (distSq < CREEPER_SAFE_DISTANCE_SQ) {
                    continue;
                }
                score += 20.0D;
            } else if (candidate instanceof Phantom || candidate instanceof AbstractSkeleton) {
                score -= 40.0D;
            }
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private void fireNozzleAt(LivingEntity target) {
        int spent = consumeSteamMb(NOZZLE_STEAM_MB);
        if (spent <= 0) {
            return;
        }
        nozzleCooldown = NOZZLE_COOLDOWN_TICKS;
        entityData.set(ATTACK_ANIM_TICKS, ATTACK_ANIM_DURATION);
        target.hurt(damageSources().mobAttack(this), NOZZLE_DAMAGE);
        Vec3 away = target.position().subtract(position());
        Vec3 horizontal = new Vec3(away.x, 0.0D, away.z);
        if (horizontal.lengthSqr() > 1.0E-6D) {
            Vec3 push = horizontal.normalize().scale(1.4D);
            target.push(push.x, 0.55D, push.z);
            target.hurtMarked = true;
        }
        MoltaSoundCues.playSteamPuff(level(), blockPosition(), SoundSource.HOSTILE, 0.7F, 0.8F);
        if (level() instanceof ServerLevel serverLevel) {
            Vec3 start = position().add(0.0D, 1.2D, 0.0D);
            Vec3 end = target.position().add(0.0D, 1.0D, 0.0D);
            for (int step = 1; step <= 6; step++) {
                Vec3 point = start.lerp(end, step / 6.0D);
                serverLevel.sendParticles(ModParticles.STEAM_JET.get(), point.x, point.y, point.z,
                        3, 0.1D, 0.1D, 0.1D, 0.02D);
            }
        }
    }

    /** Thin steam wisps (and the odd flame) from the two rear chimneys. */
    private void tickClientSteam() {
        if (random.nextInt(5) != 0) {
            return;
        }
        Vec3 look = getLookAngle();
        Vec3 forward = new Vec3(look.x, 0.0D, look.z);
        if (forward.lengthSqr() < 1.0E-6D) {
            forward = Vec3.directionFromRotation(0.0F, getYRot());
        }
        forward = new Vec3(forward.x, 0.0D, forward.z).normalize();
        Vec3 back = forward.scale(-0.35D);
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        for (double side : new double[]{-0.22D, 0.22D}) {
            Vec3 chimney = position().add(back).add(right.scale(side)).add(0.0D, 1.45D, 0.0D);
            level().addParticle(ModParticles.STEAM_WISP.get(), chimney.x, chimney.y, chimney.z, 0.0D, 0.05D, 0.0D);
            if (random.nextInt(6) == 0) {
                level().addParticle(ParticleTypes.SMALL_FLAME, chimney.x, chimney.y, chimney.z, 0.0D, 0.06D, 0.0D);
            }
        }
        if (isCoreUpgraded()) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            level().addParticle(ModParticles.EMBER_MOTE.get(),
                    getX() + Math.cos(angle) * 0.3D, getY() + 0.95D, getZ() + Math.sin(angle) * 0.3D,
                    0.0D, 0.035D, 0.0D);
        }
    }

    // -- interaction ------------------------------------------------------------

    /** Steam-wake effects shared by the repair and emergency-hammer paths. */
    private void playWakeEffects(boolean ring) {
        MoltaSoundCues.playAutomatonCharge(level(), blockPosition(), SoundSource.PLAYERS, 0.50F, 1.0F);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.2D, getZ(),
                    12, 0.3D, 0.3D, 0.3D, 0.05D);
            if (ring) {
                serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), getX(), getY() + 0.4D, getZ(),
                        3, 0.3D, 0.3D, 0.3D, 0.05D);
            }
        }
    }

    /** Claims an unowned automaton for {@code player}. */
    private void claimIfUnowned(Player player) {
        if (ownerUuid == null) {
            ownerUuid = player.getUUID();
            setPlayerCreated(true);
        }
    }

    /**
     * Repairs a broken dormant automaton: restores half health, clears the
     * broken state and refills 800 mB of steam. Called after consuming the ingot.
     */
    public void repairFromBrokenDormancy() {
        setBrokenDormant(false);
        entityData.set(STEAM_MB, 0);
        setDormant(false);
        setHealth(Math.min(getMaxHealth(), Math.max(1.0F, getMaxHealth() * 0.5F)));
        addSteamMb(EMERGENCY_STEAM_MB);
        playWakeEffects(true);
    }

    /** Builds a core stack carrying this automaton's full snapshot. */
    public ItemStack createRecoveredCoreStack() {
        ItemStack coreStack = new ItemStack(ModItems.STEAM_AUTOMATON_CORE.get());
        CompoundTag custom = new CompoundTag();
        CompoundTag snapshot = new CompoundTag();
        writeCoreSnapshot(snapshot);
        custom.put(CORE_SNAPSHOT_KEY, snapshot);
        MoltaItemPayload.set(coreStack, custom);
        return coreStack;
    }

    /**
     * Only the owner (or a creative player) may pick an automaton up with the
     * smithing hammer. The player-created relaxation applies to unowned
     * automatons only.
     */
    private boolean canRecoverWithHammer(Player player) {
        if (isOwner(player) || player.getAbilities().instabuild) {
            return true;
        }
        return ownerUuid == null && isPlayerCreated();
    }

    private void recoverToCore(Player player) {
        ItemStack coreStack = createRecoveredCoreStack();
        if (!player.getInventory().add(coreStack)) {
            player.drop(coreStack, false);
        }
        MoltaSoundCues.playValveTurn(level(), blockPosition(), SoundSource.PLAYERS, 0.40F, 1.0F);
        discard();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;

        if (isBrokenDormant()) {
            if (isOwner(player) && (held.is(Items.IRON_INGOT) || held.is(ModItems.CAST_IRON_INGOT.get()))) {
                if (!client) {
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    repairFromBrokenDormancy();
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (held.getItem() instanceof SmithingHammerItem
                    && player.isShiftKeyDown()
                    && canRecoverWithHammer(player)) {
                if (!client) {
                    recoverToCore(player);
                }
                return InteractionResult.sidedSuccess(client);
            }
            return InteractionResult.PASS;
        }

        if (held.getItem() instanceof SmithingHammerItem && player.isShiftKeyDown()) {
            if (canRecoverWithHammer(player)) {
                if (!client) {
                    recoverToCore(player);
                }
                return InteractionResult.sidedSuccess(client);
            }
        }

        if (held.getItem() instanceof PortableSteamBoilerItem && isOwner(player)
                && (getSteamMb() < getMaxSteamMb() || isDormant())
                && PortableSteamBoilerItem.getSteamMb(held) > 0) {
            // Let the boiler item's interactLivingEntity run the direct charge.
            return InteractionResult.PASS;
        }

        if (ownerUuid == null && !player.isShiftKeyDown()) {
            if (!client) {
                claimIfUnowned(player);
            }
            return openAutomatonMenu(player, client);
        }

        if (isOwner(player)) {
            return openAutomatonMenu(player, client);
        }

        return super.mobInteract(player, hand);
    }

    private InteractionResult openAutomatonMenu(Player player, boolean client) {
        if (!client && player instanceof ServerPlayer serverPlayer) {
            MoltaPlatform.get().openEntityMenu(serverPlayer, this, getId());
        }
        return InteractionResult.sidedSuccess(client);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new SteamAutomatonMenu(id, playerInv, this);
    }

    @Override
    public Component getDisplayName() {
        return super.getDisplayName();
    }

    // -- combat / survival -------------------------------------------------------

    @Override
    public boolean fireImmune() {
        return isBrokenDormant() || hasCoolingJacket() || super.fireImmune();
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        for (int slot = 0; slot < TOTAL_SLOTS; slot++) {
            ItemStack stack = loadout.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                spawnAtLocation(stack.copy());
                loadout.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        int ingots = 2 + random.nextInt(3);
        spawnAtLocation(new ItemStack(ModItems.CAST_IRON_INGOT.get(), ingots));
        spawnAtLocation(new ItemStack(ModItems.BRONZE_GEAR.get(), 1));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!canAct()) {
            return false;
        }
        boolean result = super.doHurtTarget(target);
        if (result && !level().isClientSide) {
            consumeSteamMb(WORK_STEAM_MB);
            entityData.set(ATTACK_ANIM_TICKS, ATTACK_ANIM_DURATION);
            MoltaSoundCues.playHammerStrike(level(), blockPosition(), SoundSource.HOSTILE, 0.55F, 1.0F);
            boolean hammer = isSteamPileHammer(loadout.getStackInSlot(SLOT_WEAPON));
            boolean shielded = hasShield();
            Vec3 away = target.position().subtract(position());
            Vec3 horizontal = new Vec3(away.x, 0.0D, away.z);
            if (horizontal.lengthSqr() > 1.0E-6D) {
                double strength = hammer ? 1.2D : (shielded ? 0.75D : 0.35D);
                double lift = hammer ? 0.45D : (shielded ? 0.35D : 0.15D);
                Vec3 push = horizontal.normalize().scale(strength);
                target.push(push.x, lift, push.z);
                target.hurtMarked = true;
            }
            if (hammer && level() instanceof ServerLevel serverLevel) {
                double radiusSq = HAMMER_SWEEP_RADIUS * HAMMER_SWEEP_RADIUS;
                List<LivingEntity> nearby = level().getEntitiesOfClass(LivingEntity.class,
                        target.getBoundingBox().inflate(HAMMER_SWEEP_RADIUS),
                        e -> e != this && e != target && e.isAlive() && e instanceof Enemy
                                && e.distanceToSqr(target) <= radiusSq);
                for (LivingEntity extra : nearby) {
                    Vec3 pushAway = extra.position().subtract(target.position());
                    Vec3 flat = new Vec3(pushAway.x, 0.0D, pushAway.z);
                    if (flat.lengthSqr() > 1.0E-6D) {
                        Vec3 push = flat.normalize().scale(0.9D);
                        extra.push(push.x, 0.35D, push.z);
                        extra.hurtMarked = true;
                    }
                }
                serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), target.getX(), target.getY() + 0.6D, target.getZ(),
                        18, HAMMER_SWEEP_RADIUS * 0.5D, 0.3D, HAMMER_SWEEP_RADIUS * 0.5D, 0.06D);
                serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), target.getX(), target.getY() + 0.4D, target.getZ(),
                        6, HAMMER_SWEEP_RADIUS * 0.4D, 0.1D, HAMMER_SWEEP_RADIUS * 0.4D, 0.05D);
            }
            if (level() instanceof ServerLevel serverLevel) {
                if (shielded) {
                    serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), target.getX(), target.getY() + 0.5D, target.getZ(),
                            4, 0.3D, 0.3D, 0.3D, 0.05D);
                }
                serverLevel.sendParticles(ModParticles.STEAM_JET.get(), target.getX(), target.getY() + 1.0D, target.getZ(),
                        10, 0.25D, 0.25D, 0.25D, 0.06D);
                serverLevel.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + 1.0D, target.getZ(),
                        4, 0.2D, 0.2D, 0.2D, 0.06D);
            }
        }
        return result;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.isInvulnerableTo(source);
        }
        if (isBrokenDormant()) {
            return true;
        }
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Sealed boiler body: drowning damage never applies.
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        boolean bypassesInvulnerability =
                source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypassesInvulnerability && isBrokenDormant()) {
            return false;
        }
        float effectiveAmount = amount;
        if (!bypassesInvulnerability && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD) && hasShield()) {
            effectiveAmount *= 0.75F;
        }
        if (!level().isClientSide && !bypassesInvulnerability && invulnerableTime <= 0
                && ownerUuid != null && effectiveAmount > 0.0F && isAlive()) {
            float reduced = getDamageAfterArmorAbsorb(source, effectiveAmount);
            reduced = getDamageAfterMagicAbsorb(source, reduced);
            float effectiveHealth = getHealth() + getAbsorptionAmount();
            if (reduced >= effectiveHealth) {
                enterBrokenDormancy();
                return true;
            }
        }
        return super.hurt(source, effectiveAmount);
    }

    private void enterBrokenDormancy() {
        setBrokenDormant(true);
        setPersistenceRequired();
        setHealth(1.0F);
        entityData.set(STEAM_MB, 0);
        setDormant(true);
        setTarget(null);
        getNavigation().stop();
        setCharging(false);
        setDeltaMovement(Vec3.ZERO);
        setRemainingFireTicks(0);
        MoltaSoundCues.playAutomatonCharge(level(), blockPosition(), SoundSource.HOSTILE, 0.7F, 0.7F);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.0D, getZ(),
                    24, 0.4D, 0.4D, 0.4D, 0.08D);
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), getX(), getY() + 0.4D, getZ(),
                    6, 0.4D, 0.2D, 0.4D, 0.05D);
        }
    }

    // -- core snapshot ------------------------------------------------------------

    /** Writes loadout, health, steam, behavior mode and ownership for core recovery. */
    public void writeCoreSnapshot(CompoundTag snapshot) {
        if (level() != null) {
            snapshot.put("Loadout", loadout.serializeNBT());
        }
        snapshot.putFloat("Health", getHealth());
        snapshot.putInt("SteamMb", getSteamMb());
        snapshot.putString("BehaviorMode", getBehaviorMode().name());
        snapshot.putBoolean("BrokenDormant", isBrokenDormant());
        snapshot.putBoolean("PlayerCreated", isPlayerCreated());
        if (ownerUuid != null) {
            snapshot.putUUID("OwnerUuid", ownerUuid);
        }
    }

    /** Restores a snapshot produced by {@link #writeCoreSnapshot(CompoundTag)}. */
    public void readCoreSnapshot(CompoundTag snapshot) {
        if (level() != null && snapshot.contains("Loadout", Tag.TAG_COMPOUND)) {
            loadLoadoutTag(snapshot.getCompound("Loadout"));
        }
        ownerUuid = snapshot.hasUUID("OwnerUuid") ? snapshot.getUUID("OwnerUuid") : null;
        setPlayerCreated(snapshot.getBoolean("PlayerCreated"));
        BehaviorMode mode = BehaviorMode.GUARD;
        try {
            mode = BehaviorMode.valueOf(snapshot.getString("BehaviorMode"));
        } catch (IllegalArgumentException ignored) {
            mode = BehaviorMode.GUARD;
        }
        setBehaviorMode(mode);
        refreshEquipmentModifiers();
        int capacity = getMaxSteamMb();
        int steam = snapshot.contains("SteamMb") ? snapshot.getInt("SteamMb") : capacity;
        entityData.set(STEAM_MB, Math.max(0, Math.min(capacity, steam)));
        boolean broken = snapshot.getBoolean("BrokenDormant");
        setBrokenDormant(broken);
        if (broken) {
            setHealth(1.0F);
            setDormant(true);
        } else {
            float health = snapshot.contains("Health") ? snapshot.getFloat("Health") : getMaxHealth();
            setHealth(Math.max(1.0F, Math.min(getMaxHealth(), health)));
            setDormant(steam <= 0);
        }
    }

    /**
     * Loads a serialized loadout without letting a legacy save's smaller
     * {@code Size} shrink the live 24-slot handler. Existing contents are
     * cleared first, then items at valid slot indices are restored; slots
     * beyond a legacy 12-slot payload stay empty.
     */
    private void loadLoadoutTag(CompoundTag tag) {
        if (level() == null || tag == null) {
            return;
        }
        for (int slot = 0; slot < TOTAL_SLOTS; slot++) {
            loadout.setStackInSlot(slot, ItemStack.EMPTY);
        }
        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag itemTag = items.getCompound(i);
            int slot = itemTag.getInt("Slot");
            if (slot >= 0 && slot < TOTAL_SLOTS) {
                ItemStack stack = ItemStack.of(itemTag);
                if (!stack.isEmpty()) {
                    loadout.setStackInSlot(slot, stack);
                }
            }
        }
        refreshEquipmentModifiers();
    }

    // -- persistence --------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PlayerCreated", isPlayerCreated());
        tag.putBoolean("CoreUpgraded", isCoreUpgraded());
        tag.putInt("SteamMb", getSteamMb());
        tag.putBoolean("Dormant", isDormant());
        tag.putBoolean("BrokenDormant", isBrokenDormant());
        tag.putString("BehaviorMode", getBehaviorMode().name());
        if (ownerUuid != null) {
            tag.putUUID("OwnerUuid", ownerUuid);
        }
        if (level() != null) {
            tag.put("Loadout", loadout.serializeNBT());
        }
        getHomePos().ifPresent(home -> {
            tag.putBoolean("HasHome", true);
            tag.putInt("HomeX", home.getX());
            tag.putInt("HomeY", home.getY());
            tag.putInt("HomeZ", home.getZ());
        });
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        previewWalk = tag.getBoolean("PreviewWalk");
        setPlayerCreated(tag.getBoolean("PlayerCreated"));
        ownerUuid = tag.hasUUID("OwnerUuid") ? tag.getUUID("OwnerUuid") : null;
        if (level() != null && tag.contains("Loadout", Tag.TAG_COMPOUND)) {
            loadLoadoutTag(tag.getCompound("Loadout"));
        }
        BehaviorMode mode = BehaviorMode.GUARD;
        if (tag.contains("BehaviorMode")) {
            try {
                mode = BehaviorMode.valueOf(tag.getString("BehaviorMode"));
            } catch (IllegalArgumentException ignored) {
                mode = BehaviorMode.GUARD;
            }
        }
        setBehaviorMode(mode);
        refreshEquipmentModifiers();
        int capacity = getMaxSteamMb();
        int steam = tag.contains("SteamMb") ? tag.getInt("SteamMb") : capacity;
        entityData.set(STEAM_MB, Math.max(0, Math.min(capacity, steam)));
        boolean broken = tag.getBoolean("BrokenDormant");
        setBrokenDormant(broken);
        boolean dormant = broken || tag.getBoolean("Dormant") || (tag.contains("SteamMb") && steam <= 0);
        entityData.set(DORMANT, dormant);
        if (broken) {
            setHealth(1.0F);
        }
        if (tag.getBoolean("HasHome")) {
            setHomePos(new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ")));
        } else {
            setHomePos(null);
        }
    }

    // -- GeckoLib -------------------------------------------------------------------

    /** True for non-world preview instances (e.g., guidebook entity view) or explicit PreviewWalk NBT. */
    private boolean isGuidePreview() {
        return previewWalk || (level().isClientSide() && level().getEntity(getId()) != this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SteamAutomatonEntity> controller =
                new AnimationController<>(this, "controller", 0, this::predicate);
        controller.setSoundKeyframeHandler(event -> {
            if (isGuidePreview()) {
                return;
            }
            playSoundKeyframe(event);
        });
        controllers.add(controller);
    }

    /** Replicates GeckoLib's auto-playing keyframe handler for 1.20.1. */
    private void playSoundKeyframe(SoundKeyframeEvent<SteamAutomatonEntity> event) {
        Level level = level();
        if (level == null || !level.isClientSide()) {
            return;
        }
        String data = event.getKeyframeData().getSound();
        if (data == null || data.isEmpty()) {
            return;
        }
        String[] segments = data.split("\\|");
        ResourceLocation id = ResourceLocation.tryParse(segments[0]);
        if (id == null) {
            return;
        }
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        if (sound == null) {
            return;
        }
        float volume = 1.0F;
        float pitch = 1.0F;
        try {
            if (segments.length > 1) {
                volume = Float.parseFloat(segments[1]);
            }
            if (segments.length > 2) {
                pitch = Float.parseFloat(segments[2]);
            }
        } catch (NumberFormatException ignored) {
            volume = 1.0F;
            pitch = 1.0F;
        }
        SoundSource source = SoundSource.NEUTRAL;
        level.playLocalSound(getX(), getY(), getZ(), sound, source, volume, pitch, false);
    }

    private software.bernie.geckolib.core.object.PlayState predicate(AnimationState<SteamAutomatonEntity> state) {
        if (isDormant()) {
            return state.setAndContinue(DORMANT_ANIM);
        }
        if (isCharging()) {
            return state.setAndContinue(CHARGE_ANIM);
        }
        if (getAttackAnimTicks() > 0) {
            return state.setAndContinue(ATTACK);
        }
        if (isGuidePreview()) {
            return state.setAndContinue(WALK);
        }
        if (state.isMoving()) {
            return state.setAndContinue(WALK);
        }
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
