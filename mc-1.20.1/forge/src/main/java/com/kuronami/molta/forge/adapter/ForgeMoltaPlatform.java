package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.curios.MoltaCuriosCompat;
import com.kuronami.molta.network.MoltaNetwork;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * Forge 1.20.1 implementation of {@link MoltaPlatform}.
 */
public final class ForgeMoltaPlatform implements MoltaPlatform {

    public static final ForgeMoltaPlatform INSTANCE = new ForgeMoltaPlatform();

    private ForgeMoltaPlatform() {
    }

    /** Registers the Forge 1.20.1 chunk-ticket validation callback during common setup. */
    public static void registerChunkLoadingCallback() {
        ForgeChunkManager.setForcedChunkLoadingCallback(Molta.MODID, (level, helper) ->
                helper.getBlockTickets().forEach((pos, chunks) -> {
                    if (!(level.getBlockEntity(pos) instanceof AnchorCoreBlockEntity)) {
                        helper.removeAllTickets(pos);
                    }
                }));
    }

    @Override
    public String getPlatformName() {
        return "Forge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.production;
    }

    @Override
    public boolean isClientSideEnvironment() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public MoltaTransfer transfer() {
        return ForgeMoltaTransfer.INSTANCE;
    }

    @Override
    public MoltaNetwork network() {
        return ForgeMoltaNetwork.INSTANCE;
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return BlockEntityType.Builder.of(factory::apply, blocks).build(null);
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createBlockPosMenuType(
            BlockPosMenuFactory<T> factory) {
        return IForgeMenuType.create((windowId, playerInventory, buf) ->
                factory.create(windowId, playerInventory, buf.readBlockPos()));
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createIntMenuType(
            IntMenuFactory<T> factory) {
        return IForgeMenuType.create((windowId, playerInventory, buf) ->
                factory.create(windowId, playerInventory, buf.readInt()));
    }

    @Override
    public CreativeModeTab.Builder createCreativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    public void openBlockMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        NetworkHooks.openScreen(player, provider, pos);
    }

    @Override
    public void openEntityMenu(ServerPlayer player, MenuProvider provider, int entityId) {
        NetworkHooks.openScreen(player, provider, buf -> buf.writeInt(entityId));
    }

    @Override
    public void forceChunk(ServerLevel level, BlockPos ownerPos, int chunkX, int chunkZ, boolean add) {
        ForgeChunkManager.forceChunk(level, Molta.MODID, ownerPos, chunkX, chunkZ, add, true);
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
        BlockEvent.BreakEvent breakEvent = new BlockEvent.BreakEvent(level, pos, state, actor);
        MinecraftForge.EVENT_BUS.post(breakEvent);
        return !breakEvent.isCanceled();
    }

    @Override
    public boolean canPlaceBlock(ServerLevel level, Player actor, BlockPos pos,
            net.minecraft.core.Direction face, BlockState placedAgainst) {
        if (!level.mayInteract(actor, pos)) {
            return false;
        }
        BlockEvent.EntityPlaceEvent placeEvent = new BlockEvent.EntityPlaceEvent(
                net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(), level, pos),
                placedAgainst, actor);
        MinecraftForge.EVENT_BUS.post(placeEvent);
        return !placeEvent.isCanceled();
    }

    @Override
    public String commonTagNamespace() {
        return "forge";
    }

    @Override
    public TagKey<Block> commonOresBlockTag() {
        return Tags.Blocks.ORES;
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
        return ForgeHooks.getBurnTime(stack, recipeType);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.getCraftingRemainingItem();
    }

    @Override
    public boolean hasPersistentFlag(ServerPlayer player, String key) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        return persisted.getBoolean(key) || data.getBoolean(key);
    }

    @Override
    public void setPersistentFlag(ServerPlayer player, String key) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(key, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }
}
