package com.putzwirk.item_hotkeys.platform.services;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public interface IAccessoryCompat {

    boolean isAvailable();

    boolean isBusy();

    void beginTick();

    void tick(Minecraft mc, LocalPlayer player);

    void reset();

    boolean isAccessory(ItemStack stack);

    AccessorySlot findTargetSlot(LivingEntity player, ItemStack stack);

    ItemStack getEquipped(LivingEntity player, String id, int index);

    void markClaimed(String id, int index);

    boolean queueSwap(Minecraft mc, LocalPlayer player, int inventoryIndex, boolean progressive, String id, int index);

    boolean shouldHideScreen(Screen screen);

    record AccessorySlot(String id, int index, ItemStack stack) {
    }
}
