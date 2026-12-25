package com.kuronami.molta.recipe;

import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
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
    private final @Nullable Ingredient input;
    private final int inputCount;
    private final Optional<Ingredient> secondaryInput;
    private final int secondaryInputCount;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final int inputFluidMb;
    private final float minBar;
    private final float maxBar;
    private final int blowdownMb;
    private final @Nullable ItemStackTemplate outputItem;
    private final Optional<TagKey<Item>> outputTag;
    private final int outputCount;
    private final @Nullable ItemStackTemplate secondaryOutput;
    private final Optional<TagKey<Item>> secondaryTag;
    private final int secondaryOutputCount;
    private final float secondaryChance;
    private final MoltaFluidStack outputFluid;
    private final List<String> preferredNamespaces;
    private final int ticks;

    public DigestingRecipe(
            @Nullable Ingredient input, int inputCount,
            Optional<Ingredient> secondaryInput, int secondaryInputCount,
            Optional<TagKey<Fluid>> inputFluidTag, int inputFluidMb,
            float minBar, float maxBar, int blowdownMb,
            ItemStack outputItem, Optional<TagKey<Item>> outputTag, int outputCount,
            ItemStack secondaryOutput, Optional<TagKey<Item>> secondaryTag,
            int secondaryOutputCount, float secondaryChance,
            MoltaFluidStack outputFluid, List<String> preferredNamespaces, int ticks) {
        this(input, inputCount, secondaryInput, secondaryInputCount,
                inputFluidTag, inputFluidMb, minBar, maxBar, blowdownMb,
                toTemplate(outputItem), outputTag, outputCount,
                toTemplate(secondaryOutput), secondaryTag, secondaryOutputCount, secondaryChance,
                outputFluid, preferredNamespaces, ticks);
    }

    private DigestingRecipe(
            @Nullable Ingredient input, int inputCount,
            Optional<Ingredient> secondaryInput, int secondaryInputCount,
            Optional<TagKey<Fluid>> inputFluidTag, int inputFluidMb,
            float minBar, float maxBar, int blowdownMb,
            @Nullable ItemStackTemplate outputItem, Optional<TagKey<Item>> outputTag, int outputCount,
            @Nullable ItemStackTemplate secondaryOutput, Optional<TagKey<Item>> secondaryTag,
            int secondaryOutputCount, float secondaryChance,
            MoltaFluidStack outputFluid, List<String> preferredNamespaces, int ticks) {
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.secondaryInput = secondaryInput == null ? Optional.empty() : secondaryInput;
        this.secondaryInputCount = Math.max(0, secondaryInputCount);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.inputFluidMb = Math.max(0, inputFluidMb);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
        this.blowdownMb = Math.max(0, blowdownMb);
        this.outputItem = outputItem;
        this.outputTag = outputTag == null ? Optional.empty() : outputTag;
        this.outputCount = Math.max(1, outputCount);
        this.secondaryOutput = secondaryOutput;
        this.secondaryTag = secondaryTag == null ? Optional.empty() : secondaryTag;
        this.secondaryOutputCount = Math.max(1, secondaryOutputCount);
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.outputFluid = outputFluid == null ? MoltaFluidStack.EMPTY : outputFluid.copy();
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.ticks = Math.max(1, ticks);
    }

    private DigestingRecipe(InputSpec in, OutputSpec out) {
        this(in.input(), in.inputCount(), in.secondaryInput(), in.secondaryInputCount(),
                in.inputFluidTag(), in.inputFluidMb(), in.minBar(), in.maxBar(), in.blowdownMb(),
                out.outputItem().orElse(null), out.outputTag(), out.outputCount(),
                out.secondaryOutput().orElse(null), out.secondaryTag(), out.secondaryOutputCount(),
                out.secondaryChance(), out.outputFluid(), out.preferredNamespaces(), out.ticks());
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(DigestingRecipeInput recipeInput, Level level) {
        ItemStack primary = recipeInput.primary();
        if (primary.isEmpty() || primary.getCount() < inputCount || input == null || !input.test(primary)) {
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
            return materialize(outputItem);
        }
        return resolveTag(outputTag.get(), preferredNamespaces, outputCount);
    }

    /** Resolves the concrete primary output item via the item registry; empty when unresolved. */
    public ItemStack resolveOutput(HolderLookup.Provider registries) {
        if (!outputTag.isPresent()) {
            return materialize(outputItem);
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveOutput();
    }

    /** Resolves the concrete secondary output item; empty if {@code secondaryTag} has no members. */
    public ItemStack resolveSecondary() {
        if (!secondaryTag.isPresent()) {
            return materialize(secondaryOutput);
        }
        return resolveTag(secondaryTag.get(), preferredNamespaces, secondaryOutputCount);
    }

    /** Resolves the concrete secondary output item via the item registry; empty when unresolved. */
    public ItemStack resolveSecondary(HolderLookup.Provider registries) {
        if (!secondaryTag.isPresent()) {
            return materialize(secondaryOutput);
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
    public ItemStack assemble(DigestingRecipeInput input) {
        return resolveOutput();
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
        if (input != null) {
            list.add(input);
        }
        secondaryInput.ifPresent(list::add);
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<DigestingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.DIGESTING.get();
    }

    @Override
    public RecipeType<? extends Recipe<DigestingRecipeInput>> getType() {
        return ModRecipeTypes.DIGESTING.get();
    }

    @Nullable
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

    private InputSpec inputSpec() {
        return new InputSpec(input, inputCount, secondaryInput, secondaryInputCount,
                inputFluidTag, inputFluidMb, minBar, maxBar, blowdownMb);
    }

    private OutputSpec outputSpec() {
        return new OutputSpec(Optional.ofNullable(outputItem), outputTag, outputCount,
                Optional.ofNullable(secondaryOutput), secondaryTag, secondaryOutputCount, secondaryChance,
                outputFluid, preferredNamespaces, ticks);
    }

    private static ItemStack resolveTag(TagKey<Item> tag, List<String> preferredNamespaces, int count) {
        List<String> ids = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            holder.unwrapKey().ifPresent(key -> {
                ids.add(key.identifier().toString());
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

    private static StreamCodec<RegistryFriendlyByteBuf, List<String>> stringListStream() {
        return StreamCodec.of(
                (buf, list) -> {
                    if (list == null) {
                        buf.writeVarInt(0);
                        return;
                    }
                    buf.writeVarInt(list.size());
                    for (String s : list) {
                        buf.writeUtf(s);
                    }
                },
                buf -> {
                    int size = buf.readVarInt();
                    List<String> out = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        out.add(buf.readUtf());
                    }
                    return out;
                });
    }

    private static StreamCodec<RegistryFriendlyByteBuf, TagKey<Item>> itemTagStream() {
        return StreamCodec.of(
                (buf, tag) -> buf.writeIdentifier(tag.location()),
                buf -> TagKey.create(Registries.ITEM, buf.readIdentifier()));
    }

    private static StreamCodec<RegistryFriendlyByteBuf, TagKey<Fluid>> fluidTagStream() {
        return StreamCodec.of(
                (buf, tag) -> buf.writeIdentifier(tag.location()),
                buf -> TagKey.create(Registries.FLUID, buf.readIdentifier()));
    }

    private record InputSpec(
            @Nullable Ingredient input, int inputCount,
            Optional<Ingredient> secondaryInput, int secondaryInputCount,
            Optional<TagKey<Fluid>> inputFluidTag, int inputFluidMb,
            float minBar, float maxBar, int blowdownMb) {
    }

    private record OutputSpec(
            Optional<ItemStackTemplate> outputItem, Optional<TagKey<Item>> outputTag, int outputCount,
            Optional<ItemStackTemplate> secondaryOutput, Optional<TagKey<Item>> secondaryTag,
            int secondaryOutputCount, float secondaryChance,
            MoltaFluidStack outputFluid, List<String> preferredNamespaces, int ticks) {
    }

    public static final class Serializer {
        private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_STACK_STREAM =
                ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

        private static final MapCodec<InputSpec> INPUT_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(InputSpec::input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(InputSpec::inputCount),
                Ingredient.CODEC.optionalFieldOf("secondary_input").forGetter(InputSpec::secondaryInput),
                Codec.INT.optionalFieldOf("secondary_input_count", 0).forGetter(InputSpec::secondaryInputCount),
                TagKey.codec(Registries.FLUID).optionalFieldOf("input_fluid_tag").forGetter(InputSpec::inputFluidTag),
                Codec.INT.optionalFieldOf("input_fluid_mb", 0).forGetter(InputSpec::inputFluidMb),
                Codec.FLOAT.optionalFieldOf("min_bar", 3.0F).forGetter(InputSpec::minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(InputSpec::maxBar),
                Codec.INT.optionalFieldOf("blowdown_mb", 400).forGetter(InputSpec::blowdownMb)
        ).apply(instance, InputSpec::new));

        private static final MapCodec<OutputSpec> OUTPUT_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ItemStackTemplate.CODEC.optionalFieldOf("output_item").forGetter(OutputSpec::outputItem),
                TagKey.codec(Registries.ITEM).optionalFieldOf("output_tag").forGetter(OutputSpec::outputTag),
                Codec.INT.optionalFieldOf("output_count", 1).forGetter(OutputSpec::outputCount),
                ItemStackTemplate.CODEC.optionalFieldOf("secondary_output").forGetter(OutputSpec::secondaryOutput),
                TagKey.codec(Registries.ITEM).optionalFieldOf("secondary_tag").forGetter(OutputSpec::secondaryTag),
                Codec.INT.optionalFieldOf("secondary_count", 1).forGetter(OutputSpec::secondaryOutputCount),
                Codec.FLOAT.optionalFieldOf("secondary_chance", 0.0F).forGetter(OutputSpec::secondaryChance),
                MoltaFluidStack.OPTIONAL_CODEC.optionalFieldOf("output_fluid", MoltaFluidStack.EMPTY)
                        .forGetter(OutputSpec::outputFluid),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(OutputSpec::preferredNamespaces),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(OutputSpec::ticks)
        ).apply(instance, OutputSpec::new));

        // Split across two flat MapCodecs so all 19 JSON fields remain top-level while staying under DFU's 16-field limit.
        public static final MapCodec<DigestingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                INPUT_CODEC.forGetter(DigestingRecipe::inputSpec),
                OUTPUT_CODEC.forGetter(DigestingRecipe::outputSpec)
        ).apply(instance, DigestingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, DigestingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputCount);
                    Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.encode(buf, r.secondaryInput);
                    ByteBufCodecs.VAR_INT.encode(buf, r.secondaryInputCount);
                    ByteBufCodecs.optional(fluidTagStream()).encode(buf, r.inputFluidTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputFluidMb);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                    ByteBufCodecs.VAR_INT.encode(buf, r.blowdownMb);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.outputItem));
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.outputTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.outputCount);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.secondaryOutput));
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.secondaryTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.secondaryOutputCount);
                    ByteBufCodecs.FLOAT.encode(buf, r.secondaryChance);
                    MoltaFluidStack.OPTIONAL_STREAM_CODEC.encode(buf, r.outputFluid);
                    stringListStream().encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                },
                buf -> new DigestingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(fluidTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        MoltaFluidStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf)));

        public static RecipeSerializer<DigestingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
