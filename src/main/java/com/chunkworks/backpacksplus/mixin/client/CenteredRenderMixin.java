/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.client.AnywherePanel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As {@link CenteredScreensMixin}, for the trading screen, which also draws its list of trades, their
 * costs and its scroll bar from the width (D-0038). */
@Mixin(MerchantScreen.class)
abstract class CenteredRenderMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "FIELD", target = "width:I", opcode = Opcodes.GETFIELD))
    private int backpacksplus$widened(int width) { return AnywherePanel.widened(this, width); }
}
