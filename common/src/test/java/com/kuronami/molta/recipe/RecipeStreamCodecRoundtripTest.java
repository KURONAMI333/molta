package com.kuronami.molta.recipe;

import com.kuronami.molta.transfer.MoltaFluidStack;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real encode -> decode roundtrip tests for custom recipe {@code StreamCodec}s.
 * Catches null-unsafe serialization (e.g. absent optional fluid tags) before
 * dedicated server or LAN recipe sync ever runs.
 */
class RecipeStreamCodecRoundtripTest {

    private static final TagKey<Fluid> TEST_FLUID_TAG =
            TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "plantoil"));
    private static final TagKey<net.minecraft.world.item.Item> TEST_ITEM_TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "silicon"));

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static RegistryFriendlyByteBuf newBuf() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(),
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    @Test
    void distillingRoundtripHandlesAbsentAndPresentFluidTag() {
        DistillingRecipe.Serializer ser = new DistillingRecipe.Serializer();

        // Absent input_fluid_tag (default for most distilling recipes)
        DistillingRecipe withoutTag = new DistillingRecipe(
                Ingredient.of(Items.COAL), 2,
                Ingredient.of(Items.WHEAT_SEEDS), 1,
                new MoltaFluidStack(Fluids.WATER, 250),
                new MoltaFluidStack(Fluids.LAVA, 100),
                new ItemStack(Items.IRON_INGOT, 1),
                120, Optional.empty(), 3.0F, 6.0F);
        RegistryFriendlyByteBuf buf1 = newBuf();
        ser.streamCodec().encode(buf1, withoutTag);
        DistillingRecipe dec1 = ser.streamCodec().decode(buf1);
        assertEquals(0, buf1.readableBytes(), "DistillingRecipe without tag must consume all bytes");
        assertTrue(dec1.getInputFluidTag().isEmpty());
        assertEquals(3.0F, dec1.minBar());
        assertEquals(6.0F, dec1.maxBar());
        assertEquals(120, dec1.getTicks());

        // Present input_fluid_tag
        DistillingRecipe withTag = new DistillingRecipe(
                Ingredient.of(Items.COAL), 1,
                Ingredient.EMPTY, 0,
                new MoltaFluidStack(Fluids.WATER, 500),
                MoltaFluidStack.EMPTY,
                ItemStack.EMPTY,
                100, Optional.of(TEST_FLUID_TAG), 5.0F, 6.0F);
        RegistryFriendlyByteBuf buf2 = newBuf();
        ser.streamCodec().encode(buf2, withTag);
        DistillingRecipe dec2 = ser.streamCodec().decode(buf2);
        assertEquals(0, buf2.readableBytes(), "DistillingRecipe with tag must consume all bytes");
        assertEquals(Optional.of(TEST_FLUID_TAG), dec2.getInputFluidTag());
        assertEquals(5.0F, dec2.minBar());
        assertEquals(6.0F, dec2.maxBar());
    }

    @Test
    void quenchingRoundtripHandlesAbsentAndPresentFluidTag() {
        QuenchingRecipe.Serializer ser = new QuenchingRecipe.Serializer();

        // Absent input_fluid_tag (all 5 quenching recipes)
        QuenchingRecipe withoutTag = new QuenchingRecipe(
                Ingredient.of(Items.OBSIDIAN), 2,
                new MoltaFluidStack(Fluids.WATER, 250),
                new ItemStack(Items.CRYING_OBSIDIAN, 1),
                80, Optional.empty(), 5.0F, 0.0F);
        RegistryFriendlyByteBuf buf1 = newBuf();
        ser.streamCodec().encode(buf1, withoutTag);
        QuenchingRecipe dec1 = ser.streamCodec().decode(buf1);
        assertEquals(0, buf1.readableBytes(), "QuenchingRecipe without tag must consume all bytes");
        assertTrue(dec1.getInputFluidTag().isEmpty());
        assertEquals(2, dec1.getInputCount());
        assertEquals(5.0F, dec1.minBar());
        assertEquals(0.0F, dec1.maxBar());

        // Present input_fluid_tag
        QuenchingRecipe withTag = new QuenchingRecipe(
                Ingredient.of(Items.IRON_INGOT), 1,
                new MoltaFluidStack(Fluids.WATER, 250),
                new ItemStack(Items.IRON_NUGGET, 1),
                60, Optional.of(TEST_FLUID_TAG), 3.0F, 6.0F);
        RegistryFriendlyByteBuf buf2 = newBuf();
        ser.streamCodec().encode(buf2, withTag);
        QuenchingRecipe dec2 = ser.streamCodec().decode(buf2);
        assertEquals(0, buf2.readableBytes(), "QuenchingRecipe with tag must consume all bytes");
        assertEquals(Optional.of(TEST_FLUID_TAG), dec2.getInputFluidTag());
    }

    @Test
    void digestingRoundtripHandlesOptionalFields() {
        DigestingRecipe.Serializer ser = new DigestingRecipe.Serializer();

        // Minimal recipe (no secondary input, no fluid tag, no item outputs)
        DigestingRecipe minimal = new DigestingRecipe(
                Ingredient.of(Items.WHEAT_SEEDS), 8,
                Optional.empty(), 0,
                Optional.empty(), 0,
                3.0F, 6.0F, 400,
                ItemStack.EMPTY, Optional.empty(), 1,
                ItemStack.EMPTY, Optional.empty(), 1, 0.0F,
                new MoltaFluidStack(Fluids.WATER, 250),
                List.of(), 100);
        RegistryFriendlyByteBuf buf1 = newBuf();
        ser.streamCodec().encode(buf1, minimal);
        DigestingRecipe dec1 = ser.streamCodec().decode(buf1);
        assertEquals(0, buf1.readableBytes(), "DigestingRecipe minimal must consume all bytes");
        assertTrue(dec1.getSecondaryInput().isEmpty());
        assertTrue(dec1.getInputFluidTag().isEmpty());
        assertEquals(3.0F, dec1.getMinBar());
        assertEquals(6.0F, dec1.getMaxBar());
        assertEquals(400, dec1.getBlowdownMb());

        // Full recipe (with secondary input, fluid tag, both item outputs)
        DigestingRecipe full = new DigestingRecipe(
                Ingredient.of(Items.GUNPOWDER), 2,
                Optional.of(Ingredient.of(Items.COAL)), 1,
                Optional.of(TEST_FLUID_TAG), 250,
                6.5F, 0.0F, 400,
                new ItemStack(Items.GUNPOWDER, 4), Optional.empty(), 1,
                new ItemStack(Items.BONE_MEAL, 1), Optional.empty(), 1, 0.25F,
                MoltaFluidStack.EMPTY,
                List.of("ae2"), 120);
        RegistryFriendlyByteBuf buf2 = newBuf();
        ser.streamCodec().encode(buf2, full);
        DigestingRecipe dec2 = ser.streamCodec().decode(buf2);
        assertEquals(0, buf2.readableBytes(), "DigestingRecipe full must consume all bytes");
        assertTrue(dec2.getSecondaryInput().isPresent());
        assertEquals(Optional.of(TEST_FLUID_TAG), dec2.getInputFluidTag());
        assertEquals(0.25F, dec2.getSecondaryChance());
        assertEquals(6.5F, dec2.getMinBar());
    }

    @Test
    void steamSmeltingCrushingRollingWashingRoundtrip() {
        // SteamSmelting with tag output + pressure
        SteamSmeltingRecipe.Serializer smeltSer = new SteamSmeltingRecipe.Serializer();
        SteamSmeltingRecipe smelt = new SteamSmeltingRecipe(
                Ingredient.of(Items.QUARTZ), 2,
                Ingredient.of(Items.COAL), 1,
                ItemStack.EMPTY, Optional.of(TEST_ITEM_TAG), 2,
                List.of("ae2", "refinedstorage"), 100,
                5.0F, 0.0F);
        RegistryFriendlyByteBuf bufSmelt = newBuf();
        smeltSer.streamCodec().encode(bufSmelt, smelt);
        SteamSmeltingRecipe decSmelt = smeltSer.streamCodec().decode(bufSmelt);
        assertEquals(0, bufSmelt.readableBytes());
        assertEquals(Optional.of(TEST_ITEM_TAG), decSmelt.getResultTag());
        assertEquals(2, decSmelt.getResultCount());
        assertEquals(List.of("ae2", "refinedstorage"), decSmelt.getPreferredNamespaces());
        assertEquals(5.0F, decSmelt.minBar());

        // Crushing
        CrushingRecipe.Serializer crushSer = new CrushingRecipe.Serializer();
        CrushingRecipe crush = new CrushingRecipe(
                Ingredient.of(Items.COBBLESTONE), new ItemStack(Items.GRAVEL),
                ItemStack.EMPTY, 0.0F, 60,
                Optional.empty(), 1, Optional.empty(), 1, List.of(), 3.0F, 6.0F);
        RegistryFriendlyByteBuf bufCrush = newBuf();
        crushSer.streamCodec().encode(bufCrush, crush);
        CrushingRecipe decCrush = crushSer.streamCodec().decode(bufCrush);
        assertEquals(0, bufCrush.readableBytes());
        assertEquals(3.0F, decCrush.minBar());
        assertEquals(6.0F, decCrush.maxBar());

        // Rolling
        RollingRecipe.Serializer rollSer = new RollingRecipe.Serializer();
        RollingRecipe roll = new RollingRecipe(
                Ingredient.of(Items.IRON_INGOT), 1, new ItemStack(Items.IRON_NUGGET),
                Optional.empty(), 1, 60, List.of(), 5.0F, 0.0F);
        RegistryFriendlyByteBuf bufRoll = newBuf();
        rollSer.streamCodec().encode(bufRoll, roll);
        RollingRecipe decRoll = rollSer.streamCodec().decode(bufRoll);
        assertEquals(0, bufRoll.readableBytes());
        assertEquals(5.0F, decRoll.minBar());

        // Washing
        WashingRecipe.Serializer washSer = new WashingRecipe.Serializer();
        WashingRecipe wash = new WashingRecipe(
                Ingredient.of(Items.NETHERRACK),
                ItemStack.EMPTY, Optional.of(TEST_ITEM_TAG), 1,
                ItemStack.EMPTY, Optional.empty(), 1, 0.0F,
                ItemStack.EMPTY, Optional.empty(), 1, 0.0F,
                250, 80, List.of("immersiveengineering"), 5.0F, 0.0F);
        RegistryFriendlyByteBuf bufWash = newBuf();
        washSer.streamCodec().encode(bufWash, wash);
        WashingRecipe decWash = washSer.streamCodec().decode(bufWash);
        assertEquals(0, bufWash.readableBytes());
        assertEquals(5.0F, decWash.minBar());
        assertEquals(0.0F, decWash.maxBar());
    }
}
