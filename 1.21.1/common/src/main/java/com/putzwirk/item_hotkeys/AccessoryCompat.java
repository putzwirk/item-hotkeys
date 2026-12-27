package com.putzwirk.item_hotkeys;

import com.putzwirk.item_hotkeys.platform.Services;
import com.putzwirk.item_hotkeys.platform.services.IAccessoryCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class AccessoryCompat {

    private static final IAccessoryCompat IMPL = Services.load(IAccessoryCompat.class);

    private AccessoryCompat() {
    }

    public static boolean isAvailable() {
        return IMPL.isAvailable();
    }

    public static boolean isBusy() {
        return IMPL.isBusy();
    }

    public static void beginTick() {
        IMPL.beginTick();
    }

    public static void tick(Minecraft mc, LocalPlayer player) {
        IMPL.tick(mc, player);
    }

    public static void reset() {
        IMPL.reset();
    }

    public static boolean isAccessory(ItemStack stack) {
        return IMPL.isAccessory(stack);
    }

    public static IAccessoryCompat.AccessorySlot findTargetSlot(LivingEntity player, ItemStack stack) {
        return IMPL.findTargetSlot(player, stack);
    }

    public static ItemStack getEquipped(LivingEntity player, String id, int index) {
        return IMPL.getEquipped(player, id, index);
    }

    public static void markClaimed(String id, int index) {
        IMPL.markClaimed(id, index);
    }

    public static boolean queueSwap(Minecraft mc, LocalPlayer player, int inventoryIndex, boolean progressive, String id, int index) {
        return IMPL.queueSwap(mc, player, inventoryIndex, progressive, id, index);
    }

    public static boolean shouldHideScreen(Screen screen) {
        return IMPL.shouldHideScreen(screen);
    }
}
