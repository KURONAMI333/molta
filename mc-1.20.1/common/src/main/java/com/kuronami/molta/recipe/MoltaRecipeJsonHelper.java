package com.kuronami.molta.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Direct JSON / buffer helpers shared by Molta's 1.20.1 recipe serializers.
 * Accepts the 1.21.1 generated shapes ({@code {"id":...,"count":N}},
 * {@code {"item":...}}, {@code {"tag":...}}, {@code {"id":...,"amount":N}})
 * so the 370 custom recipe files stay identical across bands.
 */
public final class MoltaRecipeJsonHelper {

    private MoltaRecipeJsonHelper() {
    }

    public static ResourceLocation requireId(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            throw new JsonParseException("Missing string field '" + key + "'");
        }
        return new ResourceLocation(element.getAsString());
    }

    @Nullable
    public static ResourceLocation optionalId(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        return new ResourceLocation(element.getAsString());
    }

    public static int getInt(JsonObject json, String key, int defaultValue) {
        JsonElement element = json.get(key);
        return element == null || element.isJsonNull() ? defaultValue : element.getAsInt();
    }

    public static float getFloat(JsonObject json, String key, float defaultValue) {
        JsonElement element = json.get(key);
        return element == null || element.isJsonNull() ? defaultValue : element.getAsFloat();
    }

    public static boolean getBoolean(JsonObject json, String key, boolean defaultValue) {
        JsonElement element = json.get(key);
        return element == null || element.isJsonNull() ? defaultValue : element.getAsBoolean();
    }

    public static String getString(JsonObject json, String key, String defaultValue) {
        JsonElement element = json.get(key);
        return element == null || element.isJsonNull() ? defaultValue : element.getAsString();
    }

    public static List<String> stringList(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return List.of();
        }
        if (element.isJsonPrimitive()) {
            return List.of(element.getAsString());
        }
        if (!element.isJsonArray()) {
            return List.of();
        }
        JsonArray array = element.getAsJsonArray();
        List<String> result = new ArrayList<>(array.size());
        for (JsonElement entry : array) {
            if (entry != null && entry.isJsonPrimitive()) {
                result.add(entry.getAsString());
            }
        }
        return List.copyOf(result);
    }

    // ---------------------------------------------------------------- item stacks

    /** Parses {@code {"id":...,"count":N}} or {@code {"item":...,"count":N}}; count defaults to 1. */
    public static ItemStack parseItemStack(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return ItemStack.EMPTY;
        }
        if (element.isJsonPrimitive()) {
            return itemStackFromId(new ResourceLocation(element.getAsString()), 1);
        }
        if (!element.isJsonObject()) {
            return ItemStack.EMPTY;
        }
        JsonObject json = element.getAsJsonObject();
        ResourceLocation id = null;
        if (json.has("id") && json.get("id").isJsonPrimitive()) {
            id = new ResourceLocation(json.get("id").getAsString());
        } else if (json.has("item") && json.get("item").isJsonPrimitive()) {
            id = new ResourceLocation(json.get("item").getAsString());
        }
        if (id == null) {
            return ItemStack.EMPTY;
        }
        int count = 1;
        if (json.has("count") && json.get("count").isJsonPrimitive()) {
            count = json.get("count").getAsInt();
        } else if (json.has("Count") && json.get("Count").isJsonPrimitive()) {
            count = json.get("Count").getAsInt();
        }
        return itemStackFromId(id, count);
    }

    public static ItemStack itemStack(JsonObject json, String key, ItemStack defaultValue) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return defaultValue;
        }
        return parseItemStack(element);
    }

    public static ItemStack itemStack(JsonObject json, String key) {
        return itemStack(json, key, ItemStack.EMPTY);
    }

    public static ItemStack itemStackFromId(ResourceLocation id, int count) {
        if (id != null && !id.getPath().isEmpty() && !BuiltInRegistries.ITEM.containsKey(id)) {
            throw new JsonSyntaxException("Unknown item/fluid id: " + id);
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == net.minecraft.world.item.Items.AIR || count <= 0) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, count);
    }

    // ---------------------------------------------------------------- fluids

    /** Parses {@code {"id":...,"amount":N}} or {@code {"fluid":...,"amount":N}}. */
    public static MoltaFluidStack parseFluidStack(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return MoltaFluidStack.EMPTY;
        }
        if (element.isJsonPrimitive()) {
            return fluidStackFromId(new ResourceLocation(element.getAsString()), 1000);
        }
        if (!element.isJsonObject()) {
            return MoltaFluidStack.EMPTY;
        }
        JsonObject json = element.getAsJsonObject();
        ResourceLocation id = null;
        if (json.has("id") && json.get("id").isJsonPrimitive()) {
            id = new ResourceLocation(json.get("id").getAsString());
        } else if (json.has("fluid") && json.get("fluid").isJsonPrimitive()) {
            id = new ResourceLocation(json.get("fluid").getAsString());
        }
        if (id == null) {
            return MoltaFluidStack.EMPTY;
        }
        int amount = getInt(json, "amount", 0);
        return fluidStackFromId(id, amount);
    }

    public static MoltaFluidStack fluidStack(JsonObject json, String key, MoltaFluidStack defaultValue) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return defaultValue;
        }
        return parseFluidStack(element);
    }

    public static MoltaFluidStack fluidStack(JsonObject json, String key) {
        return fluidStack(json, key, MoltaFluidStack.EMPTY);
    }

    public static MoltaFluidStack fluidStackFromId(ResourceLocation id, int amount) {
        if (id != null && !id.getPath().isEmpty() && !BuiltInRegistries.FLUID.containsKey(id)) {
            throw new JsonSyntaxException("Unknown item/fluid id: " + id);
        }
        if (amount <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(id);
        if (fluid == null || fluid == Fluids.EMPTY) {
            return MoltaFluidStack.EMPTY;
        }
        return new MoltaFluidStack(fluid, amount);
    }

    // ---------------------------------------------------------------- tags

    public static TagKey<Fluid> fluidTag(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            throw new JsonParseException("Missing fluid tag field '" + key + "'");
        }
        return TagKey.create(Registries.FLUID, new ResourceLocation(element.getAsString()));
    }

    public static TagKey<Item> itemTag(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            throw new JsonParseException("Missing item tag field '" + key + "'");
        }
        return TagKey.create(Registries.ITEM, new ResourceLocation(element.getAsString()));
    }

    // ---------------------------------------------------------------- ingredients

    public static Ingredient parseIngredient(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return Ingredient.EMPTY;
        }
        if (element.isJsonArray() && element.getAsJsonArray().size() == 0) {
            return Ingredient.EMPTY;
        }
        return Ingredient.fromJson(element);
    }

    public static Ingredient ingredient(JsonObject json, String key, Ingredient defaultValue) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return defaultValue;
        }
        return parseIngredient(element);
    }

    public static Ingredient ingredient(JsonObject json, String key) {
        return ingredient(json, key, Ingredient.EMPTY);
    }

    // ---------------------------------------------------------------- buffer helpers

    public static void writeItemStack(FriendlyByteBuf buf, ItemStack stack) {
        buf.writeItem(stack == null ? ItemStack.EMPTY : stack);
    }

    public static ItemStack readItemStack(FriendlyByteBuf buf) {
        ItemStack stack = buf.readItem();
        return stack == null ? ItemStack.EMPTY : stack;
    }

    public static void writeIngredient(FriendlyByteBuf buf, Ingredient ingredient) {
        (ingredient == null ? Ingredient.EMPTY : ingredient).toNetwork(buf);
    }

    public static Ingredient readIngredient(FriendlyByteBuf buf) {
        return Ingredient.fromNetwork(buf);
    }

    public static void writeFluidStack(FriendlyByteBuf buf, MoltaFluidStack stack) {
        MoltaFluidStack safe = stack == null ? MoltaFluidStack.EMPTY : stack;
        boolean present = !safe.isEmpty();
        buf.writeBoolean(present);
        if (present) {
            safe.writeToPacket(buf);
        }
    }

    public static MoltaFluidStack readFluidStack(FriendlyByteBuf buf) {
        if (!buf.readBoolean()) {
            return MoltaFluidStack.EMPTY;
        }
        return MoltaFluidStack.readFromPacket(buf);
    }

    public static void writeFluidTag(FriendlyByteBuf buf, TagKey<Fluid> tag) {
        buf.writeResourceLocation(tag.location());
    }

    public static TagKey<Fluid> readFluidTag(FriendlyByteBuf buf) {
        return TagKey.create(Registries.FLUID, buf.readResourceLocation());
    }

    public static void writeItemTag(FriendlyByteBuf buf, TagKey<Item> tag) {
        buf.writeResourceLocation(tag.location());
    }

    public static TagKey<Item> readItemTag(FriendlyByteBuf buf) {
        return TagKey.create(Registries.ITEM, buf.readResourceLocation());
    }

    public static void writeStringList(FriendlyByteBuf buf, List<String> values) {
        List<String> safe = values == null ? List.of() : values;
        buf.writeVarInt(safe.size());
        for (String value : safe) {
            buf.writeUtf(value == null ? "" : value);
        }
    }

    public static List<String> readStringList(FriendlyByteBuf buf) {
        int size = Math.max(0, buf.readVarInt());
        List<String> result = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            result.add(buf.readUtf());
        }
        return List.copyOf(result);
    }
}
