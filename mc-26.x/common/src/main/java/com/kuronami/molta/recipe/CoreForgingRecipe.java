package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Magma Core forging recipe: one to three item ingredients (matched in any
 * slot order), a minimum core temperature, superheated steam per tick, a
 * duration and one item output. Catalyst injectors shorten the duration.
 */
public class CoreForgingRecipe implements Recipe<CoreForgingRecipeInput> {
    private final List<Ingredient> ingredients;
    private final int minTempK;
    private final int steamPerTick;
    private final int durationTicks;
    private final @Nullable ItemStackTemplate result;

    public CoreForgingRecipe(List<Ingredient> ingredients, int minTempK, int steamPerTick,
            int durationTicks, ItemStack result) {
        this(ingredients, minTempK, steamPerTick, durationTicks, toTemplate(result));
    }

    private CoreForgingRecipe(List<Ingredient> ingredients, int minTempK, int steamPerTick,
            int durationTicks, @Nullable ItemStackTemplate result) {
        this.ingredients = ingredients == null ? List.of() : List.copyOf(ingredients);
        this.minTempK = Math.max(1, minTempK);
        this.steamPerTick = Math.max(1, steamPerTick);
        this.durationTicks = Math.max(1, durationTicks);
        this.result = result;
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    /**
     * Slot indices consumed by this recipe for {@code input}, in ingredient
     * order, or {@code null} when the input does not match. Each slot is used
     * at most once, so order does not matter.
     */
    @Nullable
    public int[] matchSlots(CoreForgingRecipeInput input) {
        int[] slots = new int[ingredients.size()];
        boolean[] used = new boolean[input.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            boolean matched = false;
            for (int slot = 0; slot < input.size(); slot++) {
                if (used[slot]) {
                    continue;
                }
                ItemStack stack = input.getItem(slot);
                if (!stack.isEmpty() && ingredient != null && ingredient.test(stack)) {
                    used[slot] = true;
                    slots[i] = slot;
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return null;
            }
        }
        return slots;
    }

    @Override
    public boolean matches(CoreForgingRecipeInput input, Level level) {
        return matchSlots(input) != null;
    }

    @Override
    public ItemStack assemble(CoreForgingRecipeInput input) {
        return materialize(result);
    }

    @Override
    public boolean showNotification() {
        return true;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.addAll(ingredients);
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<CoreForgingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.CORE_FORGING.get();
    }

    @Override
    public RecipeType<? extends Recipe<CoreForgingRecipeInput>> getType() {
        return ModRecipeTypes.CORE_FORGING.get();
    }

    public int minTempK() {
        return minTempK;
    }

    public int steamPerTick() {
        return steamPerTick;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public ItemStack result() {
        return materialize(result);
    }

    public static final class Serializer {
        public static final MapCodec<CoreForgingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.listOf(1, 3).fieldOf("ingredients").forGetter(r -> r.ingredients),
                Codec.INT.fieldOf("min_temp_k").forGetter(r -> r.minTempK),
                Codec.INT.fieldOf("steam_per_tick").forGetter(r -> r.steamPerTick),
                Codec.INT.fieldOf("duration_ticks").forGetter(r -> r.durationTicks),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result)
        ).apply(instance, (ingredients, minTempK, steamPerTick, durationTicks, result) ->
                new CoreForgingRecipe(ingredients, minTempK, steamPerTick, durationTicks, result)));

        public static final StreamCodec<RegistryFriendlyByteBuf, CoreForgingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    ByteBufCodecs.VAR_INT.encode(buf, r.ingredients.size());
                    for (Ingredient ingredient : r.ingredients) {
                        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ingredient);
                    }
                    ByteBufCodecs.VAR_INT.encode(buf, r.minTempK);
                    ByteBufCodecs.VAR_INT.encode(buf, r.steamPerTick);
                    ByteBufCodecs.VAR_INT.encode(buf, r.durationTicks);
                    ItemStackTemplate.STREAM_CODEC.encode(buf, r.result);
                },
                buf -> {
                    int count = ByteBufCodecs.VAR_INT.decode(buf);
                    List<Ingredient> ingredients = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        ingredients.add(Ingredient.CONTENTS_STREAM_CODEC.decode(buf));
                    }
                    return new CoreForgingRecipe(
                            ingredients,
                            ByteBufCodecs.VAR_INT.decode(buf),
                            ByteBufCodecs.VAR_INT.decode(buf),
                            ByteBufCodecs.VAR_INT.decode(buf),
                            ItemStackTemplate.STREAM_CODEC.decode(buf));
                });

        public static RecipeSerializer<CoreForgingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
