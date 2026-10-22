/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.client.AnywherePanel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The vanilla screens that draw their background centred by the screen's width, (width −
 * imageWidth) / 2, rather than at their left edge (D-0038): while the worn bag's panel moves the
 * screen right, they read the width that much wider, so the texture lies under the slots. Their
 * layout (init) is not touched: what it places is moved with the screen. */
@Mixin({ BeaconScreen.class, BrewingStandScreen.class, ContainerScreen.class, CrafterScreen.class, DispenserScreen.class,
        EnchantmentScreen.class, GrindstoneScreen.class, HopperScreen.class, HorseInventoryScreen.class, MerchantScreen.class,
        ShulkerBoxScreen.class })
abstract class CenteredScreensMixin {
    @ModifyExpressionValue(method = "renderBg", at = @At(value = "FIELD", target = "width:I", opcode = Opcodes.GETFIELD))
    private int backpacksplus$widened(int width) { return AnywherePanel.widened(this, width); }
}
