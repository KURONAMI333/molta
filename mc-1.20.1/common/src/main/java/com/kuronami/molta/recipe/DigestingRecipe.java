package com.kuronami.molta.recipe;

import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Steam digester recipe ({@code molta:digesting}): processes a primary item,
 * an optional secondary item, and an optional tagged input fluid under a BAR
 * pressure window ({@code minBar..maxBar}) with a one-shot cycle-end steam
 * blowdown ({@code blowdownMb}) to produce an item, a chance secondary item,
 * and/or an output fluid.
 */
public class DigestingRecipe implements Recipe<DigestingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "digesting/unbound");
    private final Ingredient input;
    private final int inputCount;
    private final Optional<Ingredient> secondaryInput;
    private final int secondaryInputCount;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final int inputFluidMb;
    private final float minBar;
    private final float maxBar;
    private final int blowdownMb;
    private final ItemStack outputItem;
    private final Optional<TagKey<Item>> outputTag;
    private final int outputCount;
    private final ItemStack secondaryOutput;
    private final Optional<TagKey<Item>> secondaryTag;
    private final int secondaryOutputCount;
    private final float secondaryChance;
    private final MoltaFluidStack outputFluid;
    private final List<String> preferredNamespaces;
    private final int ticks;

    public DigestingRecipe(
            Ingredient input, int inputCount,
            Optional<Ingredient> secondaryInput, int secondaryInputCount,
            Optional<TagKey<Fluid>> inputFluidTag, int inputFluidMb,
            float minBar, float maxBar, int blowdownMb,
            ItemStack outputItem, Optional<TagKey<Item>> outputTag, int outputCount,
            ItemStack secondaryOutput, Optional<TagKey<Item>> secondaryTag,
            int secondaryOutputCount, float secondaryChance,
            MoltaFluidStack outputFluid, List<String> preferredNamespaces, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        Optional<Ingredient> normalizedSecondary = secondaryInput == null ? Optional.empty() : secondaryInput;
        if (normalizedSecondary.isPresent() && normalizedSecondary.get().isEmpty()) {
            normalizedSecondary = Optional.empty();
        }
        this.secondaryInput = normalizedSecondary;
        this.secondaryInputCount = Math.max(0, secondaryInputCount);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.inputFluidMb = Math.max(0, inputFluidMb);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
        this.blowdownMb = Math.max(0, blowdownMb);
        this.outputItem = outputItem == null ? ItemStack.EMPTY : outputItem.copy();
        this.outputTag = outputTag == null ? Optional.empty() : outputTag;
        this.outputCount = Math.max(1, outputCount);
        this.secondaryOutput = secondaryOutput == null ? ItemStack.EMPTY : secondaryOutput.copy();
        this.secondaryTag = secondaryTag == null ? Optional.empty() : secondaryTag;
        this.secondaryOutputCount = Math.max(1, secondaryOutputCount);
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.outputFluid = outputFluid == null ? MoltaFluidStack.EMPTY : outputFluid.copy();
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.ticks = Math.max(1, ticks);
    }

    public DigestingRecipe(
            ResourceLocation id,
            Ingredient input, int inputCount,
            Optional<Ingredient> secondaryInput, int secondaryInputCount,
            Optional<TagKey<Fluid>> inputFluidTag, int inputFluidMb,
            float minBar, float maxBar, int blowdownMb,
            ItemStack outputItem, Optional<TagKey<Item>> outputTag, int outputCount,
            ItemStack secondaryOutput, Optional<TagKey<Item>> secondaryTag,
            int secondaryOutputCount, float secondaryChance,
            MoltaFluidStack outputFluid, List<String> preferredNamespaces, int ticks) {
        this(input, inputCount, secondaryInput, secondaryInputCount, inputFluidTag, inputFluidMb,
                minBar, maxBar, blowdownMb, outputItem, outputTag, outputCount,
                secondaryOutput, secondaryTag, secondaryOutputCount, secondaryChance,
                outputFluid, preferredNamespaces, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(DigestingRecipeInput recipeInput, Level level) {
        ItemStack primary = recipeInput.primary();
        if (primary.isEmpty() || primary.getCount() < inputCount || !input.test(primary)) {
            return false;
        }
        if (secondaryInputCount > 0 && secondaryInput.isPresent()) {
            ItemStack secondary = recipeInput.secondary();
            if (secondary.isEmpty() || secondary.getCount() < secondaryInputCount
                    || !secondaryInput.get().test(secondary)) {
                return false;
            }
        }
        if (inputFluidMb > 0 && inputFluidTag.isPresent()) {
            MoltaFluidStack fluid = recipeInput.fluid();
            if (fluid.isEmpty() || !fluid.is(inputFluidTag.get()) || fluid.getAmount() < inputFluidMb) {
                return false;
            }
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete primary output item; empty if {@code outputTag} has no members. */
    public ItemStack resolveOutput() {
        if (!outputTag.isPresent()) {
            return outputItem.copy();
        }
        return resolveTag(outputTag.get(), preferredNamespaces, outputCount);
    }

    /** Resolves the concrete primary output item via the item registry; empty when unresolved. */
    public ItemStack resolveOutput(RegistryAccess registries) {
        if (!outputTag.isPresent()) {
            return outputItem.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveOutput();
    }

    /** Resolves the concrete secondary output item; empty if {@code secondaryTag} has no members. */
    public ItemStack resolveSecondary() {
        if (!secondaryTag.isPresent()) {
            return secondaryOutput.copy();
        }
        return resolveTag(secondaryTag.get(), preferredNamespaces, secondaryOutputCount);
    }

    /** Resolves the concrete secondary output item via the item registry; empty when unresolved. */
    public ItemStack resolveSecondary(RegistryAccess registries) {
        if (!secondaryTag.isPresent()) {
            return secondaryOutput.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveSecondary();
    }

    /** True when the primary output tag currently resolves to no registered item. */
    public boolean hasUnresolvedOutput() {
        return outputTag.isPresent() && resolveOutput().isEmpty();
    }

    @Override
    public ItemStack assemble(DigestingRecipeInput input, RegistryAccess registries) {
        return resolveOutput(registries);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return resolveOutput(registries);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        secondaryInput.ifPresent(list::add);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.DIGESTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.DIGESTING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public Optional<Ingredient> getSecondaryInput() {
        return secondaryInput;
    }

    public int getSecondaryInputCount() {
        return secondaryInputCount;
    }

    public Optional<TagKey<Fluid>> getInputFluidTag() {
        return inputFluidTag;
    }

    public int getInputFluidMb() {
        return inputFluidMb;
    }

    public float getMinBar() {
        return minBar;
    }

    public float getMaxBar() {
        return maxBar;
    }

    public int getBlowdownMb() {
        return blowdownMb;
    }

    public ItemStack getOutputItem() {
        return resolveOutput();
    }

    public Optional<TagKey<Item>> getOutputTag() {
        return outputTag;
    }

    public int getOutputCount() {
        return outputCount;
    }

    public ItemStack getSecondaryOutput() {
        return resolveSecondary();
    }

    public Optional<TagKey<Item>> getSecondaryTag() {
        return secondaryTag;
    }

    public int getSecondaryOutputCount() {
        return secondaryOutputCount;
    }

    public float getSecondaryChance() {
        return secondaryChance;
    }

    public MoltaFluidStack getOutputFluid() {
        return outputFluid.copy();
    }

    public List<String> getPreferredNamespaces() {
        return preferredNamespaces;
    }

    public int getTicks() {
        return ticks;
    }

    private static ItemStack resolveTag(TagKey<Item> tag, List<String> preferredNamespaces, int count) {
        var holderSet = BuiltInRegistries.ITEM.getTag(tag);
        if (holderSet.isEmpty()) {
            return ItemStack.EMPTY;
        }
        List<String> ids = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        for (Holder<Item> holder : holderSet.get()) {
            holder.unwrapKey().ifPresent(key -> {
                ids.add(key.location().toString());
                items.add(holder.value());
            });
        }
        String chosen = TagOutputResolverLogic.selectPreferred(ids, preferredNamespaces);
        if (chosen != null) {
            int index = ids.indexOf(chosen);
            if (index >= 0) {
                return new ItemStack(items.get(index), Math.max(1, count));
            }
        }
        return ItemStack.EMPTY;
    }

    private static Optional<TagKey<Item>> optionalItemTag(JsonObject json, String key) {
        ResourceLocation tagId = MoltaRecipeJsonHelper.optionalId(json, key);
        return tagId == null ? Optional.empty() : Optional.of(TagKey.create(Registries.ITEM, tagId));
    }

    private static Optional<TagKey<Fluid>> optionalFluidTag(JsonObject json, String key) {
        ResourceLocation tagId = MoltaRecipeJsonHelper.optionalId(json, key);
        return tagId == null ? Optional.empty() : Optional.of(TagKey.create(Registries.FLUID, tagId));
    }

    private static Optional<TagKey<Item>> readOptionalItemTag(FriendlyByteBuf buf) {
        return buf.readBoolean() ? Optional.of(MoltaRecipeJsonHelper.readItemTag(buf)) : Optional.empty();
    }

    private static void writeOptionalItemTag(FriendlyByteBuf buf, Optional<TagKey<Item>> tag) {
        buf.writeBoolean(tag.isPresent());
        tag.ifPresent(value -> MoltaRecipeJsonHelper.writeItemTag(buf, value));
    }

    private static Optional<TagKey<Fluid>> readOptionalFluidTag(FriendlyByteBuf buf) {
        return buf.readBoolean() ? Optional.of(MoltaRecipeJsonHelper.readFluidTag(buf)) : Optional.empty();
    }

    private static void writeOptionalFluidTag(FriendlyByteBuf buf, Optional<TagKey<Fluid>> tag) {
        buf.writeBoolean(tag.isPresent());
        tag.ifPresent(value -> MoltaRecipeJsonHelper.writeFluidTag(buf, value));
    }

    public static class Serializer implements RecipeSerializer<DigestingRecipe> {

        @Override
        public DigestingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            int inputCount = MoltaRecipeJsonHelper.getInt(json, "input_count", 1);
            Optional<Ingredient> secondaryInput = json.has("secondary_input") && !json.get("secondary_input").isJsonNull()
                    ? Optional.of(MoltaRecipeJsonHelper.ingredient(json, "secondary_input")).filter(i -> !i.isEmpty())
                    : Optional.empty();
            int secondaryInputCount = MoltaRecipeJsonHelper.getInt(json, "secondary_input_count", 0);
            Optional<TagKey<Fluid>> inputFluidTag = optionalFluidTag(json, "input_fluid_tag");
            int inputFluidMb = MoltaRecipeJsonHelper.getInt(json, "input_fluid_mb", 0);
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 3.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            int blowdownMb = MoltaRecipeJsonHelper.getInt(json, "blowdown_mb", 400);
            ItemStack outputItem = MoltaRecipeJsonHelper.itemStack(json, "output_item");
            Optional<TagKey<Item>> outputTag = optionalItemTag(json, "output_tag");
            int outputCount = MoltaRecipeJsonHelper.getInt(json, "output_count", 1);
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.itemStack(json, "secondary_output");
            Optional<TagKey<Item>> secondaryTag = optionalItemTag(json, "secondary_tag");
            int secondaryOutputCount = MoltaRecipeJsonHelper.getInt(json, "secondary_count", 1);
            float secondaryChance = MoltaRecipeJsonHelper.getFloat(json, "secondary_chance", 0.0F);
            MoltaFluidStack outputFluid = MoltaRecipeJsonHelper.fluidStack(json, "output_fluid");
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 100);
            return new DigestingRecipe(recipeId, input, inputCount, secondaryInput, secondaryInputCount,
                    inputFluidTag, inputFluidMb, minBar, maxBar, blowdownMb,
                    outputItem, outputTag, outputCount, secondaryOutput, secondaryTag,
                    secondaryOutputCount, secondaryChance, outputFluid, preferredNamespaces, ticks);
        }

        @Override
        public @Nullable DigestingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            int inputCount = buf.readVarInt();
            Optional<Ingredient> secondaryInput = buf.readBoolean()
                    ? Optional.of(MoltaRecipeJsonHelper.readIngredient(buf))
                    : Optional.empty();
            int secondaryInputCount = buf.readVarInt();
            Optional<TagKey<Fluid>> inputFluidTag = readOptionalFluidTag(buf);
            int inputFluidMb = buf.readVarInt();
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            int blowdownMb = buf.readVarInt();
            ItemStack outputItem = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> outputTag = readOptionalItemTag(buf);
            int outputCount = buf.readVarInt();
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> secondaryTag = readOptionalItemTag(buf);
            int secondaryOutputCount = buf.readVarInt();
            float secondaryChance = buf.readFloat();
            MoltaFluidStack outputFluid = MoltaRecipeJsonHelper.readFluidStack(buf);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            int ticks = buf.readVarInt();
            return new DigestingRecipe(recipeId, input, inputCount, secondaryInput, secondaryInputCount,
                    inputFluidTag, inputFluidMb, minBar, maxBar, blowdownMb,
                    outputItem, outputTag, outputCount, secondaryOutput, secondaryTag,
                    secondaryOutputCount, secondaryChance, outputFluid, preferredNamespaces, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, DigestingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            buf.writeVarInt(recipe.inputCount);
            buf.writeBoolean(recipe.secondaryInput.isPresent());
            recipe.secondaryInput.ifPresent(ing -> MoltaRecipeJsonHelper.writeIngredient(buf, ing));
            buf.writeVarInt(recipe.secondaryInputCount);
            writeOptionalFluidTag(buf, recipe.inputFluidTag);
            buf.writeVarInt(recipe.inputFluidMb);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
            buf.writeVarInt(recipe.blowdownMb);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.outputItem);
            writeOptionalItemTag(buf, recipe.outputTag);
            buf.writeVarInt(recipe.outputCount);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.secondaryOutput);
            writeOptionalItemTag(buf, recipe.secondaryTag);
            buf.writeVarInt(recipe.secondaryOutputCount);
            buf.writeFloat(recipe.secondaryChance);
            MoltaRecipeJsonHelper.writeFluidStack(buf, recipe.outputFluid);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
