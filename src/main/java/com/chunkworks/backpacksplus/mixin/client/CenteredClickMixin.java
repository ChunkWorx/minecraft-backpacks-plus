/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.client.AnywherePanel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As {@link CenteredScreensMixin}, for the two centred screens that find what a click hit by the
 * width: the enchanting table's three rows, the trading screen's scroll bar (D-0038). */
@Mixin({ EnchantmentScreen.class, MerchantScreen.class })
abstract class CenteredClickMixin {
    @ModifyExpressionValue(method = "mouseClicked", at = @At(value = "FIELD", target = "width:I", opcode = Opcodes.GETFIELD))
    private int backpacksplus$widened(int width) { return AnywherePanel.widened(this, width); }
}
