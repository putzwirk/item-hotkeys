package com.putzwirk.item_hotkeys.mixin;

import com.putzwirk.item_hotkeys.HotkeyActions;
import com.putzwirk.item_hotkeys.HotkeyConfig;
import com.putzwirk.item_hotkeys.KeyLabels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Shadow
    protected Slot hoveredSlot;

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void itemhotkeys$bindHoveredItem(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (!Screen.hasControlDown() || !KeyLabels.isBindable(keyCode)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int bindingCode = KeyLabels.bindingCode(mc, keyCode);
        if (HotkeyActions.toggleBinding(mc, this.hoveredSlot, bindingCode)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V",
                    shift = At.Shift.AFTER
            )
    )
    private void itemhotkeys$renderHotkeyLabels(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        HotkeyConfig config = HotkeyConfig.get();
        Font font = mc.font;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.hasItem() || !slot.isActive()) {
                continue;
            }
            Integer key = config.keyFor(slot.getItem());
            if (key == null) {
                continue;
            }
            String label = KeyLabels.label(key);
            float scale = Math.min(0.65F, 12.0F / Math.max(1, font.width(label)));
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(slot.x + 1.0F, slot.y + 1.0F, 300.0F);
            guiGraphics.pose().scale(scale, scale, 1.0F);
            guiGraphics.drawString(font, label, 0, 0, 0xFFFFD800, true);
            guiGraphics.pose().popPose();
        }
    }
}
