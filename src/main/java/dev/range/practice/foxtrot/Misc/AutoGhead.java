package dev.range.practice.foxtrot.Misc;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;


public final class AutoGhead {
    private AutoGhead() {}

    public static boolean isGhead(ItemStack item) {
        if (item == null || !item.hasTagCompound()) return false;
        NBTTagCompound tag = item.getTagCompound();
        if (tag.hasKey("display")) {
            NBTTagCompound display = tag.getCompoundTag("display");
            if (display.hasKey("Name")) {
                String cleanName = EnumChatFormatting.getTextWithoutFormattingCodes(display.getString("Name"));
                return cleanName.contains("Golden Head");
            }
        }
        return false;
    }

    public static boolean isEgg(ItemStack item) {
        if (item == null || !item.hasTagCompound()) return false;
        NBTTagCompound tag = item.getTagCompound();
        if (tag.hasKey("display")) {
            NBTTagCompound display = tag.getCompoundTag("display");
            if (display.hasKey("Name")) {
                String cleanName = EnumChatFormatting.getTextWithoutFormattingCodes(display.getString("Name"));
                return cleanName.contains("First-Aid Egg");
            }
        }
        return false;
    }


}
