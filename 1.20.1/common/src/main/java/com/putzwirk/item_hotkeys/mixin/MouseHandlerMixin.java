package com.putzwirk.item_hotkeys.mixin;

import com.putzwirk.item_hotkeys.HotkeyActions;
import com.putzwirk.item_hotkeys.HotkeyController;
import com.putzwirk.item_hotkeys.KeyLabels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MouseHandler.class, priority = 3000)
public class MouseHandlerMixin {

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void itemhotkeys$handleMouse(long windowPointer, int button, int action, int modifiers, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (HotkeyController.shouldCaptureMouseEvent(mc, button, action)) {
            ci.cancel();
            return;
        }
        if (action != GLFW.GLFW_PRESS || !Screen.hasControlDown()) {
            return;
        }
        if (mc.player == null || !(mc.screen instanceof AbstractContainerScreen<?> container)) {
            return;
        }
        Slot slot = ((AbstractContainerScreenAccessor) (Object) container).itemhotkeys$hoveredSlot();
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (HotkeyActions.clearBinding(mc, slot)) {
                ci.cancel();
            }
        } else if (KeyLabels.isBindableMouseButton(button)) {
            int bindingCode = KeyLabels.bindingCode(mc, KeyLabels.mouseCode(button));
            if (HotkeyActions.toggleBinding(mc, slot, bindingCode)) {
                ci.cancel();
            }
        }
    }
}
