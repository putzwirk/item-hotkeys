package com.putzwirk.item_hotkeys.mixin;

import com.putzwirk.item_hotkeys.HotkeyController;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {

    @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
    private void itemhotkeys$keepHotkeyUse(Player player, CallbackInfo ci) {
        if (HotkeyController.shouldKeepHotkeyUse(player)) {
            ci.cancel();
        }
    }
}
