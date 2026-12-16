package com.kuronami.molta.gametest;

import com.kuronami.molta.Molta;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every loaded Molta recipe must survive the network round trip: the server
 * syncs recipes to clients with each serializer's stream codec, so a recipe
 * holding an empty item or fluid stack must encode and decode without
 * throwing (the DistillingRecipe OPTIONAL_STREAM_CODEC defect).
 */
@GameTestHolder(Molta.MODID)
@PrefixGameTestTemplate(false)
public class MoltaRecipeCodecGameTests {

    @GameTest(template = "empty", templateNamespace = Molta.MODID, timeoutTicks = 100)
    public static void everyMoltaRecipeSurvivesTheNetworkRoundTrip(GameTestHelper helper) {
        int checked = 0;
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (!holder.id().getNamespace().equals(Molta.MODID)) {
                continue;
            }
            Recipe<?> recipe = holder.value();
            StreamCodec<RegistryFriendlyByteBuf, Recipe<?>> codec = codecOf(recipe.getSerializer());

            RegistryFriendlyByteBuf out = new RegistryFriendlyByteBuf(
                    Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                codec.encode(out, recipe);
            } catch (RuntimeException error) {
                throw new AssertionError("recipe failed to encode for the network: "
                        + holder.id() + " (" + error + ")", error);
            }
            byte[] sent = ByteBufUtil.getBytes(out);

            RegistryFriendlyByteBuf in = new RegistryFriendlyByteBuf(
                    Unpooled.wrappedBuffer(sent), helper.getLevel().registryAccess());
            Recipe<?> decoded;
            try {
                decoded = codec.decode(in);
            } catch (RuntimeException error) {
                throw new AssertionError("recipe failed to decode from the network: "
                        + holder.id() + " (" + error + ")", error);
            }
            helper.assertTrue(decoded != null, "recipe decoded to null: " + holder.id());
            helper.assertTrue(in.readableBytes() == 0,
                    "recipe codec left bytes unread: " + holder.id() + " (" + in.readableBytes() + ")");

            RegistryFriendlyByteBuf again = new RegistryFriendlyByteBuf(
                    Unpooled.buffer(), helper.getLevel().registryAccess());
            codec.encode(again, decoded);
            helper.assertTrue(java.util.Arrays.equals(sent, ByteBufUtil.getBytes(again)),
                    "recipe re-encoded to different bytes: " + holder.id());
            checked++;
        }
        helper.assertTrue(checked >= 100,
                "expected the whole Molta recipe set to sync, only checked " + checked);
        helper.succeed();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static StreamCodec<RegistryFriendlyByteBuf, Recipe<?>> codecOf(RecipeSerializer<?> serializer) {
        return (StreamCodec) serializer.streamCodec();
    }
}
