package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamGrappleItem;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;

/**
 * Magma Core controller. The v2.0 Wave 1A teardown removed the old shell
 * solver and port cells; this controller keeps the forge inventory, the
 * fluid tanks and the core forging loop as the foundation the Wave 4
 * monument rebuild grows from. It never forms a multiblock on its own.
 */
public class MagmaCoreBlockEntity extends BlockEntity implements IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 64_000;
    public static final int STEAM_CAPACITY_MB = 64_000;
    public static final int BLAZE_CAPACITY_MB = 16_000;
    public static final int COOLANT_CAPACITY_MB = 16_000;
    public static final int CATALYST_CAPACITY_MB = 16_000;

    public static final int FORGE_BASE_TICKS = 200;

    public static final int STATE_INVALID = 0;
    public static final int STATE_VALID = 1;
    public static final int STATE_SUSPENDED = 2;
    public static final int STATE_SCRAM = 3;

    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot < 0 || slot > 2) {
                return false;
            }
            if (level == null) {
                return true;
            }
            var recipes = level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get());
            if (recipes.isEmpty()) {
                return true;
            }
            for (RecipeHolder<CoreForgingRecipe> holder : recipes) {
                for (Ingredient ingredient : holder.value().getIngredients()) {
                    if (ingredient.test(stack)) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final FluidTank waterTank = new FluidTank(WATER_CAPACITY_MB,
            stack -> com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack));
    private final FluidTank steamTank = tank(STEAM_CAPACITY_MB, null);
    private final FluidTank blazeTank = tank(BLAZE_CAPACITY_MB, ModFluids.GEOTHERMAL_FUEL.get());
    private final FluidTank coolantTank = tank(COOLANT_CAPACITY_MB, ModFluids.COOLANT_FLUID.get());
    private final FluidTank catalystTank = tank(CATALYST_CAPACITY_MB, ModFluids.CATALYST_OIL.get());
    private final IFluidHandler externalHandler = new CoreHandler();

    private boolean active;
    private int forgeProgress;
    private int forgeDuration = FORGE_BASE_TICKS;
    @Nullable
    private ResourceLocation lastForgeRecipeId;
    private int clientRenderTempK = 300;

    public MagmaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), pos, state);
        steamTank.setValidator(stack -> stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    }

    private FluidTank tank(int capacity, net.minecraft.world.level.material.Fluid fluid) {
        return new FluidTank(capacity, stack -> fluid == null || stack.getFluid() == fluid) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    // ------------------------------------------------------------------ API

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public FluidTank getBlazeTank() {
        return blazeTank;
    }

    public FluidTank getCoolantTank() {
        return coolantTank;
    }

    public FluidTank getCatalystTank() {
        return catalystTank;
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getBlazeAmount() {
        return blazeTank.getFluidAmount();
    }

    public int getCoolantAmount() {
        return coolantTank.getFluidAmount();
    }

    public int getCatalystAmount() {
        return catalystTank.getFluidAmount();
    }

    /** The Wave 4 monument rebuild re-introduces a formed shell; this controller has none. */
    public boolean isFormed() {
        return false;
    }

    public boolean isOpenTower() {
        return false;
    }

    @Nullable
    public BlockPos getOrigin() {
        return null;
    }

    public int getExtX() {
        return 0;
    }

    public int getExtY() {
        return 0;
    }

    public int getExtZ() {
        return 0;
    }

    public int stateCode() {
        return STATE_INVALID;
    }

    public int getMaxTempK() {
        return clientRenderTempK;
    }

    public int getLastSteamPerTickMb() {
        return 0;
    }

    public int getForgeProgress() {
        return forgeProgress;
    }

    public int getForgeDuration() {
        return forgeDuration;
    }

    public int comparatorOutput() {
        return 0;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        float steam = (float) steamTank.getFluidAmount() / STEAM_CAPACITY_MB;
        return Math.max(0.0F, Math.min(1.0F, steam));
    }

    @Override
    public IFluidHandler externalFluidHandler() {
        return externalHandler;
    }

    @Override
    public net.neoforged.neoforge.items.IItemHandler externalItemHandler() {
        return null;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        dropContents(level, pos);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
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
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player p) {
                return new MagmaCoreMenu(windowId, playerInventory, MagmaCoreBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    // ------------------------------------------------------------- ticking

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        forgeTick();
        active = forgeProgress > 0;
        com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
        setChanged();
    }

    private int drain(FluidTank tank, int amountMb) {
        if (amountMb <= 0) {
            return 0;
        }
        return tank.drain(amountMb, IFluidHandler.FluidAction.EXECUTE).getAmount();
    }

    private void forgeTick() {
        CoreForgingRecipe recipe = null;
        int[] matchedSlots = null;
        ItemStack forgedResult = ItemStack.EMPTY;
        ResourceLocation recipeId = null;
        if (level != null) {
            int effectiveTempK = getMaxTempK();
            CoreForgingRecipeInput input = new CoreForgingRecipeInput(
                    inventory.getStackInSlot(0), inventory.getStackInSlot(1), inventory.getStackInSlot(2));
            ItemStack out = inventory.getStackInSlot(3);
            for (RecipeHolder<CoreForgingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get())) {
                CoreForgingRecipe candidate = holder.value();
                if (effectiveTempK < candidate.minTempK()) {
                    continue;
                }
                int[] slots = candidate.matchSlots(input);
                if (slots == null) {
                    continue;
                }
                ItemStack result = forgeResult(candidate, slots);
                boolean canOutput = !result.isEmpty() && (out.isEmpty()
                        || (ItemStack.isSameItemSameComponents(out, result)
                                && out.getCount() + result.getCount() <= out.getMaxStackSize()));
                if (!canOutput || steamTank.getFluidAmount() < candidate.steamPerTick()) {
                    continue;
                }
                recipe = candidate;
                matchedSlots = slots;
                forgedResult = result;
                recipeId = holder.id();
                break;
            }
        }
        if (recipe == null) {
            forgeProgress = 0;
            forgeDuration = FORGE_BASE_TICKS;
            lastForgeRecipeId = null;
            return;
        }
        if (!recipeId.equals(lastForgeRecipeId)) {
            // A different recipe must never inherit the previous one's progress.
            forgeProgress = 0;
            lastForgeRecipeId = recipeId;
        }
        int baseDuration = Math.max(1, recipe.durationTicks());
        forgeDuration = MoltaConfig.scaleDurationPercent(baseDuration, MoltaConfig.coreForgingTimePercent());
        drain(steamTank, recipe.steamPerTick());
        forgeProgress++;
        if (forgeProgress >= forgeDuration) {
            forgeProgress = 0;
            for (int slot : matchedSlots) {
                inventory.extractItem(slot, 1, false);
            }
            ItemStack out = inventory.getStackInSlot(3);
            if (out.isEmpty()) {
                inventory.setStackInSlot(3, forgedResult.copy());
            } else {
                out.grow(forgedResult.getCount());
                inventory.setStackInSlot(3, out);
            }
        }
    }

    /**
     * Recipe output with the enchantments of enchanted gear inputs carried
     * over, so upgrading an enchanted dwarven piece never strips it.
     */
    private ItemStack forgeResult(CoreForgingRecipe recipe, int[] slots) {
        ItemStack result = recipe.result().copy();
        if (!isEquipmentOrTool(result)) {
            return result;
        }
        ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(
                result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        boolean changed = false;
        for (int slot : slots) {
            ItemStack input = inventory.getStackInSlot(slot);
            if (!isEquipmentOrTool(input)) {
                continue;
            }
            ItemEnchantments enchantments = input.get(DataComponents.ENCHANTMENTS);
            if (enchantments == null || enchantments.isEmpty()) {
                continue;
            }
            for (var entry : enchantments.entrySet()) {
                merged.upgrade(entry.getKey(), entry.getIntValue());
                changed = true;
            }
        }
        if (changed) {
            result.set(DataComponents.ENCHANTMENTS, merged.toImmutable());
        }
        return result;
    }

    /** Gear and tools whose enchantments follow an upgrade, as opposed to plain materials. */
    private static boolean isEquipmentOrTool(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof ArmorItem
                || stack.getItem() instanceof SmithingHammerItem
                || stack.getItem() instanceof SteamGrappleItem
                || stack.isDamageableItem());
    }

    // ----------------------------------------------------------------- NBT

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.put("BlazeTank", blazeTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CoolantTank", coolantTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CatalystTank", catalystTank.writeToNBT(provider, new CompoundTag()));
        tag.putInt("ForgeProgress", forgeProgress);
        if (lastForgeRecipeId != null) {
            tag.putString("ForgeRecipe", lastForgeRecipeId.toString());
        }
        tag.putBoolean("Active", active);
        tag.putInt("RenderTempK", getMaxTempK());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("BlazeTank")) {
            blazeTank.readFromNBT(provider, tag.getCompound("BlazeTank"));
        }
        if (tag.contains("CoolantTank")) {
            coolantTank.readFromNBT(provider, tag.getCompound("CoolantTank"));
        }
        if (tag.contains("CatalystTank")) {
            catalystTank.readFromNBT(provider, tag.getCompound("CatalystTank"));
        }
        forgeProgress = tag.getInt("ForgeProgress");
        lastForgeRecipeId = tag.contains("ForgeRecipe")
                ? ResourceLocation.tryParse(tag.getString("ForgeRecipe")) : null;
        active = tag.getBoolean("Active");
        clientRenderTempK = tag.contains("RenderTempK") ? tag.getInt("RenderTempK") : 300;
    }

    /** Lightweight render-only update tag instead of full solver arrays. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Active", active);
        tag.putInt("RenderTempK", getMaxTempK());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        active = tag.getBoolean("Active");
        clientRenderTempK = tag.contains("RenderTempK") ? tag.getInt("RenderTempK") : 300;
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
            HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag, lookupProvider);
        }
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Controller capability view: water / blaze / coolant / catalyst are
     * fill-only, steam is drain-only.
     */
    private final class CoreHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 5;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tankFluid(tank).getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tankFluid(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tankFluid(tank).isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            FluidTank target = fillTarget(resource.getFluid());
            return target != null ? target.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.SUPERHEATED_STEAM.get()) {
                return FluidStack.EMPTY;
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return steamTank.drain(maxDrain, action);
        }

        private FluidTank tankFluid(int tank) {
            return switch (tank) {
                case 0 -> waterTank;
                case 1 -> steamTank;
                case 2 -> blazeTank;
                case 3 -> coolantTank;
                default -> catalystTank;
            };
        }

        private FluidTank fillTarget(net.minecraft.world.level.material.Fluid fluid) {
            if (fluid == Fluids.WATER) {
                return waterTank;
            }
            if (fluid == ModFluids.GEOTHERMAL_FUEL.get()) {
                return blazeTank;
            }
            if (fluid == ModFluids.COOLANT_FLUID.get()) {
                return coolantTank;
            }
            if (fluid == ModFluids.CATALYST_OIL.get()) {
                return catalystTank;
            }
            return null;
        }
    }
}
