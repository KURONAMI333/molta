package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.logic.CropHarvestLogic;
import com.kuronami.molta.machine.MachineVisualState;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PipeConnection;
import com.kuronami.molta.registry.menu.SteamHarvesterDockMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import com.mojang.authlib.GameProfile;
import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Steam harvester dock: stores steam (4,000 mB) and a 15-slot harvest buffer,
 * deploys a single {@code harvester_bot} that harvests mature crops within
 * radius 9 / height +-2 and replants them, and pushes the buffer into
 * adjacent NORMAL-connected item pipes.
 */
public class SteamHarvesterDockBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    public static final int CAPACITY_MB = 4000;
    public static final int HARVEST_STEAM_MB = 20;
    public static final int BUFFER_SLOTS = 15;
    public static final int MANAGE_INTERVAL = 10;
    /** Slower crop scan when the bot has nothing to do, to spare the server. */
    public static final int IDLE_SCAN_INTERVAL = 40;
    public static final int SEARCH_RADIUS = 9;
    public static final int SEARCH_VERTICAL = 2;
    private static final double SEARCH_RADIUS_SQ = SEARCH_RADIUS * SEARCH_RADIUS;
    private static final double BOT_SEARCH_RADIUS = 32.0;
    private static final GameProfile FAKE_PROFILE = new GameProfile(
            UUID.nameUUIDFromBytes("molta-steam-harvester".getBytes(StandardCharsets.UTF_8)), "Molta");

    private final MoltaFluidTank tank = new MoltaFluidTank(CAPACITY_MB, SteamHarvesterDockBlockEntity::isSteamFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaItemInventory inventory = new MoltaItemInventory(BUFFER_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
                return false;
            }
            return stack.getItem().canFitInsideContainerItems() && super.isItemValid(slot, stack);
        }
    };
    private final MoltaFluidHandler externalFluidHandler = new FillOnlyFluidHandler();
    private final MoltaItemHandler externalItemHandler = new ExtractOnlyItemHandler();

    private final MachineAnimation<SteamHarvesterDockBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, () -> 0) {
                @Override
                public String animationNameForCurrentPhase() {
                    if (currentPhase() == MachineVisualState.Phase.WORK) {
                        return "animation." + machineId() + ".working";
                    }
                    return super.animationNameForCurrentPhase();
                }
            };

    private boolean active;
    private boolean lastSyncedActive;
    private int tickCount;
    @Nullable
    private UUID botUuid;
    @Nullable
    private Player fakePlayer;

    public SteamHarvesterDockBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_HARVESTER_DOCK.get(), pos, state);
    }

    public static boolean isSteamFluid(MoltaFluidStack stack) {
        return ModFluids.isAnySteam(stack);
    }

    public MoltaFluidTank getSteamTank() {
        return tank;
    }

    public int getSteamAmount() {
        return tank.getFluidAmount();
    }

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    public MoltaItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, tank.getFluidAmount() / (float) CAPACITY_MB));
    }

    /** True while the block is one of the mature crops the dock may harvest. */
    public static boolean isHarvestable(BlockState state) {
        return classify(state, false) != CropHarvestLogic.HarvestKind.NONE;
    }

    public boolean isHarvestable(ServerLevel serverLevel, BlockPos pos) {
        if (!serverLevel.isLoaded(pos)) {
            return false;
        }
        BlockState state = serverLevel.getBlockState(pos);
        return classify(state, hasSameStalkBelow(serverLevel, pos, state.getBlock()))
                != CropHarvestLogic.HarvestKind.NONE;
    }

    /**
     * Translates the block state into {@link CropHarvestLogic} flags. Block
     * entities, fluids and unsafe blocks are always rejected there.
     */
    private static CropHarvestLogic.HarvestKind classify(BlockState state, boolean hasSameStalkBelow) {
        Block block = state.getBlock();
        if (block instanceof CropBlock crop) {
            boolean isExcluded = state.hasBlockEntity() || !state.getFluidState().isEmpty();
            if (isExcluded) {
                return CropHarvestLogic.HarvestKind.NONE;
            }
            return crop.isMaxAge(state)
                    ? CropHarvestLogic.HarvestKind.CROP_REPLANT
                    : CropHarvestLogic.HarvestKind.NONE;
        }
        IntegerProperty ageProperty = ageProperty(state);
        boolean hasAge = ageProperty != null;
        int ageValue = hasAge ? state.getValue(ageProperty) : 0;
        int ageMax = hasAge ? Collections.max(ageProperty.getPossibleValues()) : 0;
        boolean isKnownSpecial = block instanceof NetherWartBlock
                || block instanceof SweetBerryBushBlock
                || block instanceof CocoaBlock
                || block instanceof SugarCaneBlock
                || block instanceof BambooStalkBlock;
        boolean isExcluded = block instanceof BaseFireBlock
                || block instanceof LiquidBlock
                || block instanceof GrowingPlantHeadBlock
                || block instanceof ChorusFlowerBlock
                || block instanceof FrostedIceBlock
                || block instanceof TurtleEggBlock
                || block instanceof net.minecraft.world.level.block.StemBlock
                || block instanceof net.minecraft.world.level.block.AttachedStemBlock
                || block instanceof net.minecraft.world.level.block.CactusBlock
                || block instanceof net.minecraft.world.level.block.SaplingBlock
                || block instanceof net.minecraft.world.level.block.BambooSaplingBlock
                || (!isKnownSpecial
                        && !(block instanceof net.minecraft.world.level.block.BushBlock)
                        && !(block instanceof net.minecraft.world.level.block.BonemealableBlock));
        return CropHarvestLogic.classify(
                false,
                block instanceof NetherWartBlock,
                block instanceof SweetBerryBushBlock,
                block instanceof CocoaBlock,
                block instanceof SugarCaneBlock || block instanceof BambooStalkBlock,
                hasSameStalkBelow,
                state.hasBlockEntity(),
                !state.getFluidState().isEmpty(),
                isExcluded,
                hasAge,
                ageValue,
                ageMax);
    }

    @Nullable
    private static IntegerProperty ageProperty(BlockState state) {
        if (state.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty property) {
            return property;
        }
        return null;
    }

    private static boolean hasSameStalkBelow(ServerLevel serverLevel, BlockPos pos, Block block) {
        if (!(block instanceof SugarCaneBlock) && !(block instanceof BambooStalkBlock)) {
            return false;
        }
        return serverLevel.isLoaded(pos.below()) && serverLevel.getBlockState(pos.below()).is(block);
    }

    /**
     * Harvests the mature crop at {@code pos}, replanting when a seed is
     * among the drops. Returns the remaining drops (possibly empty) on
     * success, or {@code null} when the block is not harvestable, steam is
     * insufficient or the block yields nothing.
     */
    @Nullable
    public List<ItemStack> harvestAt(ServerLevel serverLevel, BlockPos pos) {
        if (!serverLevel.isLoaded(pos)) {
            return null;
        }
        BlockState state = serverLevel.getBlockState(pos);
        Block block = state.getBlock();
        CropHarvestLogic.HarvestKind kind = classify(state,
                hasSameStalkBelow(serverLevel, pos, block));
        if (kind == CropHarvestLogic.HarvestKind.NONE || tank.getFluidAmount() < HARVEST_STEAM_MB) {
            return null;
        }
        if (isProtectedFromBreak(serverLevel, pos, state)) {
            return null;
        }
        List<ItemStack> drops = new ArrayList<>(
                Block.getDrops(state, serverLevel, pos, null, null, ItemStack.EMPTY));
        if (drops.isEmpty()) {
            return null;
        }
        BlockState next;
        switch (kind) {
            case CROP_REPLANT -> next = consumeOne(drops, block.asItem())
                    ? ((CropBlock) block).getStateForAge(0)
                    : Blocks.AIR.defaultBlockState();
            case NETHER_WART -> next = consumeOne(drops, Items.NETHER_WART)
                    ? state.setValue(NetherWartBlock.AGE, 0)
                    : Blocks.AIR.defaultBlockState();
            case SWEET_BERRY -> next = state.setValue(SweetBerryBushBlock.AGE, 1);
            case COCOA -> next = consumeOne(drops, Items.COCOA_BEANS)
                    ? state.setValue(CocoaBlock.AGE, 0)
                    : Blocks.AIR.defaultBlockState();
            case TOP_STALK -> next = Blocks.AIR.defaultBlockState();
            case GENERIC_AGE_REPLANT -> {
                IntegerProperty age = ageProperty(state);
                next = age != null && consumeOne(drops, block.asItem())
                        ? state.setValue(age, 0)
                        : Blocks.AIR.defaultBlockState();
            }
            default -> {
                return null;
            }
        }
        serverLevel.setBlock(pos, next, Block.UPDATE_ALL);
        tank.drain(HARVEST_STEAM_MB, MoltaFluidHandler.FluidAction.EXECUTE);
        setChanged();
        drops.removeIf(ItemStack::isEmpty);
        return drops;
    }

    /** Runs the block-break protection event so claims and spawn protection can veto the harvest. */
    private boolean isProtectedFromBreak(ServerLevel serverLevel, BlockPos pos, BlockState state) {
        Player fake = fakePlayer(serverLevel);
        fake.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        return !MoltaPlatform.get().canBreakBlock(serverLevel, fake, pos, state);
    }

    private Player fakePlayer(ServerLevel serverLevel) {
        if (fakePlayer == null || fakePlayer.level() != serverLevel) {
            fakePlayer = MoltaPlatform.get().getFakePlayer(serverLevel, FAKE_PROFILE);
        }
        return fakePlayer;
    }

    private static boolean consumeOne(List<ItemStack> drops, Item item) {
        if (item == Items.AIR) {
            return false;
        }
        for (int i = 0; i < drops.size(); i++) {
            ItemStack stack = drops.get(i);
            if (stack.is(item)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    drops.remove(i);
                }
                return true;
            }
        }
        return false;
    }

    /** Drops buffered items at {@code pos}; called when the block is broken. */
    public void dropMachineContents(net.minecraft.world.level.Level level, BlockPos pos) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (MachineFootprint.isCascadeSuppressed()) {
            return;
        }
        if (level instanceof ServerLevel serverLevel) {
            recallBot(serverLevel);
        }
        if (!HammerPickupHelper.isSuppressingDrop(pos)) {
            dropMachineContents(level, pos);
        }
    }

    /** UUID of the bot currently owned by this dock, if any. */
    @Nullable
    public UUID getBotUuid() {
        return botUuid;
    }

    /** Horizontal facing of the dock, defaulting to north if the property is absent. */
    public Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalDirectionalBlock.FACING)
                ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    /** Bay centre on top of the 3px pedestal in front of the back post. */
    public Vec3 getParkingPos() {
        Direction facing = getFacing();
        return new Vec3(
                worldPosition.getX() + 0.5D + facing.getStepX() * 0.1875D,
                worldPosition.getY() + 0.1875D,
                worldPosition.getZ() + 0.5D + facing.getStepZ() * 0.1875D);
    }

    /** Yaw a docked bot faces, matching the dock facing. */
    public float getParkingYaw() {
        return getFacing().toYRot();
    }

    /** Step-out point a launching bot takes in front of the dock. */
    public Vec3 getLaunchPos() {
        Direction facing = getFacing();
        return new Vec3(
                worldPosition.getX() + 0.5D + facing.getStepX() * 0.85D,
                worldPosition.getY() + 0.1875D,
                worldPosition.getZ() + 0.5D + facing.getStepZ() * 0.85D);
    }

    /** Re-seats the linked bot on the bay after the dock was rotated. */
    public void resyncDockedBot(ServerLevel serverLevel) {
        HarvesterBotEntity bot = findBot(serverLevel);
        if (bot != null && bot.isDocked()) {
            bot.snapToDock(this);
        }
    }

    /** Returns the linked bot's cargo to the dock buffer and discards the bot. */
    public void recallBot(ServerLevel serverLevel) {
        HarvesterBotEntity bot = findBot(serverLevel);
        if (bot != null) {
            bot.insertCargoInto(inventory);
            bot.dropCargo();
            bot.discard();
        }
        if (botUuid != null) {
            botUuid = null;
            setChanged();
        }
    }

    public void openMenu(Player player) {
        if (level == null || level.isClientSide()) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new SteamHarvesterDockMenu(windowId, playerInventory, SteamHarvesterDockBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        if (tickCount == 1 || tickCount % MANAGE_INTERVAL == 0) {
            HarvesterBotEntity bot = ensureBot(serverLevel);
            pushOutputs(serverLevel);
            boolean busy = bot != null && (!bot.isDocked() || bot.getHarvestTarget() != null || bot.isReturning());
            if (busy || tickCount == 1 || tickCount % IDLE_SCAN_INTERVAL == 0) {
                updateBotTarget(serverLevel, bot);
            }
            setActive(bot != null && (!bot.isDocked() || bot.getHarvestTarget() != null));
        }
        if (active != lastSyncedActive) {
            lastSyncedActive = active;
            setChanged();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    private HarvesterBotEntity ensureBot(ServerLevel serverLevel) {
        HarvesterBotEntity bot = findBot(serverLevel);
        if (bot != null) {
            if (!bot.getUUID().equals(botUuid)) {
                botUuid = bot.getUUID();
                setChanged();
            }
            return bot;
        }
        HarvesterBotEntity spawned = ModEntities.HARVESTER_BOT.get()
                .create(serverLevel, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (spawned == null) {
            return null;
        }
        spawned.setDockPos(worldPosition);
        spawned.snapToDock(this);
        serverLevel.addFreshEntity(spawned);
        botUuid = spawned.getUUID();
        setChanged();
        return spawned;
    }

    @Nullable
    private HarvesterBotEntity findBot(ServerLevel serverLevel) {
        if (botUuid != null) {
            Entity entity = serverLevel.getEntity(botUuid);
            if (entity instanceof HarvesterBotEntity bot && bot.isAlive() && !bot.isRemoved()
                    && worldPosition.equals(bot.getDockPos())) {
                return bot;
            }
        }
        AABB area = new AABB(worldPosition).inflate(BOT_SEARCH_RADIUS);
        List<HarvesterBotEntity> bots = serverLevel.getEntitiesOfClass(HarvesterBotEntity.class, area,
                bot -> bot.isAlive() && !bot.isRemoved() && worldPosition.equals(bot.getDockPos()));
        if (bots.isEmpty()) {
            return null;
        }
        Vec3 parking = getParkingPos();
        HarvesterBotEntity nearest = bots.get(0);
        double best = nearest.distanceToSqr(parking.x, parking.y, parking.z);
        for (int i = 1; i < bots.size(); i++) {
            HarvesterBotEntity candidate = bots.get(i);
            double dist = candidate.distanceToSqr(parking.x, parking.y, parking.z);
            if (dist < best) {
                best = dist;
                nearest = candidate;
            }
        }
        return nearest;
    }

    private void updateBotTarget(ServerLevel serverLevel, @Nullable HarvesterBotEntity bot) {
        if (bot == null) {
            setActive(false);
            return;
        }
        if (bot.isReturning()) {
            // The bot is heading home to unload: do not push a new target until it finishes.
            return;
        }
        if (tank.getFluidAmount() < HARVEST_STEAM_MB || !bot.hasCargoSpace()) {
            bot.setHarvestTarget(null);
            setActive(false);
            return;
        }
        long gameTime = serverLevel.getGameTime();
        BlockPos current = bot.getHarvestTarget();
        if (current != null && withinSearch(current) && isHarvestable(serverLevel, current)
                && !bot.isCropBlocked(current, gameTime)) {
            setActive(true);
            return;
        }
        BlockPos next = findNearestHarvestable(serverLevel, bot.position(), pos -> !bot.isCropBlocked(pos, gameTime));
        bot.setHarvestTarget(next);
        setActive(next != null);
    }

    private boolean withinSearch(BlockPos pos) {
        int dx = pos.getX() - worldPosition.getX();
        int dy = pos.getY() - worldPosition.getY();
        int dz = pos.getZ() - worldPosition.getZ();
        return Math.abs(dy) <= SEARCH_VERTICAL && dx * dx + dz * dz <= SEARCH_RADIUS_SQ;
    }

    @Nullable
    private BlockPos findNearestHarvestable(ServerLevel serverLevel) {
        return findNearestHarvestable(serverLevel, Vec3.atCenterOf(worldPosition), null);
    }

    /** Nearest mature crop within the dock search box to {@code origin}, or {@code null} if none. */
    @Nullable
    public BlockPos findNearestHarvestable(ServerLevel serverLevel, Vec3 origin) {
        return findNearestHarvestable(serverLevel, origin, null);
    }

    /** Nearest mature crop within the dock search box to {@code origin} matching {@code filter}, or {@code null}. */
    @Nullable
    public BlockPos findNearestHarvestable(ServerLevel serverLevel, Vec3 origin, @Nullable Predicate<BlockPos> filter) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = -SEARCH_VERTICAL; dy <= SEARCH_VERTICAL; dy++) {
            for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
                for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                    if (dx * dx + dz * dz > SEARCH_RADIUS_SQ) {
                        continue;
                    }
                    cursor.set(worldPosition.getX() + dx, worldPosition.getY() + dy, worldPosition.getZ() + dz);
                    if (!isHarvestable(serverLevel, cursor)) {
                        continue;
                    }
                    if (filter != null && !filter.test(cursor)) {
                        continue;
                    }
                    double dist = origin.distanceToSqr(cursor.getX() + 0.5D, cursor.getY() + 0.5D,
                            cursor.getZ() + 0.5D);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = cursor.immutable();
                    }
                }
            }
        }
        return best;
    }

    private void setActive(boolean value) {
        if (active != value) {
            active = value;
            setChanged();
        }
    }

    private void pushOutputs(ServerLevel serverLevel) {
        boolean movedAny = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (Direction dir : Direction.values()) {
                if (remaining.isEmpty()) {
                    break;
                }
                BlockPos neighborPos = worldPosition.relative(dir);
                if (!serverLevel.isLoaded(neighborPos)) {
                    continue;
                }
                if (!(serverLevel.getBlockEntity(neighborPos) instanceof ItemPipeBlockEntity pipe)) {
                    continue;
                }
                Direction pipeSide = dir.getOpposite();
                if (pipe.connection(pipeSide) != PipeConnection.NORMAL) {
                    continue;
                }
                ItemStack simulated = pipe.pushIntoNetwork(remaining.copy(), pipeSide, true);
                int insertable = remaining.getCount() - simulated.getCount();
                if (insertable <= 0) {
                    continue;
                }
                ItemStack offer = remaining.copyWithCount(insertable);
                ItemStack left = pipe.pushIntoNetwork(offer, pipeSide, false);
                int moved = insertable - left.getCount();
                if (moved > 0) {
                    remaining.shrink(moved);
                    movedAny = true;
                }
            }
            if (remaining.getCount() != stack.getCount()) {
                inventory.setStackInSlot(slot, remaining);
            }
        }
        if (movedAny) {
            setChanged();
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        inventory.save(tag.child("Inventory"));
        tank.save(tag.child("SteamTank"));
        tag.putBoolean("Active", active);
        tag.putBoolean("Deployed", true);
        if (botUuid != null) {
            tag.store("BotUuid", net.minecraft.core.UUIDUtil.CODEC, botUuid);
        }
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        tag.child("Inventory").ifPresent(inventory::load);
        tag.child("SteamTank").ifPresent(tank::load);
        active = tag.getBooleanOr("Active", false);
        lastSyncedActive = active;
        botUuid = tag.read("BotUuid", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        if (tag.getBooleanOr("Deployed", false)) {
            CompoundTag deployedTag = new CompoundTag();
            deployedTag.putBoolean("Deployed", true);
            animation.loadDeployTag(deployedTag);
        }
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    /** Fill-only external view: pipes push steam in, never pull it out. */
    private final class FillOnlyFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? SteamHarvesterDockBlockEntity.this.tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && isSteamFluid(stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isSteamFluid(resource)) {
                return 0;
            }
            return SteamHarvesterDockBlockEntity.this.tank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return tank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            tank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            tank.onFinalCommit();
        }
    }

    /** Extract-only external view: pipes and hoppers pull output, never insert. */
    private final class ExtractOnlyItemHandler implements MoltaItemHandler {
        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(inventory);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, inventory);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(inventory);
        }
    }
}
