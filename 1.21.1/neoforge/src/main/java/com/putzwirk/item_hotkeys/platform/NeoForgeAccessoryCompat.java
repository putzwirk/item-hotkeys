package com.putzwirk.item_hotkeys.platform;

import com.putzwirk.item_hotkeys.CuriosCompat;
import com.putzwirk.item_hotkeys.platform.services.IAccessoryCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class NeoForgeAccessoryCompat implements IAccessoryCompat {

    @Override
    public boolean isAvailable() {
        return CuriosCompat.isAvailable();
    }

    @Override
    public boolean isBusy() {
        return CuriosCompat.isBusy();
    }

    @Override
    public void beginTick() {
        CuriosCompat.beginTick();
    }

    @Override
    public void tick(Minecraft mc, LocalPlayer player) {
        CuriosCompat.tick(mc, player);
    }

    @Override
    public void reset() {
        CuriosCompat.reset();
    }

    @Override
    public boolean isAccessory(ItemStack stack) {
        return CuriosCompat.isCurio(stack);
    }

    @Override
    public AccessorySlot findTargetSlot(LivingEntity player, ItemStack stack) {
        CuriosCompat.CurioSlotRef ref = CuriosCompat.findTargetSlot(player, stack);
        return ref == null ? null : new AccessorySlot(ref.id(), ref.index(), ref.stack());
    }

    @Override
    public ItemStack getEquipped(LivingEntity player, String id, int index) {
        return CuriosCompat.getEquipped(player, id, index);
    }

    @Override
    public void markClaimed(String id, int index) {
        CuriosCompat.markClaimed(id, index);
    }

    @Override
    public boolean queueSwap(Minecraft mc, LocalPlayer player, int inventoryIndex, boolean progressive, String id, int index) {
        return CuriosCompat.queueSwap(mc, player, inventoryIndex, progressive, id, index);
    }

    @Override
    public boolean shouldHideScreen(Screen screen) {
        return CuriosCompat.shouldHideScreen(screen);
    }
}
