package com.kuronami.molta.registry.bridge;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Single source of truth for one Molta fluid definition (shared across loaders
 * for registration, physical properties and client rendering).
 */
public record MoltaFluidDef(
        String id,
        int density,
        int temperature,
        int viscosity,
        int lightLevel,
        int tintArgb,
        ResourceLocation stillTex,
        ResourceLocation flowTex,
        Category category,
        MoltaReg<FlowingFluid> source,
        MoltaReg<FlowingFluid> flowing,
        @Nullable Supplier<LiquidBlock> blockSupplier,
        @Nullable Supplier<? extends Item> bucketSupplier) {

    public enum Category {
        STEAM,
        DISTILLED,
        MOLTEN
    }

    public MoltaFluidDef {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(stillTex, "stillTex");
        Objects.requireNonNull(flowTex, "flowTex");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(flowing, "flowing");
    }

    public String flowingId() {
        return id + "_flowing";
    }

    public String descriptionId(String modId) {
        return "fluid." + modId + "." + id;
    }

    public boolean isPlaceable() {
        return blockSupplier != null;
    }

    public boolean hasBucketSounds() {
        return category != Category.STEAM;
    }

    public boolean isLighterThanAir() {
        return density < 0;
    }
}
