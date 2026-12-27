package com.putzwirk.item_hotkeys;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class HotkeyActions {

    private HotkeyActions() {
    }

    public static boolean toggleBinding(Minecraft mc, Slot slot, int code) {
        if (slot == null || !slot.hasItem() || mc.player == null) {
            return false;
        }
        ItemStack stack = slot.getItem();
        String bindingKey = ItemKeys.keyFor(stack);
        HotkeyConfig.ToggleResult result = HotkeyConfig.get().toggle(bindingKey, code);
        String label = KeyLabels.label(code);
        Component message;
        if (!result.bound()) {
            message = Component.translatable("item_hotkeys.unbound", stack.getHoverName(), label);
        } else if (result.replaced() != null) {
            var replacedItem = ItemKeys.itemFor(result.replaced());
            Component oldName = replacedItem == null
                    ? Component.literal(ItemKeys.itemId(result.replaced()).toString())
                    : new ItemStack(replacedItem).getHoverName();
            message = Component.translatable("item_hotkeys.rebound", stack.getHoverName(), label, oldName);
        } else {
            message = Component.translatable("item_hotkeys.bound", stack.getHoverName(), label);
        }
        mc.player.displayClientMessage(message.copy().withStyle(ChatFormatting.GOLD), true);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        return true;
    }

    public static boolean clearBinding(Minecraft mc, Slot slot) {
        if (slot == null || !slot.hasItem() || mc.player == null) {
            return false;
        }
        ItemStack stack = slot.getItem();
        if (!HotkeyConfig.get().unbind(ItemKeys.keyFor(stack))) {
            return false;
        }
        mc.player.displayClientMessage(
                Component.translatable("item_hotkeys.unbound_item", stack.getHoverName()).withStyle(ChatFormatting.GOLD),
                true
        );
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.8F));
        return true;
    }
}
