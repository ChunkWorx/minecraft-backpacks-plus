/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.client.AnywherePanel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where a container screen's own layout ends, so the worn bag's panel (D-0038) is laid out after
 * all of it, the screen's last widget placed and its left edge settled, and before another mod's
 * listener adds anything of its own; and the start of each frame, where a layout gone stale is
 * redone before anything is drawn. */
@Mixin(Screen.class)
abstract class ScreenMixin {
    @Inject(method = { "init(Lnet/minecraft/client/Minecraft;II)V", "rebuildWidgets" },
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER))
    private void backpacksplus$afterLayout(CallbackInfo ci) {
        if ((Object) this instanceof AnywherePanel panel) panel.backpacksplus$afterInit();
    }
    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void backpacksplus$beforeFrame(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if ((Object) this instanceof AnywherePanel panel) panel.backpacksplus$relayoutIfStale();
    }
}
