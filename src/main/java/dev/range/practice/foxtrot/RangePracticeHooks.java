package dev.range.practice.foxtrot;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import java.awt.Point;
import java.util.function.BiPredicate;

public final class RangePracticeHooks {
    public static java.util.function.UnaryOperator<String> displayText = text -> text;
    public static BiPredicate<GuiContainer, Point> inventoryClickAllowed = (gui, point) -> true;
    public static BiPredicate<String, Boolean> featureEnabled = (module, original) -> original;

    public static java.util.function.BooleanSupplier inPit = () -> false;
    public static java.util.function.Predicate<EntityPlayer> realPlayer = player -> true;
    public static java.util.function.IntPredicate hotbarLocked = slot -> false;
    public static java.util.function.Predicate<Entity> wTapTargetAllowed = entity -> true;
    public static java.util.function.Predicate<net.minecraft.item.ItemStack> venomPants = stack -> false;
    public static java.util.function.Predicate<net.minecraft.item.ItemStack> darkPants = stack -> false;
    public static java.util.function.Predicate<EntityPlayer> nonHighlightAllowed = player -> true;

    public static java.util.function.Function<EntityPlayer, String> realName = player -> "";
    public static java.util.function.Function<EntityPlayer, String> playerStatus = player -> "";
    public static java.util.function.Supplier<java.util.Map<String, Long>> pitEvents = java.util.Collections::emptyMap;
    public static java.util.function.Supplier<String> activeEvent = () -> "";

    public static java.util.function.LongSupplier venomRemaining = () -> 0;

    private RangePracticeHooks() {
    }
}
