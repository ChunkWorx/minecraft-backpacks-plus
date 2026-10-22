/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin;

import com.chunkworks.backpacksplus.WornBag;
import com.chunkworks.backpacksplus.WornBagMenu;
import com.chunkworks.backpacksplus.WornBagSlots;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every menu can carry the worn bag's cells: the player's inventory menu, a chest's and the
 * crafting table's add them as they are built (D-0027, D-0030, D-0033), and any other menu that
 * shows the whole of the player's inventory gets them once it is complete (D-0038): on the server
 * as it is opened ({@link ServerPlayerMixin}), on the client as the server's first full contents
 * arrive here, exactly when those carry the forty more stacks the server's menu has, so the two
 * sides cannot disagree about the slots.
 * <p>On a D-0038 menu the menu's own shift-click rules stand; the bag is the inventory's overflow:
 * <ul><li>a range the menu sends a stack over that takes in the cells is the rest of the range
 * first, in the menu's order, then the bag, storage before mounts;</li>
 * <li>a stack shift-clicked out of the menu's own slots into a range that is wholly the player's
 * inventory goes into the bag with what the inventory cannot take (a furnace's output with the
 * inventory full), where vanilla would leave it;</li>
 * <li>a stack shift-clicked from a cell goes where the menu sends one from the player's
 * inventory: it stands in an inventory slot for the menu's own shift-click, the cells out of
 * reach, and what the menu leaves goes back into the cell (coal into a furnace's fuel slot,
 * ore into its input).</li></ul> */
@Mixin(AbstractContainerMenu.class)
abstract class AbstractContainerMenuMixin implements WornBagMenu {
    @Unique private WornBag backpacksplus$bag;
    @Unique private int backpacksplus$first = -1;
    @Unique private boolean backpacksplus$anywhere;
    /** The menu index a shift-click is moving from, −1 outside one. */
    @Unique private int backpacksplus$quickFrom = -1;
    /** While a cell's stack stands in for an inventory stack: the cells take nothing. */
    @Unique private boolean backpacksplus$cellsClosed;
    /** While this mixin moves over a part of a range itself. */
    @Unique private boolean backpacksplus$inner;
    @Override public WornBag backpacksplus$bag() { return backpacksplus$bag; }
    @Override public int backpacksplus$first() { return backpacksplus$bag == null ? -1 : backpacksplus$first; }
    @Override public boolean backpacksplus$anywhere() { return backpacksplus$bag != null && backpacksplus$anywhere; }
    @Override public void backpacksplus$carry(WornBag bag, int first, boolean anywhere) {
        backpacksplus$bag = bag; backpacksplus$first = first; backpacksplus$anywhere = anywhere;
    }

    /** On the client: the server's menu carries the cells when its contents are forty stacks more
     * than this one's slots; they are added before the stacks are set. */
    @Inject(method = "initializeContents", at = @At("HEAD"))
    private void backpacksplus$followTheServer(int stateId, List<ItemStack> items, ItemStack carried, CallbackInfo ci) {
        var menu = (AbstractContainerMenu) (Object) this;
        if (backpacksplus$bag == null && items.size() == menu.slots.size() + WornBag.SIZE) WornBagSlots.carryAnywhere(menu);
    }

    @Unique private boolean backpacksplus$isCell(int i) { return i >= backpacksplus$first && i < backpacksplus$first + WornBag.SIZE; }
    @Unique private boolean backpacksplus$isPlayers(int i) {
        return backpacksplus$isCell(i) || ((AbstractContainerMenu) (Object) this).slots.get(i).container instanceof Inventory;
    }
    /** effects: whether every slot of [start, end) is the player's inventory's, and there is one. */
    @Unique private boolean backpacksplus$whollyInventory(int start, int end) {
        var slots = ((AbstractContainerMenu) (Object) this).slots;
        if (start >= end || start < 0 || end > slots.size()) return false;
        for (int i = start; i < end; i++) if (backpacksplus$isCell(i) || !(slots.get(i).container instanceof Inventory)) return false;
        return true;
    }

    /** The bag as the inventory's overflow on a D-0038 menu (see the class comment). Ranges inside the
     * cells, ours among them, are left alone. */
    @Inject(method = "moveItemStackTo", at = @At("HEAD"), cancellable = true)
    private void backpacksplus$cellsLast(ItemStack stack, int start, int end, boolean reverse, CallbackInfoReturnable<Boolean> cir) {
        if (!backpacksplus$anywhere() || backpacksplus$inner) return;
        int lo = backpacksplus$first, hi = lo + WornBag.SIZE;
        boolean overlaps = end > lo && start < hi;
        if (overlaps && start >= lo && end <= hi) {
            if (backpacksplus$cellsClosed) cir.setReturnValue(false);
            return;
        }
        boolean overflow = overlaps || backpacksplus$quickFrom >= 0 && !backpacksplus$isPlayers(backpacksplus$quickFrom) && backpacksplus$whollyInventory(start, end);
        if (!overflow) return;
        var access = (AbstractContainerMenuAccessor) this;
        boolean moved = false;
        backpacksplus$inner = true;
        try {
            if (!overlaps) moved = access.backpacksplus$moveItemStackTo(stack, start, end, reverse);
            else if (reverse) {
                if (end > hi) moved |= access.backpacksplus$moveItemStackTo(stack, hi, end, true);
                if (!stack.isEmpty() && start < lo) moved |= access.backpacksplus$moveItemStackTo(stack, start, lo, true);
            } else {
                if (start < lo) moved |= access.backpacksplus$moveItemStackTo(stack, start, lo, false);
                if (!stack.isEmpty() && end > hi) moved |= access.backpacksplus$moveItemStackTo(stack, hi, end, false);
            }
            if (!stack.isEmpty() && !backpacksplus$cellsClosed) moved |= WornBagSlots.moveInto((AbstractContainerMenu) (Object) this, stack);
        } finally { backpacksplus$inner = false; }
        cir.setReturnValue(moved);
    }

    /** A shift-click on a D-0038 menu: the slot it moves from is remembered for the overflow rule,
     * and one on a cell is answered by the menu as if from the player's inventory (the menu never
     * knew the cell). */
    @WrapOperation(method = "doClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack backpacksplus$quickMove(AbstractContainerMenu menu, Player player, int index, Operation<ItemStack> original) {
        if (!backpacksplus$anywhere()) return original.call(menu, player, index);
        int was = backpacksplus$quickFrom;
        try {
            if (!backpacksplus$isCell(index)) {
                backpacksplus$quickFrom = index;
                return original.call(menu, player, index);
            }
            return backpacksplus$fromACell(menu, player, index, original);
        } finally { backpacksplus$quickFrom = was; }
    }

    /** effects: the cell's stack, standing in a main inventory slot, shift-clicked by the menu's own
     * rules with the cells closed; the slot gets its own stack back and the cell what is left.
     * Returns the cell's stack as it was when any moved, else empty, as quickMoveStack does. */
    @Unique private ItemStack backpacksplus$fromACell(AbstractContainerMenu menu, Player player, int index, Operation<ItemStack> original) {
        var cell = menu.slots.get(index);
        int v = WornBagSlots.standIn(menu);
        if (!cell.hasItem() || v < 0) return ItemStack.EMPTY;
        var in = menu.slots.get(v);
        var inventory = (Inventory) in.container;
        int k = in.getContainerSlot();
        var own = inventory.getItem(k);
        var before = cell.getItem().copy();
        inventory.setItem(k, before.copy());
        ItemStack left;
        backpacksplus$quickFrom = v;
        backpacksplus$cellsClosed = true;
        try {
            original.call(menu, player, v);
        } finally {
            backpacksplus$cellsClosed = false;
            left = inventory.getItem(k);
            inventory.setItem(k, own);
        }
        if (left.getCount() == before.getCount() && ItemStack.isSameItemSameComponents(left, before)) return ItemStack.EMPTY;
        cell.set(left.isEmpty() ? ItemStack.EMPTY : left);
        return before;
    }
}
