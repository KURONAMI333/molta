package com.kuronami.molta.registry.bridge;

import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaSimpleFluidContent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Unified static access layer for Molta's 7 item data components.
 *
 * <p>On 1.21.1+ this reads/writes {@link MoltaComponents} DataComponentTypes.
 * On 1.20.1 only this class changes to read/write {@code CompoundTag} NBT so
 * all call sites remain version-independent.</p>
 */
public final class MoltaItemData {

    private MoltaItemData() {
    }

    // ---- TANK_FLUID ----

    @Nullable
    public static MoltaSimpleFluidContent getTankFluidContent(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.get(MoltaComponents.TANK_FLUID.get());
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
            stack.remove(MoltaComponents.TANK_FLUID.get());
        } else {
            stack.set(MoltaComponents.TANK_FLUID.get(), MoltaSimpleFluidContent.copyOf(fluid));
        }
    }

    public static void setTankFluidContent(ItemStack stack, @Nullable MoltaSimpleFluidContent content) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (content == null || content.isEmpty()) {
            stack.remove(MoltaComponents.TANK_FLUID.get());
        } else {
            stack.set(MoltaComponents.TANK_FLUID.get(), content);
        }
    }

    // ---- STEAM_MB ----

    public static int getSteamMb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        Integer value = stack.get(MoltaComponents.STEAM_MB.get());
        return value == null ? 0 : value;
    }

    public static void setSteamMb(ItemStack stack, int steamMb) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.set(MoltaComponents.STEAM_MB.get(), steamMb);
    }

    // ---- BUGGY_SUPERCHARGED ----

    public static boolean isBuggySupercharged(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return Boolean.TRUE.equals(stack.get(MoltaComponents.BUGGY_SUPERCHARGED.get()));
    }

    public static void setBuggySupercharged(ItemStack stack, boolean supercharged) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.set(MoltaComponents.BUGGY_SUPERCHARGED.get(), supercharged);
    }

    // ---- GOGGLES_NIGHT_VISION ----

    /** Night vision defaults to enabled unless explicitly toggled off. */
    public static boolean isGogglesNightVisionEnabled(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return !Boolean.FALSE.equals(stack.get(MoltaComponents.GOGGLES_NIGHT_VISION.get()));
    }

    public static void setGogglesNightVisionEnabled(ItemStack stack, boolean enabled) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.set(MoltaComponents.GOGGLES_NIGHT_VISION.get(), enabled);
    }

    // ---- RELAY_STORED ----

    @Nullable
    public static String getRelayStored(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.get(MoltaComponents.RELAY_STORED.get());
    }

    public static void setRelayStored(ItemStack stack, @Nullable String link) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (link == null) {
            stack.remove(MoltaComponents.RELAY_STORED.get());
        } else {
            stack.set(MoltaComponents.RELAY_STORED.get(), link);
        }
    }

    public static void clearRelayStored(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        stack.remove(MoltaComponents.RELAY_STORED.get());
    }

    // ---- NOZZLE_FLUID ----

    public static MoltaFluidStack getNozzleFluid(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        MoltaSimpleFluidContent content = stack.get(MoltaComponents.NOZZLE_FLUID.get());
        return content == null || content.isEmpty() ? MoltaFluidStack.EMPTY : content.copy();
    }

    public static void setNozzleFluid(ItemStack stack, @Nullable MoltaFluidStack fluid) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (fluid == null || fluid.isEmpty()) {
            stack.remove(MoltaComponents.NOZZLE_FLUID.get());
        } else {
            stack.set(MoltaComponents.NOZZLE_FLUID.get(), MoltaSimpleFluidContent.copyOf(fluid));
        }
    }

    // ---- FORGE_TEMPERED ----

    public static boolean isForgeTempered(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return Boolean.TRUE.equals(stack.get(MoltaComponents.FORGE_TEMPERED.get()));
    }

    public static void setForgeTempered(ItemStack stack, boolean tempered) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (tempered) {
            stack.set(MoltaComponents.FORGE_TEMPERED.get(), Boolean.TRUE);
        } else {
            stack.remove(MoltaComponents.FORGE_TEMPERED.get());
        }
    }
}
