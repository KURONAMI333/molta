package com.kuronami.molta.entity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.Molta;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.logic.AutomatonRoleLogic;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamChargingStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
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
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.keyframe.event.builtin.AutoPlayingSoundKeyframeHandler;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Dwarven steam automaton: a walking guard golem built around a steam core.
 * It patrols around its home position, engages hostile mobs on sight, and
 * never attacks players or friendly mobs. Coal repairs it; the smithing
 * hammer toggles guard/patrol and (sneaking, when player-built) recovers
 * the core. Internal steam runs dry into dormancy instead of breaking;
 * coal, an emergency hammer charge, or a charging stand wakes it again.
 */
public class SteamAutomatonEntity extends PathfinderMob implements GeoEntity {

    /** Internal steam capacity (mB). Freshly summoned automatons start full. */
    public static final int STEAM_CAPACITY_MB = 4_000;
    /** Steam spent per work action (stoking a boiler, a melee hit). */
    public static final int WORK_STEAM_MB = 60;
    /** Steam spent per 20 ticks while moving. */
    public static final int MOVE_STEAM_PER_20_TICKS = 2;
    /** Below this charge the automaton seeks a charging stand. */
    public static final int LOW_STEAM_MB = STEAM_CAPACITY_MB / 5;
    /** Steam restored by one coal or charcoal. */
    public static final int COAL_STEAM_MB = 1_600;
    /** Emergency steam from a hammer strike on a dormant unowned automaton. */
    public static final int EMERGENCY_STEAM_MB = 800;
    /** Cached block-entity scan interval (ticks). */
    public static final long CACHE_REFRESH_TICKS = 60L;
    /** Boiler / fuel-store cache radius around home (blocks). */
    public static final int CACHE_RADIUS_BLOCKS = 12;
    /** Charging-stand cache radius around home (blocks). */
    public static final int STAND_CACHE_RADIUS_BLOCKS = 16;

    /** Attachable equipment modules shown as GeckoLib bones. */
    public enum Attachment {
        NONE,
        STOKER,
        PORTER,
        MINER,
        GUARD
    }

    /** Block tag the drill arm refuses to touch (see ModBlockTagsProvider). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> DRILL_BLACKLIST =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "drill_blacklist"));

    /** Hammer CustomData keys for the link/zone configuration handshake. */
    public static final String CFG_AUTOMATON_UUID = "MoltaCfgAutomaton";
    public static final String CFG_MODE = "MoltaCfgMode";

    private static final ResourceLocation GUARD_HEALTH_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "guard_max_health");
    private static final ResourceLocation GUARD_ARMOR_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "guard_armor");
    private static final ResourceLocation GUARD_ATTACK_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "guard_attack_damage");
    private static final ResourceLocation CORE_SPEED_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "core_upgrade_speed");

    private static final EntityDataAccessor<Boolean> GUARDING =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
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
    private static final EntityDataAccessor<Boolean> CHARGING =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> STOKE_ANIM_TICKS =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACHMENT =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> MINING =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> CARRIED_STACK =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> CORE_UPGRADED =
            SynchedEntityData.defineId(SteamAutomatonEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ATTACK_ANIM_DURATION = 12;
    public static final int STOKE_ANIM_DURATION = 18;
    private static final double HOME_RETURN_DISTANCE_SQ = 14.0D * 14.0D;

    /** Guide-screen preview: loop the walk animation and stay silent. */
    private boolean previewWalk;

    private final AutoPlayingSoundKeyframeHandler<SteamAutomatonEntity> soundKeyframeHandler =
            new AutoPlayingSoundKeyframeHandler<>();

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.steam_automaton.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.steam_automaton.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.steam_automaton.attack");
    private static final RawAnimation DORMANT_ANIM = RawAnimation.begin().thenLoop("animation.steam_automaton.dormant");
    private static final RawAnimation CHARGE_ANIM = RawAnimation.begin().thenLoop("animation.steam_automaton.charge");
    private static final RawAnimation STOKE_ANIM = RawAnimation.begin().thenLoop("animation.steam_automaton.stoke");
    private static final RawAnimation MINE_ANIM = RawAnimation.begin().thenLoop("animation.steam_automaton.mine");
    /** Ticks the mine animation flag stays up after a block is drilled. */
    public static final int MINE_ANIM_DURATION = 14;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private UUID ownerUuid;
    @Nullable
    private BlockPos porterSourcePos;
    @Nullable
    private BlockPos porterDestPos;
    @Nullable
    private BlockPos mineCorner1;
    @Nullable
    private BlockPos mineCorner2;
    private final List<BlockPos> cachedBoilerPositions = new ArrayList<>();
    private final List<BlockPos> cachedFuelSourcePositions = new ArrayList<>();
    private final List<BlockPos> cachedChargingStandPositions = new ArrayList<>();
    private final List<BlockPos> cachedMachineOutputPositions = new ArrayList<>();

    public SteamAutomatonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 20.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARDING, false);
        builder.define(PLAYER_CREATED, false);
        builder.define(ATTACK_ANIM_TICKS, 0);
        builder.define(HOME_POS, Optional.empty());
        builder.define(STEAM_MB, STEAM_CAPACITY_MB);
        builder.define(DORMANT, false);
        builder.define(CHARGING, false);
        builder.define(STOKE_ANIM_TICKS, 0);
        builder.define(ATTACHMENT, Attachment.NONE.ordinal());
        builder.define(MINING, false);
        builder.define(CARRIED_STACK, ItemStack.EMPTY);
        builder.define(CORE_UPGRADED, false);
    }

    // -- core upgrade ---------------------------------------------------------

    /** True when a core automaton upgrade has been fitted. */
    public boolean isCoreUpgraded() {
        return entityData.get(CORE_UPGRADED);
    }

    /** Fits or removes the core upgrade and its movement-speed modifier. */
    public void setCoreUpgraded(boolean upgraded) {
        entityData.set(CORE_UPGRADED, upgraded);
        if (!level().isClientSide) {
            applyCoreSpeedModifier(upgraded);
        }
    }

    private void applyCoreSpeedModifier(boolean upgraded) {
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(CORE_SPEED_MODIFIER);
        if (upgraded) {
            speed.addPermanentModifier(new AttributeModifier(CORE_SPEED_MODIFIER,
                    com.kuronami.molta.logic.EndgameGearLogic.CORE_AUTOMATON_SPEED_MULT - 1.0D,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Internal steam capacity, raised by the core upgrade. */
    public int getMaxSteamMb() {
        return isCoreUpgraded()
                ? com.kuronami.molta.logic.EndgameGearLogic.CORE_AUTOMATON_CAPACITY_MB
                : STEAM_CAPACITY_MB;
    }

    /** Low-steam threshold scaled to the current capacity. */
    public int getLowSteamMb() {
        return getMaxSteamMb() / 5;
    }

    /** Goal interval multiplier: core upgrade (2.0) times the configured work speed. */
    public double getWorkSpeedMultiplier() {
        double coreMultiplier = isCoreUpgraded()
                ? com.kuronami.molta.logic.EndgameGearLogic.CORE_AUTOMATON_WORK_SPEED_MULT
                : 1.0D;
        return coreMultiplier * com.kuronami.molta.config.MoltaConfig.automatonWorkSpeedPercent() / 100.0D;
    }

    /**
     * Work interval scaled by the core upgrade (2.0x) and the configured work
     * speed: 100 keeps the base ticks, an upgraded automaton halves them,
     * never below one tick.
     */
    public int effectiveWorkDelay(int baseTicks) {
        int percent = (int) Math.round(100.0D * getWorkSpeedMultiplier());
        return com.kuronami.molta.config.MoltaConfig.scaleWorkInterval(baseTicks, percent);
    }

    // -- synced state ---------------------------------------------------------

    /** True while standing guard near home instead of patrolling. */
    public boolean isGuarding() {
        return entityData.get(GUARDING);
    }

    public void setGuarding(boolean guarding) {
        entityData.set(GUARDING, guarding);
    }

    /** True when a player placed this automaton from a core. */
    public boolean isPlayerCreated() {
        return entityData.get(PLAYER_CREATED);
    }

    public void setPlayerCreated(boolean playerCreated) {
        entityData.set(PLAYER_CREATED, playerCreated);
    }

    /** Home position the automaton patrols around, when set. */
    public Optional<BlockPos> getHomePos() {
        return entityData.get(HOME_POS);
    }

    public void setHomePos(BlockPos homePos) {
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

    /** Spends steam; at zero the automaton goes dormant instead of breaking. */
    public int consumeSteamMb(int amount) {
        if (amount <= 0 || isDormant() || getSteamMb() <= 0) {
            return 0;
        }
        int spent = Math.min(amount, getSteamMb());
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

    public boolean isCharging() {
        return entityData.get(CHARGING);
    }

    public void setCharging(boolean charging) {
        entityData.set(CHARGING, charging);
    }

    public int getStokeAnimTicks() {
        return entityData.get(STOKE_ANIM_TICKS);
    }

    public void setStokeAnimTicks(int ticks) {
        entityData.set(STOKE_ANIM_TICKS, Math.max(0, ticks));
    }

    /** True while standing guard (used as the waiting state for work goals). */
    public boolean isWaiting() {
        return isGuarding();
    }

    // -- ownership / attachment / carried load ----------------------------------

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public Attachment getAttachment() {
        Attachment[] values = Attachment.values();
        int ordinal = entityData.get(ATTACHMENT);
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : Attachment.NONE;
    }

    public void setAttachment(Attachment attachment) {
        Attachment next = attachment == null ? Attachment.NONE : attachment;
        entityData.set(ATTACHMENT, next.ordinal());
        if (!level().isClientSide) {
            applyGuardModifiers(next == Attachment.GUARD);
        }
    }

    /** Guard buckler stat swap: +30 HP / +4 armor / +3 damage while fitted. */
    private void applyGuardModifiers(boolean guard) {
        var health = getAttribute(Attributes.MAX_HEALTH);
        var armor = getAttribute(Attributes.ARMOR);
        var attack = getAttribute(Attributes.ATTACK_DAMAGE);
        if (health == null || armor == null || attack == null) {
            return;
        }
        if (guard) {
            if (!health.hasModifier(GUARD_HEALTH_MODIFIER)) {
                health.addPermanentModifier(new AttributeModifier(GUARD_HEALTH_MODIFIER,
                        AutomatonRoleLogic.GUARD_MAX_HEALTH - 60.0, AttributeModifier.Operation.ADD_VALUE));
            }
            if (!armor.hasModifier(GUARD_ARMOR_MODIFIER)) {
                armor.addPermanentModifier(new AttributeModifier(GUARD_ARMOR_MODIFIER,
                        AutomatonRoleLogic.GUARD_ARMOR - 8.0, AttributeModifier.Operation.ADD_VALUE));
            }
            if (!attack.hasModifier(GUARD_ATTACK_MODIFIER)) {
                attack.addPermanentModifier(new AttributeModifier(GUARD_ATTACK_MODIFIER,
                        AutomatonRoleLogic.GUARD_ATTACK_DAMAGE - 9.0, AttributeModifier.Operation.ADD_VALUE));
            }
        } else {
            health.removeModifier(GUARD_HEALTH_MODIFIER);
            armor.removeModifier(GUARD_ARMOR_MODIFIER);
            attack.removeModifier(GUARD_ATTACK_MODIFIER);
            if (getHealth() > getMaxHealth()) {
                setHealth(getMaxHealth());
            }
        }
    }

    /** Item that represents an attachment, or {@code null} for {@code NONE}. */
    @Nullable
    public static Item itemForAttachment(Attachment attachment) {
        return switch (attachment) {
            case STOKER -> ModItems.AUTOMATON_STOKER_SHOVEL.get();
            case PORTER -> ModItems.AUTOMATON_PORTER_HARNESS.get();
            case MINER -> ModItems.AUTOMATON_DRILL_ARM.get();
            case GUARD -> ModItems.TANTALUM_BUCKLER.get();
            case NONE -> null;
        };
    }

    /** Attachment a held item fits, or {@code null} when it is not a module. */
    @Nullable
    public static Attachment attachmentForItem(ItemStack stack) {
        if (stack.is(ModItems.AUTOMATON_STOKER_SHOVEL.get())) {
            return Attachment.STOKER;
        }
        if (stack.is(ModItems.AUTOMATON_PORTER_HARNESS.get())) {
            return Attachment.PORTER;
        }
        if (stack.is(ModItems.AUTOMATON_DRILL_ARM.get())) {
            return Attachment.MINER;
        }
        if (stack.is(ModItems.TANTALUM_BUCKLER.get())) {
            return Attachment.GUARD;
        }
        return null;
    }

    public boolean hasStokerShovel() {
        return getAttachment() == Attachment.STOKER;
    }

    public boolean hasPorterHarness() {
        return getAttachment() == Attachment.PORTER;
    }

    public boolean hasDrillArm() {
        return getAttachment() == Attachment.MINER;
    }

    public boolean hasBrassBuckler() {
        return getAttachment() == Attachment.GUARD;
    }

    /** Synced carried load (shown in the porter basket on clients). */
    public ItemStack getCarriedStack() {
        ItemStack stack = entityData.get(CARRIED_STACK);
        return stack == null ? ItemStack.EMPTY : stack;
    }

    public void setCarriedStack(@Nullable ItemStack stack) {
        entityData.set(CARRIED_STACK, stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
    }

    /** Drops the carried load and the attachment item at this automaton's feet. */
    public void dropCarriedAndAttachment() {
        if (!level().isClientSide) {
            if (!getCarriedStack().isEmpty()) {
                spawnAtLocation(getCarriedStack().copy());
                setCarriedStack(ItemStack.EMPTY);
            }
            Item oldItem = itemForAttachment(getAttachment());
            if (oldItem != null) {
                spawnAtLocation(new ItemStack(oldItem));
                setAttachment(Attachment.NONE);
            }
        }
    }

    // -- hammer-configured work links (persisted, never synced) -------------------

    @Nullable
    public BlockPos getPorterSourcePos() {
        return porterSourcePos;
    }

    public void setPorterSourcePos(@Nullable BlockPos pos) {
        porterSourcePos = pos == null ? null : pos.immutable();
    }

    @Nullable
    public BlockPos getPorterDestPos() {
        return porterDestPos;
    }

    public void setPorterDestPos(@Nullable BlockPos pos) {
        porterDestPos = pos == null ? null : pos.immutable();
    }

    @Nullable
    public BlockPos getMineCorner1() {
        return mineCorner1;
    }

    public void setMineCorner1(@Nullable BlockPos pos) {
        mineCorner1 = pos == null ? null : pos.immutable();
    }

    @Nullable
    public BlockPos getMineCorner2() {
        return mineCorner2;
    }

    public void setMineCorner2(@Nullable BlockPos pos) {
        mineCorner2 = pos == null ? null : pos.immutable();
    }

    /** True while the drill animation should play (synced). */
    public boolean isMining() {
        return entityData.get(MINING);
    }

    public void setMining(boolean mining) {
        entityData.set(MINING, mining);
    }

    private int miningTicksLeft;

    /** Starts the mine animation for {@link #MINE_ANIM_DURATION} ticks. */
    public void triggerMineAnim() {
        miningTicksLeft = MINE_ANIM_DURATION;
        setMining(true);
    }

    /** True for solid furnace fuels (items a boiler slot accepts). */
    public static boolean isSolidFuel(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING) > 0;
    }

    // -- nearby block-entity cache (60 tick refresh, 3x3 chunks) -----------------

    public List<BlockPos> getCachedBoilerPositions() {
        return List.copyOf(cachedBoilerPositions);
    }

    public List<BlockPos> getCachedFuelSourcePositions() {
        return List.copyOf(cachedFuelSourcePositions);
    }

    public List<BlockPos> getCachedChargingStandPositions() {
        return List.copyOf(cachedChargingStandPositions);
    }

    /** Processing machines whose item output slots feed the porter. */
    public List<BlockPos> getCachedMachineOutputPositions() {
        return List.copyOf(cachedMachineOutputPositions);
    }

    /**
     * Refreshes the work caches from block entities in the 3x3 chunks around
     * home. Never scans individual block coordinates and never loads chunks.
     */
    public void refreshNearbyCache() {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        cachedBoilerPositions.clear();
        cachedFuelSourcePositions.clear();
        cachedChargingStandPositions.clear();
        cachedMachineOutputPositions.clear();
        BlockPos center = getHomePos().orElseGet(this::blockPosition);
        int centerChunkX = net.minecraft.core.SectionPos.blockToSectionCoord(center.getX());
        int centerChunkZ = net.minecraft.core.SectionPos.blockToSectionCoord(center.getZ());
        for (int cx = centerChunkX - 1; cx <= centerChunkX + 1; cx++) {
            for (int cz = centerChunkZ - 1; cz <= centerChunkZ + 1; cz++) {
                if (!serverLevel.hasChunk(cx, cz)) {
                    continue;
                }
                ChunkAccess chunk = serverLevel.getChunk(cx, cz,
                        net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                    BlockEntity blockEntity = chunk.getBlockEntity(pos);
                    if (blockEntity == null) {
                        continue;
                    }
                    int dx = pos.getX() - center.getX();
                    int dy = pos.getY() - center.getY();
                    int dz = pos.getZ() - center.getZ();
                    int distSq = dx * dx + dy * dy + dz * dz;
                    BlockPos immutable = pos.immutable();
                    if (blockEntity instanceof SteamBoilerBlockEntity
                            || blockEntity instanceof MagmaBoilerBlockEntity
                            || blockEntity instanceof HighPressureBoilerBlockEntity) {
                        if (distSq <= CACHE_RADIUS_BLOCKS * CACHE_RADIUS_BLOCKS) {
                            cachedBoilerPositions.add(immutable);
                        }
                    } else if (blockEntity instanceof SteamChargingStandBlockEntity) {
                        if (distSq <= STAND_CACHE_RADIUS_BLOCKS * STAND_CACHE_RADIUS_BLOCKS) {
                            cachedChargingStandPositions.add(immutable);
                        }
                    } else if (blockEntity instanceof ChestBlockEntity
                            || blockEntity instanceof BarrelBlockEntity
                            || blockEntity instanceof LargeBronzeVaultBlockEntity) {
                        if (distSq <= CACHE_RADIUS_BLOCKS * CACHE_RADIUS_BLOCKS) {
                            cachedFuelSourcePositions.add(immutable);
                        }
                    } else if (blockEntity instanceof AbstractSteamProcessingBlockEntity) {
                        if (distSq <= CACHE_RADIUS_BLOCKS * CACHE_RADIUS_BLOCKS) {
                            cachedMachineOutputPositions.add(immutable);
                        }
                    }
                }
            }
        }
    }

    // -- AI -------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new AutomatonRefillSteamGoal(this));
        this.goalSelector.addGoal(3, new AutomatonStokeBoilerGoal(this));
        this.goalSelector.addGoal(3, new AutomatonPorterGoal(this));
        this.goalSelector.addGoal(3, new AutomatonMineGoal(this));
        this.goalSelector.addGoal(4, new MoveTowardsTargetGoal(this, 0.9D, 32.0F) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new ReturnHomeGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isDormant()
                        && !SteamAutomatonEntity.this.isGuarding() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !SteamAutomatonEntity.this.isDormant() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, SteamAutomatonEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> e instanceof Enemy && !(e instanceof Creeper)
                        && !SteamAutomatonEntity.this.isDormant()));
    }

    /** Walks back home once it has drifted more than 14 blocks away. */
    private static class ReturnHomeGoal extends Goal {
        private final SteamAutomatonEntity automaton;

        ReturnHomeGoal(SteamAutomatonEntity automaton) {
            this.automaton = automaton;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (automaton.isDormant() || automaton.getTarget() != null) {
                return false;
            }
            Optional<BlockPos> home = automaton.getHomePos();
            if (home.isEmpty()) {
                return false;
            }
            return automaton.distanceToSqr(Vec3.atCenterOf(home.get())) > HOME_RETURN_DISTANCE_SQ;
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
        int stokeTicks = entityData.get(STOKE_ANIM_TICKS);
        if (stokeTicks > 0) {
            entityData.set(STOKE_ANIM_TICKS, stokeTicks - 1);
        }
        if (miningTicksLeft > 0) {
            miningTicksLeft--;
            if (miningTicksLeft == 0) {
                setMining(false);
            }
        }
        if (isDormant()) {
            getNavigation().stop();
            if (tickCount % 20 == 0) {
                setTarget(null);
            }
            return;
        }
        if (tickCount % 20 == 0 && getNavigation().isInProgress()) {
            consumeSteamMb(MOVE_STEAM_PER_20_TICKS);
        }
        if (level().getGameTime() % CACHE_REFRESH_TICKS == 0L) {
            refreshNearbyCache();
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
            // Golden core sparks rising from the open core window.
            double angle = random.nextDouble() * Math.PI * 2.0D;
            level().addParticle(ModParticles.EMBER_MOTE.get(),
                    getX() + Math.cos(angle) * 0.3D, getY() + 0.95D, getZ() + Math.sin(angle) * 0.3D,
                    0.0D, 0.035D, 0.0D);
        }
    }

    // -- interaction ------------------------------------------------------------

    /** Steam-wake effects shared by the coal and emergency-hammer paths. */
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

    /** Claims an unowned automaton for {@code player} when woken by hand. */
    private void claimIfUnowned(Player player) {
        if (ownerUuid == null) {
            ownerUuid = player.getUUID();
            setPlayerCreated(true);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;

        Attachment equip = attachmentForItem(held);
        if (equip != null) {
            if (client) {
                return InteractionResult.sidedSuccess(true);
            }
            if (getAttachment() == equip) {
                return InteractionResult.CONSUME;
            }
            Item oldItem = itemForAttachment(getAttachment());
            if (oldItem != null) {
                spawnAtLocation(new ItemStack(oldItem));
            }
            setAttachment(equip);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            MoltaSoundCues.playAutomatonShovel(level(), blockPosition(), SoundSource.PLAYERS, 0.5F, 1.0F);
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.0D, getZ(),
                        8, 0.3D, 0.3D, 0.3D, 0.04D);
            }
            return InteractionResult.CONSUME;
        }

        if (held.is(ModItems.CORE_AUTOMATON_UPGRADE.get())) {
            if (client) {
                return InteractionResult.sidedSuccess(true);
            }
            if (isCoreUpgraded()) {
                return InteractionResult.CONSUME;
            }
            setCoreUpgraded(true);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            MoltaSoundCues.playDeployLock(level(), blockPosition(), SoundSource.PLAYERS, 0.5F, 1.0F);
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ModParticles.EMBER_MOTE.get(), getX(), getY() + 1.0D, getZ(),
                        16, 0.4D, 0.4D, 0.4D, 0.05D);
                serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), getX(), getY() + 0.6D, getZ(),
                        6, 0.4D, 0.2D, 0.4D, 0.05D);
            }
            return InteractionResult.CONSUME;
        }

        if (held.getItem() instanceof SmithingHammerItem) {
            if (client) {
                return InteractionResult.sidedSuccess(true);
            }
            if (isDormant() && ownerUuid == null) {
                addSteamMb(EMERGENCY_STEAM_MB);
                setDormant(false);
                claimIfUnowned(player);
                setHomePos(blockPosition());
                playWakeEffects(true);
                return InteractionResult.CONSUME;
            }
            if (player.isShiftKeyDown() && (hasPorterHarness() || hasDrillArm())) {
                // Mark this hammer for link/zone setting; the next block clicks place the points.
                CompoundTag cfg = new CompoundTag();
                CustomData existing = held.get(DataComponents.CUSTOM_DATA);
                if (existing != null) {
                    cfg = existing.copyTag();
                }
                cfg.putString(CFG_AUTOMATON_UUID, getUUID().toString());
                cfg.putString(CFG_MODE, getAttachment().name());
                held.set(DataComponents.CUSTOM_DATA, CustomData.of(cfg));
                MoltaSoundCues.playValveTurn(level(), blockPosition(), SoundSource.PLAYERS, 0.4F, 1.0F);
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.2D, getZ(),
                            10, 0.3D, 0.3D, 0.3D, 0.05D);
                }
                return InteractionResult.CONSUME;
            }
            if (player.isShiftKeyDown() && (isPlayerCreated() || player.getAbilities().instabuild)) {
                dropCarriedAndAttachment();
                if (isCoreUpgraded()) {
                    spawnAtLocation(new ItemStack(ModItems.CORE_AUTOMATON_UPGRADE.get()));
                }
                ItemStack core = new ItemStack(ModItems.STEAM_AUTOMATON_CORE.get());
                if (!player.getInventory().add(core)) {
                    player.drop(core, false);
                }
                MoltaSoundCues.playValveTurn(level(), blockPosition(), SoundSource.PLAYERS, 0.40F, 1.0F);
                discard();
                return InteractionResult.CONSUME;
            }
            setGuarding(!isGuarding());
            setHomePos(blockPosition());
            MoltaSoundCues.playValveTurn(level(), blockPosition(), SoundSource.PLAYERS, 0.40F, 1.0F);
            return InteractionResult.CONSUME;
        }

        if ((held.is(Items.COAL) || held.is(Items.CHARCOAL))
                && (isDormant() || getHealth() < getMaxHealth())) {
            if (!client) {
                boolean wasDormant = isDormant();
                heal(15.0F);
                addSteamMb(COAL_STEAM_MB);
                if (wasDormant) {
                    setDormant(false);
                    claimIfUnowned(player);
                }
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                if (wasDormant) {
                    playWakeEffects(true);
                } else {
                    MoltaSoundCues.playSteamPuff(level(), blockPosition(), SoundSource.PLAYERS, 0.45F, 1.0F);
                    if (level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), getX(), getY() + 1.2D, getZ(),
                                12, 0.3D, 0.3D, 0.3D, 0.05D);
                        serverLevel.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.2D, getZ(),
                                6, 0.25D, 0.25D, 0.25D, 0.05D);
                    }
                }
            }
            return InteractionResult.sidedSuccess(client);
        }

        return super.mobInteract(player, hand);
    }

    // -- combat / survival -------------------------------------------------------

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean result = super.doHurtTarget(target);
        if (result && !level().isClientSide) {
            consumeSteamMb(WORK_STEAM_MB);
            entityData.set(ATTACK_ANIM_TICKS, ATTACK_ANIM_DURATION);
            MoltaSoundCues.playHammerStrike(level(), blockPosition(), SoundSource.HOSTILE, 0.55F, 1.0F);
            boolean guard = hasBrassBuckler();
            Vec3 away = target.position().subtract(position());
            Vec3 horizontal = new Vec3(away.x, 0.0D, away.z);
            if (horizontal.lengthSqr() > 1.0E-6D) {
                Vec3 push = horizontal.normalize().scale(guard ? 0.9D : 0.35D);
                target.push(push.x, guard ? 0.45D : 0.15D, push.z);
            }
            if (level() instanceof ServerLevel serverLevel) {
                if (guard) {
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
    public boolean hurt(DamageSource source, float amount) {
        // Sealed boiler body: drowning damage never applies.
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        dropCarriedAndAttachment();
        if (isCoreUpgraded()) {
            spawnAtLocation(new ItemStack(ModItems.CORE_AUTOMATON_UPGRADE.get()));
        }
        int ingots = 2 + random.nextInt(3);
        spawnAtLocation(new ItemStack(ModItems.CAST_IRON_INGOT.get(), ingots));
        spawnAtLocation(new ItemStack(ModItems.BRONZE_GEAR.get(), 1));
    }

    // -- persistence --------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Guarding", isGuarding());
        tag.putBoolean("PlayerCreated", isPlayerCreated());
        tag.putBoolean("CoreUpgraded", isCoreUpgraded());
        tag.putInt("SteamMb", getSteamMb());
        tag.putBoolean("Dormant", isDormant());
        if (ownerUuid != null) {
            tag.putUUID("OwnerUuid", ownerUuid);
        }
        tag.putString("Attachment", getAttachment().name());
        if (!getCarriedStack().isEmpty() && level() != null) {
            tag.put("CarriedStack", getCarriedStack().save(level().registryAccess()));
        }
        writeLink(tag, "PorterSource", porterSourcePos);
        writeLink(tag, "PorterDest", porterDestPos);
        writeLink(tag, "MineCorner1", mineCorner1);
        writeLink(tag, "MineCorner2", mineCorner2);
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
        setGuarding(tag.getBoolean("Guarding"));
        setPlayerCreated(tag.getBoolean("PlayerCreated"));
        boolean coreUpgraded = tag.getBoolean("CoreUpgraded");
        entityData.set(CORE_UPGRADED, coreUpgraded);
        applyCoreSpeedModifier(coreUpgraded);
        int capacity = getMaxSteamMb();
        int steam = tag.contains("SteamMb") ? tag.getInt("SteamMb") : capacity;
        entityData.set(STEAM_MB, Math.max(0, Math.min(capacity, steam)));
        boolean dormant = tag.getBoolean("Dormant") || (tag.contains("SteamMb") && steam <= 0);
        entityData.set(DORMANT, dormant);
        ownerUuid = tag.hasUUID("OwnerUuid") ? tag.getUUID("OwnerUuid") : null;
        Attachment attachment = Attachment.NONE;
        try {
            attachment = Attachment.valueOf(tag.getString("Attachment"));
        } catch (IllegalArgumentException ignored) {
            attachment = Attachment.NONE;
        }
        setAttachment(attachment);
        setCarriedStack(ItemStack.EMPTY);
        if (tag.contains("CarriedStack") && level() != null) {
            setCarriedStack(ItemStack.parse(level().registryAccess(), tag.getCompound("CarriedStack"))
                    .orElse(ItemStack.EMPTY));
        }
        porterSourcePos = readLink(tag, "PorterSource");
        porterDestPos = readLink(tag, "PorterDest");
        mineCorner1 = readLink(tag, "MineCorner1");
        mineCorner2 = readLink(tag, "MineCorner2");
        if (tag.getBoolean("HasHome")) {
            setHomePos(new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ")));
        } else {
            setHomePos(null);
        }
    }

    private static void writeLink(CompoundTag tag, String prefix, @Nullable BlockPos pos) {
        tag.putBoolean(prefix + "Set", pos != null);
        if (pos != null) {
            tag.putInt(prefix + "X", pos.getX());
            tag.putInt(prefix + "Y", pos.getY());
            tag.putInt(prefix + "Z", pos.getZ());
        }
    }

    @Nullable
    private static BlockPos readLink(CompoundTag tag, String prefix) {
        if (!tag.getBoolean(prefix + "Set")) {
            return null;
        }
        return new BlockPos(tag.getInt(prefix + "X"), tag.getInt(prefix + "Y"), tag.getInt(prefix + "Z"));
    }

    // -- GeckoLib -------------------------------------------------------------------

    /** True for non-world preview instances (e.g., guidebook entity view) or explicit PreviewWalk NBT. */
    private boolean isGuidePreview() {
        return previewWalk || (level().isClientSide() && !isAddedToLevel());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SteamAutomatonEntity> controller =
                new AnimationController<>(this, "controller", 0, this::predicate);
        controller.setSoundKeyframeHandler(event -> {
            if (isGuidePreview()) {
                return;
            }
            soundKeyframeHandler.handle(event);
        });
        controllers.add(controller);
    }

    private software.bernie.geckolib.animation.PlayState predicate(AnimationState<SteamAutomatonEntity> state) {
        if (isDormant()) {
            return state.setAndContinue(DORMANT_ANIM);
        }
        if (isCharging()) {
            return state.setAndContinue(CHARGE_ANIM);
        }
        if (getStokeAnimTicks() > 0) {
            return state.setAndContinue(STOKE_ANIM);
        }
        if (isMining()) {
            return state.setAndContinue(MINE_ANIM);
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
