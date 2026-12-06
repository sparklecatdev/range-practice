package dev.range.practice.foxtrot.Misc;

import net.minecraft.item.ItemStack;

/** Foxtrot's item checks. Range Practice owns the inventory input and restoration sequence. */
public final class AutoPantSwap {
    private AutoPantSwap() {}

    public static boolean isEscapePod(ItemStack item) {
        return item != null && item.hasTagCompound() && item.getTagCompound().toString().contains("escape_pod");
    }
}
