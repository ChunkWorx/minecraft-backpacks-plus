/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.client.AnywherePanel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** As {@link CenteredScreensMixin}, for the pack's other mods' screens that draw their background
 * centred by the screen's width (D-0038), found by reading every jar in the pack for a container
 * screen whose renderBg reads the width: Guard Villagers' guard inventory and Shippy Ships' three
 * ship containers. Named by class, so a pack without those mods loads none of this. */
@Pseudo
@Mixin(targets = { "tallestegg.guardvillagers.client.gui.GuardInventoryScreen", "com.shippyships.client.ShipContainerScreen",
        "com.shippyships.client.ShipLargeContainerScreen", "com.shippyships.client.ShipDoubleLargeContainerScreen" })
abstract class CenteredModScreensMixin {
    @ModifyExpressionValue(method = "renderBg", require = 0,
            at = @At(value = "FIELD", target = "width:I", opcode = Opcodes.GETFIELD))
    private int backpacksplus$widened(int width) { return AnywherePanel.widened(this, width); }
}
