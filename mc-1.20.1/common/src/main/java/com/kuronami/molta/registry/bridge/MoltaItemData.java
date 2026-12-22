package com.kuronami.molta.registry.bridge;

import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Unified static access layer for Molta's 7 item data keys on 1.20.1. Values
 * are stored in {@link ItemStack#getTag()} / {@link ItemStack#getOrCreateTag()}
 * so all call sites stay independent of the storage format.
 */
public final class MoltaItemData {

    private MoltaItemData() {
    }

    private static void removeKey(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(key);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
    }

    // ---- TANK_FLUID ----

    @Nullable
    public static MoltaSimpleFluidContent getTankFluidContent(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(MoltaComponents.TANK_FLUID, Tag.TAG_COMPOUND)) {
            return null;
        }
        MoltaSimpleFluidContent content = MoltaSimpleFluidContent.load(tag.getCompound(MoltaComponents.TANK_FLUID));
        return content.isEmpty() ? null : content;
    }

    public static MoltaFluidStack getTankFluid(ItemStack stack) {
        MoltaSimpleFluidContent content = getTankFluidContent(stack);
        return content == null || content.isEmpty() ? MoltaFluidStack.EMPTY : content.copy();
    }

    public static void setTankFluid(ItemStack stack, @Nullable MoltaFluidStack fluid) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (fluid == null || fluid.isEmpty()) {
            removeKey(stack, MoltaComponents.TANK_FLUID);
        } else {
            stack.getOrCreateTag().put(MoltaComponents.TANK_FLUID, fluid.save());
        }
    }

    public static void setTankFluidContent(ItemStack stack, @Nullable MoltaSimpleFluidContent content) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (content == null || content.isEmpty()) {
            removeKey(stack, MoltaComponents.TANK_FLUID);
        } else {
            stack.getOrCreateTag().put(MoltaComponents.TANK_FLUID, content.save());
        }
    }

    // ---- STEAM_MB ----

    public static int getSteamMb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(MoltaComponents.STEAM_MB, Tag.TAG_INT)
                ? tag.getInt(MoltaComponents.STEAM_MB) : 0;
    }

    public static void setSteamMb(ItemStack stack, int steamMb) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.getOrCreateTag().putInt(MoltaComponents.STEAM_MB, steamMb);
    }

    // ---- BUGGY_SUPERCHARGED ----

    public static boolean isBuggySupercharged(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(MoltaComponents.BUGGY_SUPERCHARGED);
    }

    public static void setBuggySupercharged(ItemStack stack, boolean supercharged) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.getOrCreateTag().putBoolean(MoltaComponents.BUGGY_SUPERCHARGED, supercharged);
    }

    // ---- GOGGLES_NIGHT_VISION ----

    /** Night vision defaults to enabled unless explicitly toggled off. */
    public static boolean isGogglesNightVisionEnabled(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains(MoltaComponents.GOGGLES_NIGHT_VISION) || tag.getBoolean(MoltaComponents.GOGGLES_NIGHT_VISION);
    }

    public static void setGogglesNightVisionEnabled(ItemStack stack, boolean enabled) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.getOrCreateTag().putBoolean(MoltaComponents.GOGGLES_NIGHT_VISION, enabled);
    }

    // ---- RELAY_STORED ----

    @Nullable
    public static String getRelayStored(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(MoltaComponents.RELAY_STORED, Tag.TAG_STRING)) {
            return null;
        }
        return tag.getString(MoltaComponents.RELAY_STORED);
    }

    public static void setRelayStored(ItemStack stack, @Nullable String link) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (link == null) {
            removeKey(stack, MoltaComponents.RELAY_STORED);
        } else {
            stack.getOrCreateTag().putString(MoltaComponents.RELAY_STORED, link);
        }
    }

    public static void clearRelayStored(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        removeKey(stack, MoltaComponents.RELAY_STORED);
    }

    // ---- NOZZLE_FLUID ----

    public static MoltaFluidStack getNozzleFluid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(MoltaComponents.NOZZLE_FLUID, Tag.TAG_COMPOUND)) {
            return MoltaFluidStack.EMPTY;
        }
        MoltaSimpleFluidContent content = MoltaSimpleFluidContent.load(tag.getCompound(MoltaComponents.NOZZLE_FLUID));
        return content.isEmpty() ? MoltaFluidStack.EMPTY : content.copy();
    }

    public static void setNozzleFluid(ItemStack stack, @Nullable MoltaFluidStack fluid) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (fluid == null || fluid.isEmpty()) {
            removeKey(stack, MoltaComponents.NOZZLE_FLUID);
        } else {
            stack.getOrCreateTag().put(MoltaComponents.NOZZLE_FLUID, fluid.save());
        }
    }

    // ---- FORGE_TEMPERED ----

    public static boolean isForgeTempered(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(MoltaComponents.FORGE_TEMPERED);
    }

    public static void setForgeTempered(ItemStack stack, boolean tempered) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (tempered) {
            stack.getOrCreateTag().putBoolean(MoltaComponents.FORGE_TEMPERED, true);
        } else {
            removeKey(stack, MoltaComponents.FORGE_TEMPERED);
        }
    }

    // ---- Vanilla/Forge tag helpers ----

    /** Returns the {@code BlockEntityTag} payload stored on a block item, or null. */
    @Nullable
    public static CompoundTag getBlockEntityData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.getTagElement(MoltaComponents.BLOCK_ENTITY_DATA);
    }

    /** Stores or clears the {@code BlockEntityTag} payload on a block item. */
    public static void setBlockEntityData(ItemStack stack, @Nullable CompoundTag data) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (data == null || data.isEmpty()) {
            removeKey(stack, MoltaComponents.BLOCK_ENTITY_DATA);
        } else {
            stack.getOrCreateTag().put(MoltaComponents.BLOCK_ENTITY_DATA, data.copy());
        }
    }

    /** Returns the custom payload stored on an item, or null when absent. */
    @Nullable
    public static CompoundTag getCustomData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.getTagElement(MoltaComponents.CUSTOM_DATA);
    }

    /** Stores or clears the custom payload on an item. */
    public static void setCustomData(ItemStack stack, @Nullable CompoundTag data) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (data == null || data.isEmpty()) {
            removeKey(stack, MoltaComponents.CUSTOM_DATA);
        } else {
            stack.getOrCreateTag().put(MoltaComponents.CUSTOM_DATA, data.copy());
        }
    }
}
