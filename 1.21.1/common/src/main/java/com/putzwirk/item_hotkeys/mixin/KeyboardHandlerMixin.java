package com.putzwirk.item_hotkeys.mixin;

import com.putzwirk.item_hotkeys.HotkeyController;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void itemhotkeys$captureBoundKey(long windowPointer, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (HotkeyController.shouldCaptureKeyEvent(Minecraft.getInstance(), key, action)) {
            ci.cancel();
        }
    }
}
