/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin;

import com.chunkworks.backpacksplus.WornBagSlots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every menu the server opens for a player, by any path (a block's, an entity's, a horse's, an
 * item's), passes here once it is built and before its contents are first sent: one that shows the
 * player's whole inventory gets the worn bag's cells (D-0038). */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = "initMenu", at = @At("HEAD"))
    private void backpacksplus$bagCells(AbstractContainerMenu menu, CallbackInfo ci) {
        if (WornBagSlots.eligible(menu)) WornBagSlots.carryAnywhere(menu);
    }
}
