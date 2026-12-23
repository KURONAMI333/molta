package com.kuronami.molta.platform;

import com.kuronami.molta.network.MoltaNetwork;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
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
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/**
 * Server-safe loader SPI for Molta. Concrete implementations live in the
 * loader modules (e.g. {@code NeoMoltaPlatform}) and are installed at mod
 * startup via {@link MoltaServices#initPlatform(MoltaPlatform)}.
 */
public interface MoltaPlatform {

    @FunctionalInterface
    interface BlockPosMenuFactory<T extends AbstractContainerMenu> {
        T create(int containerId, Inventory playerInventory, BlockPos pos);
    }

    @FunctionalInterface
    interface IntMenuFactory<T extends AbstractContainerMenu> {
        T create(int containerId, Inventory playerInventory, int entityId);
    }

    String getPlatformName();

    boolean isModLoaded(String modId);

    boolean isDevelopmentEnvironment();

    boolean isClientSideEnvironment();

    // Transfer & Network
    MoltaTransfer transfer();

    MoltaNetwork network();

    // Registry factories
    <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks);

    <T extends AbstractContainerMenu> MenuType<T> createBlockPosMenuType(
            BlockPosMenuFactory<T> factory);

    <T extends AbstractContainerMenu> MenuType<T> createIntMenuType(
            IntMenuFactory<T> factory);

    CreativeModeTab.Builder createCreativeTabBuilder();

    // Menu opening (BlockPos / entityId sync)
    void openBlockMenu(ServerPlayer player, MenuProvider provider, BlockPos pos);

    void openEntityMenu(ServerPlayer player, MenuProvider provider, int entityId);

    // Chunk loading
    void forceChunk(ServerLevel level, BlockPos ownerPos, int chunkX, int chunkZ, boolean add);

    // FakePlayer & Break permission
    ServerPlayer getFakePlayer(ServerLevel level, GameProfile profile);

    boolean canBreakBlock(ServerLevel level, Player actor, BlockPos pos, BlockState state);

    default boolean canPlaceBlock(ServerLevel level, Player actor, BlockPos pos,
            net.minecraft.core.Direction face, BlockState placedAgainst) {
        return level.mayInteract(actor, pos);
    }

    // Tags & optional integrations
    /** Namespace other mods use for shared/common tag ids ("c" by default). */
    default String commonTagNamespace() {
        return "c";
    }

    TagKey<Block> commonOresBlockTag();

    @Nullable
    ItemStack findAccessoryBacktank(Player player);

    // Item/Player loader extensions
    int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType);

    ItemStack getCraftingRemainingItem(ItemStack stack);

    boolean hasPersistentFlag(ServerPlayer player, String key);

    void setPersistentFlag(ServerPlayer player, String key);

    static MoltaPlatform get() {
        return MoltaServices.platform();
    }

    static void init(MoltaPlatform platform) {
        MoltaServices.initPlatform(platform);
    }
}
