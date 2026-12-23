package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.curios.MoltaCuriosCompat;
import com.kuronami.molta.network.MoltaNetwork;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * NeoForge 1.21.1 implementation of {@link MoltaPlatform}.
 */
public final class NeoMoltaPlatform implements MoltaPlatform {

    public static final NeoMoltaPlatform INSTANCE = new NeoMoltaPlatform();

    public static final TicketController ANCHOR_CORE_TICKETS = new TicketController(
            Identifier.fromNamespaceAndPath(Molta.MODID, "anchor_core"),
            (level, helper) -> helper.getBlockTickets().forEach((pos, chunks) -> {
                if (!(level.getBlockEntity(pos) instanceof AnchorCoreBlockEntity)) {
                    helper.removeAllTickets(pos);
                }
            }));

    private NeoMoltaPlatform() {
    }

    @Override
    public String getPlatformName() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.isProduction();
    }

    @Override
    public boolean isClientSideEnvironment() {
        return FMLEnvironment.getDist().isClient();
    }

    @Override
    public MoltaTransfer transfer() {
        return NeoMoltaTransfer.INSTANCE;
    }

    @Override
    public MoltaNetwork network() {
        return NeoMoltaNetwork.INSTANCE;
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return new BlockEntityType<>((pos, state) -> factory.apply(pos, state), blocks);
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createBlockPosMenuType(
            BlockPosMenuFactory<T> factory) {
        return IMenuTypeExtension.create((windowId, playerInventory, buf) ->
                factory.create(windowId, playerInventory, buf.readBlockPos()));
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createIntMenuType(
            IntMenuFactory<T> factory) {
        return IMenuTypeExtension.create((windowId, playerInventory, buf) ->
                factory.create(windowId, playerInventory, buf.readInt()));
    }

    @Override
    public CreativeModeTab.Builder createCreativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    public void openBlockMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        MoltaMenuOpening.openBlockMenu(player, provider, pos);
    }

    @Override
    public void openEntityMenu(ServerPlayer player, MenuProvider provider, int entityId) {
        MoltaMenuOpening.openEntityMenu(player, provider, entityId);
    }

    @Override
    public void forceChunk(ServerLevel level, BlockPos ownerPos, int chunkX, int chunkZ, boolean add) {
        ANCHOR_CORE_TICKETS.forceChunk(level, ownerPos, chunkX, chunkZ, add, true);
    }

    @Override
    public ServerPlayer getFakePlayer(ServerLevel level, GameProfile profile) {
        if (profile == null) {
            return FakePlayerFactory.getMinecraft(level);
        }
        return FakePlayerFactory.get(level, profile);
    }

    @Override
    public boolean canBreakBlock(ServerLevel level, Player actor, BlockPos pos, BlockState state) {
        BreakBlockEvent breakEvent = new BreakBlockEvent(level, pos, state, actor);
        NeoForge.EVENT_BUS.post(breakEvent);
        return !breakEvent.isCanceled();
    }

    @Override
    public boolean canPlaceBlock(ServerLevel level, Player actor, BlockPos pos,
            net.minecraft.core.Direction face, BlockState placedAgainst) {
        if (!level.mayInteract(actor, pos)) {
            return false;
        }
        BlockEvent.EntityPlaceEvent placeEvent = new BlockEvent.EntityPlaceEvent(
                net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, pos),
                placedAgainst, actor);
        NeoForge.EVENT_BUS.post(placeEvent);
        return !placeEvent.isCanceled();
    }

    @Override
    public TagKey<Block> commonOresBlockTag() {
        return MoltaNeoForgeTags.commonOresBlockTag();
    }

    @Override
    @Nullable
    public ItemStack findAccessoryBacktank(Player player) {
        if (!isModLoaded("curios")) {
            return null;
        }
        return MoltaCuriosCompat.findBacktank(player);
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) {
        return MoltaFuelCompat.burnTime(stack, recipeType);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        ItemStackTemplate remainder = stack.getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }

    @Override
    public boolean hasPersistentFlag(ServerPlayer player, String key) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG).orElseGet(CompoundTag::new);
        return persisted.getBoolean(key).orElse(false) || data.getBoolean(key).orElse(false);
    }

    @Override
    public void setPersistentFlag(ServerPlayer player, String key) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG).orElseGet(CompoundTag::new);
        persisted.putBoolean(key, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }
}
