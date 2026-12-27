package com.putzwirk.item_hotkeys.mixin;

import com.putzwirk.item_hotkeys.AccessoryCompat;
import com.putzwirk.item_hotkeys.HotkeyController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, priority = 2000)
public class MinecraftMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void itemhotkeys$onTick(CallbackInfo ci) {
        HotkeyController.onClientTick((Minecraft) (Object) this);
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void itemhotkeys$hideCurioScreen(Screen screen, CallbackInfo ci) {
        if (AccessoryCompat.shouldHideScreen(screen)) {
            ci.cancel();
        }
    }
}
