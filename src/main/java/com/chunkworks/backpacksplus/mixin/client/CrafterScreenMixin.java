/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.client.AnywherePanel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As {@link CenteredScreensMixin}, for the crafter's redstone lamp, placed from the screen's middle (D-0038). */
@Mixin(CrafterScreen.class)
abstract class CrafterScreenMixin {
    @ModifyExpressionValue(method = "renderRedstone", at = @At(value = "FIELD", target = "width:I", opcode = Opcodes.GETFIELD))
    private int backpacksplus$widened(int width) { return AnywherePanel.widened(this, width); }
}
