package com.putzwirk.item_hotkeys.platform;

import com.putzwirk.item_hotkeys.platform.services.IAccessoryCompat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class FabricAccessoryCompat implements IAccessoryCompat {

    private static final boolean TRINKETS = FabricLoader.getInstance().isModLoaded("trinkets");

    @Override
    public boolean isAvailable() {
        return TRINKETS;
    }

    @Override
    public boolean isBusy() {
        return false;
    }

    @Override
    public void beginTick() {
        if (TRINKETS) {
            TrinketsAccessories.beginTick();
        }
    }

    @Override
    public void tick(Minecraft mc, LocalPlayer player) {
    }

    @Override
    public void reset() {
        if (TRINKETS) {
            TrinketsAccessories.reset();
        }
    }

    @Override
    public boolean isAccessory(ItemStack stack) {
        return TRINKETS && TrinketsAccessories.isAccessory(stack);
    }

    @Override
    public AccessorySlot findTargetSlot(LivingEntity player, ItemStack stack) {
        return TRINKETS ? TrinketsAccessories.findTargetSlot(player, stack) : null;
    }

    @Override
    public ItemStack getEquipped(LivingEntity player, String id, int index) {
        return TRINKETS ? TrinketsAccessories.getEquipped(player, id, index) : ItemStack.EMPTY;
    }

    @Override
    public void markClaimed(String id, int index) {
        if (TRINKETS) {
            TrinketsAccessories.markClaimed(id, index);
        }
    }

    @Override
    public boolean queueSwap(Minecraft mc, LocalPlayer player, int inventoryIndex, boolean progressive, String id, int index) {
        return TRINKETS && TrinketsAccessories.queueSwap(mc, player, inventoryIndex, progressive, id, index);
    }

    @Override
    public boolean shouldHideScreen(Screen screen) {
        return false;
    }
}
