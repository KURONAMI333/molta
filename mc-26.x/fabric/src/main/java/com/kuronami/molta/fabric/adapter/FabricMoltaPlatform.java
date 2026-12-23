package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.network.MoltaNetwork;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaTransfer;
import com.mojang.authlib.GameProfile;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.item.v1.FabricItem;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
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
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Fabric 26.3 implementation of {@link MoltaPlatform}.
 */
public final class FabricMoltaPlatform implements MoltaPlatform {

    public static final FabricMoltaPlatform INSTANCE = new FabricMoltaPlatform();

    private static final TagKey<Block> COMMON_ORES_TAG = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));

    private static volatile MinecraftServer currentServer;

    private FabricMoltaPlatform() {
    }

    public static void setCurrentServer(@Nullable MinecraftServer server) {
        currentServer = server;
    }

    public static @Nullable MinecraftServer currentServer() {
        return currentServer;
    }

    @Override
    public String getPlatformName() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public boolean isClientSideEnvironment() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public MoltaTransfer transfer() {
        return FabricMoltaTransfer.INSTANCE;
    }

    @Override
    public MoltaNetwork network() {
        return FabricMoltaNetwork.INSTANCE;
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
            BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return MoltaFabricBlockEntityTypes.create(factory, blocks);
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createBlockPosMenuType(
            BlockPosMenuFactory<T> factory) {
        return new ExtendedMenuType<>(factory::create, BlockPos.STREAM_CODEC);
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createIntMenuType(
            IntMenuFactory<T> factory) {
        return new ExtendedMenuType<>(factory::create, ByteBufCodecs.VAR_INT);
    }

    @Override
    public CreativeModeTab.Builder createCreativeTabBuilder() {
        return FabricCreativeModeTab.builder();
    }

    @Override
    public void openBlockMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        player.openMenu(new ExtendedMenuProvider<BlockPos>() {
            @Override
            public BlockPos getScreenOpeningData(ServerPlayer serverPlayer) {
                return pos;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            @Nullable
            public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player p) {
                return provider.createMenu(syncId, playerInventory, p);
            }
        });
    }

    @Override
    public void openEntityMenu(ServerPlayer player, MenuProvider provider, int entityId) {
        player.openMenu(new ExtendedMenuProvider<Integer>() {
            @Override
            public Integer getScreenOpeningData(ServerPlayer serverPlayer) {
                return entityId;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            @Nullable
            public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player p) {
                return provider.createMenu(syncId, playerInventory, p);
            }
        });
    }

    @Override
    public void forceChunk(ServerLevel level, BlockPos ownerPos, int chunkX, int chunkZ, boolean add) {
        AnchorCoreChunkSavedData.forceChunk(level, ownerPos, chunkX, chunkZ, add);
    }

    @Override
    public ServerPlayer getFakePlayer(ServerLevel level, GameProfile profile) {
        if (profile == null) {
            return FakePlayer.get(level);
        }
        return FakePlayer.get(level, profile);
    }

    @Override
    public boolean canBreakBlock(ServerLevel level, Player actor, BlockPos pos, BlockState state) {
        return PlayerBlockBreakEvents.BEFORE.invoker()
                .beforeBlockBreak(level, actor, pos, state, level.getBlockEntity(pos));
    }

    @Override
    public boolean canPlaceBlock(ServerLevel level, Player actor, BlockPos pos,
            net.minecraft.core.Direction face, BlockState placedAgainst) {
        if (!level.mayInteract(actor, pos)) {
            return false;
        }
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos), face, pos, false);
        return net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker()
                .interact(actor, level, net.minecraft.world.InteractionHand.MAIN_HAND, hit)
                != net.minecraft.world.InteractionResult.FAIL;
    }

    @Override
    public TagKey<Block> commonOresBlockTag() {
        return COMMON_ORES_TAG;
    }

    @Override
    @Nullable
    public ItemStack findAccessoryBacktank(Player player) {
        return null;
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) {
        return MoltaFabricFuelCompat.burnTime(stack, recipeType);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStackTemplate remainder;
        if (stack.getItem() instanceof FabricItem fabricItem) {
            remainder = fabricItem.getCraftingRemainder(stack);
        } else {
            remainder = stack.getItem().getCraftingRemainder();
        }
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }

    @Override
    public boolean hasPersistentFlag(ServerPlayer player, String key) {
        return MoltaPlayerFlagsSavedData.hasFlag(player, key);
    }

    @Override
    public void setPersistentFlag(ServerPlayer player, String key) {
        MoltaPlayerFlagsSavedData.setFlag(player, key);
    }
}
