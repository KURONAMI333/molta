package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.logic.SubterraneanBoreLogic;
import com.kuronami.molta.logic.SubterraneanBoreLogic.DrillTier;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SubterraneanBoreBlock;
import com.kuronami.molta.registry.menu.SubterraneanBoreMenu;
import com.kuronami.molta.worldgen.OreWorldgenScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Subterranean bore: pays superheated steam per tick and keeps extracting raw
 * ores forever while a drill head is fitted. The drill tier sets the steam
 * cost, the cycle speed, the drops per cycle and the rare-metal chance;
 * tantalum and palladium only appear when the bore's 3x3 footprint sits
 * directly on bedrock. The overworld ore table is learned at server start by
 * {@link OreWorldgenScanner}.
 *
 * <p>Inventory: slots 0-8 and 12-14 outputs, slots 9-10 upgrade modules, slot 11 drill head.
 */
public class SubterraneanBoreBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int TOTAL_SLOTS = 15;
    public static final int DRILL_SLOT = 11;
    public static final int BASE_STEAM_PER_TICK = 60;
    public static final int BASE_TICKS = SubterraneanBoreLogic.BASE_CYCLE_TICKS;

    public static final int[] OUTPUT_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 12, 13, 14};
    private static final int[] MODULE_SLOTS = {9, 10};

    private final MachineAnimation<SubterraneanBoreBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    private long seed;
    private long cycle;
    private boolean initialized;

    public SubterraneanBoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUBTERRANEAN_BORE.get(), pos, state, TOTAL_SLOTS);
    }

    public int getSlots() {
        return getInventory().getSlots();
    }

    @Override
    protected boolean isSteamTankFluid(MoltaFluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot == DRILL_SLOT) {
            return DrillTier.forItemId(itemId(stack)).isFitted();
        }
        if (slot == 9 || slot == 10) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES) && !isParallelChamber(stack);
        }
        return isOutputSlot(slot);
    }

    @Override
    public boolean allowsParallelChamber() {
        return false;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == DRILL_SLOT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        for (int output : OUTPUT_SLOTS) {
            if (output == slot) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected int[] outputSlots() {
        return OUTPUT_SLOTS;
    }

    @Override
    protected int[] moduleSlots() {
        return MODULE_SLOTS;
    }

    @Override
    public int baseSteamPerTick() {
        int tierSteam = drillTier().steamPerTick();
        if (tierSteam <= 0) {
            return BASE_STEAM_PER_TICK;
        }
        return Math.max(1, (int) Math.round(tierSteam * MoltaConfig.subterraneanBoreSteamCostPercent() / 100.0));
    }

    @Override
    protected MachineFootprint footprint() {
        return SubterraneanBoreBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SubterraneanBoreBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    /** Completed extraction cycles; the bore never depletes. */
    public long getCycle() {
        return cycle;
    }

    public DrillTier drillTier() {
        return DrillTier.forItemId(itemId(inventory.getStackInSlot(DRILL_SLOT)));
    }

    public int getDrillTierLevel() {
        return drillTier().level();
    }

    /** The fitted drill's item id ({@code ""} when none), for the HUD. */
    public String getDrillItemId() {
        ItemStack stack = inventory.getStackInSlot(DRILL_SLOT);
        return stack.isEmpty() ? "" : itemId(stack);
    }

    public boolean isBedrockBand() {
        if (level == null
                || !SubterraneanBoreLogic.isOverworldDimensionId(level.dimension().location().toString())) {
            return false;
        }
        Direction facing = getBlockState().getValue(SubterraneanBoreBlock.FACING);
        int lowest = 0;
        for (net.minecraft.core.Vec3i offset : SubterraneanBoreBlock.FOOTPRINT.worldOffsets(facing)) {
            lowest = Math.min(lowest, offset.getY());
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (level.getBlockState(worldPosition.offset(dx, lowest - 1, dz))
                        .is(net.minecraft.world.level.block.Blocks.BEDROCK)) {
                    return true;
                }
            }
        }
        return false;
    }

    public int getBedrockBandFlag() {
        return isBedrockBand() ? 1 : 0;
    }

    /** Installs a held drill, handing the previously fitted one back to the player. */
    public boolean installDrill(Player player, ItemStack held) {
        if (!DrillTier.forItemId(itemId(held)).isFitted()) {
            return false;
        }
        ItemStack current = inventory.getStackInSlot(DRILL_SLOT);
        inventory.setStackInSlot(DRILL_SLOT, held.copyWithCount(1));
        held.shrink(1);
        if (!current.isEmpty()) {
            if (!player.getInventory().add(current) && level != null) {
                ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), current);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
            }
        }
        setChanged();
        return true;
    }

    /** Removes the fitted drill into {@code player}'s hand or inventory; true when one was removed. */
    public boolean removeDrill(Player player) {
        ItemStack current = inventory.getStackInSlot(DRILL_SLOT);
        if (current.isEmpty()) {
            return false;
        }
        inventory.setStackInSlot(DRILL_SLOT, ItemStack.EMPTY);
        if (!player.getInventory().add(current) && level != null) {
            ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), current);
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
        setChanged();
        return true;
    }

    /** True when {@code stack} is one of the three drill heads. */
    public static boolean isDrill(ItemStack stack) {
        return DrillTier.forItemId(itemId(stack)).isFitted();
    }

    private static String itemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    @Override
    protected int progressValue() {
        return progress;
    }

    @Override
    protected int effectiveTicksValue() {
        return effectiveTicks;
    }

    private void ensureInitialized() {
        if (initialized || level == null) {
            return;
        }
        seed = level instanceof net.minecraft.server.level.ServerLevel serverLevel
                ? SubterraneanBoreLogic.positionSeed(serverLevel.getSeed(),
                        worldPosition.getX(), worldPosition.getY(), worldPosition.getZ())
                : 0L;
        initialized = true;
        setChanged();
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        ensureInitialized();
        DrillTier tier = drillTier();
        if (!tier.isFitted()) {
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        List<String> ids = SubterraneanBoreLogic.outputsForCycle(
                OreWorldgenScanner.weights(), tier, isBedrockBand(), seed, cycle);
        if (ids.isEmpty()) {
            setActive(false);
            return;
        }
        List<ItemStack> outputs = new ArrayList<>(ids.size());
        for (String id : ids) {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(id));
            if (item == null) {
                setActive(false);
                return;
            }
            outputs.add(new ItemStack(item, 1));
        }
        if (!canFitAll(outputs)) {
            setActive(false);
            return;
        }
        if (progress == 0) {
            effectiveTicks = effectiveTicksFor(tier.cycleTicks());
        }
        if (!consumeSteam(steamPerTickFor(baseSteamPerTick()))) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            for (ItemStack output : outputs) {
                ItemStack remainder = insertIntoOutputs(output);
                if (!remainder.isEmpty()) {
                    setActive(false);
                    return;
                }
            }
            cycle++;
            progress = 0;
            setChanged();
        }
    }

    /**
     * True when every stack fits into the output slots together. The check runs
     * on a virtual copy of the slots, so a partial insert can never happen: one
     * stack that does not fit refuses the whole cycle instead of duplicating the
     * stacks already inserted.
     */
    private boolean canFitAll(List<ItemStack> stacks) {
        int[] slots = outputSlots();
        ItemStack[] virtual = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) {
            virtual[i] = inventory.getStackInSlot(slots[i]).copy();
        }
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (int i = 0; i < virtual.length && !remaining.isEmpty(); i++) {
                ItemStack existing = virtual[i];
                int limit = Math.min(remaining.getMaxStackSize(), inventory.getSlotLimit(slots[i]));
                if (existing.isEmpty()) {
                    int moved = Math.min(remaining.getCount(), limit);
                    virtual[i] = remaining.copyWithCount(moved);
                    remaining.shrink(moved);
                } else if (ItemStack.isSameItemSameTags(existing, remaining)) {
                    int moved = Math.min(Math.max(0, limit - existing.getCount()), remaining.getCount());
                    existing.grow(moved);
                    remaining.shrink(moved);
                }
            }
            if (!remaining.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new SubterraneanBoreMenu(windowId, playerInventory, SubterraneanBoreBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SubterraneanBoreBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putBoolean("Initialized", initialized);
        tag.putLong("Seed", seed);
        tag.putLong("Cycle", cycle);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(widenInventoryTag(tag));
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        initialized = tag.getBoolean("Initialized");
        seed = tag.getLong("Seed");
        cycle = tag.getLong("Cycle");
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Keeps the 15-slot handler size when reading old 12-slot saves. */
    private static CompoundTag widenInventoryTag(CompoundTag tag) {
        if (!tag.contains("Inventory")) {
            return tag;
        }
        CompoundTag copy = tag.copy();
        CompoundTag inventoryTag = copy.getCompound("Inventory");
        inventoryTag.putInt("Size", TOTAL_SLOTS);
        copy.put("Inventory", inventoryTag);
        return copy;
    }

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SubterraneanBoreBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
