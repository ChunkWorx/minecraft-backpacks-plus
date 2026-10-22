/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus;

import com.chunkworks.backpacksplus.domain.InventoryPanel;
import com.chunkworks.backpacksplus.mixin.AbstractContainerMenuAccessor;
import com.chunkworks.backpacksplus.mixin.SlotAccessor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Where the worn bag's cells sit on the player's inventory screen (D-0027): a panel to the
 * left of the vanilla one, {@link #PANEL_WIDTH} wide with a {@link #GAP} between, the four
 * mounts across its top row and the storage cells in up to four rows of nine below. Which
 * cells are active follows the worn bag; where the panel stands follows the screen's width
 * and the recipe book ({@link InventoryPanel}, D-0028), which the client applies with
 * {@link #place}. Their menu indices start where the menu ended when they were added
 * ({@link WornBagMenu#backpacksplus$first}), since other mods add slots of their own. */
public final class WornBagSlots {
    /** Where a cell not shown stands, off every screen. */
    static final int HIDDEN_X = -10000;
    public static final int PANEL_WIDTH = InventoryPanel.WIDTH, GAP = InventoryPanel.GAP, PANEL_X = -(PANEL_WIDTH + GAP), MOUNTS_Y = 18, STORAGE_Y = 42;
    private WornBagSlots() {}

    /** One of the worn bag's cells on the inventory menu. Active while the worn bag has the
     * cell and, on the client, while the panel is shown; its x follows the panel. */
    public static final class Cell extends Slot {
        private final WornBag bag;
        private final int cell;
        private boolean shown = true;
        private Cell(WornBag bag, int cell, int x, int y) { super(bag, cell, x, y); this.bag = bag; this.cell = cell; }
        @Override public boolean isActive() { return shown && bag.active(cell); }
        @Override public boolean mayPlace(ItemStack stack) { return bag.canPlaceItem(cell, stack); }
        @Override public boolean mayPickup(Player player) { return bag.active(cell); }
        /** effects: the cell's column in its row of the panel. */
        int column() { return cell < WornBag.STORAGE ? cell % 9 : cell - WornBag.STORAGE; }
        /** effects: the cell's top edge in the panel. */
        int row() { return cell < WornBag.STORAGE ? STORAGE_Y + (cell / 9) * 18 : MOUNTS_Y; }
    }

    /** effects: adds the forty cells to the menu (the player's inventory menu, D-0027, or a
     * chest's, D-0030), mounts first across the top, storage below; returns the menu index of
     * the first. */
    public static int add(AbstractContainerMenu menu, WornBag bag) {
        var access = (AbstractContainerMenuAccessor) menu;
        int first = menu.slots.size();
        for (int k = 0; k < WornBag.SIZE; k++) {
            int x, y;
            if (k < WornBag.STORAGE) { x = PANEL_X + 8 + (k % 9) * 18; y = STORAGE_Y + (k / 9) * 18; }
            else { x = PANEL_X + 8 + (k - WornBag.STORAGE) * 18; y = MOUNTS_Y; }
            access.backpacksplus$addSlot(new Cell(bag, k, x, y));
        }
        return first;
    }
    /** effects: on the client, stands the cells where the panel stands, or hides them when it
     * is not shown. Slot positions mean nothing to the server, which never calls this. */
    public static void place(InventoryMenu menu, InventoryPanel panel) { place(menu, panel, 0); }
    /** effects: as {@link #place(InventoryMenu, InventoryPanel)} for any menu carrying the cells,
     * the panel's top {@code panelY} below the screen's. */
    public static void place(AbstractContainerMenu menu, InventoryPanel panel, int panelY) {
        int first = ((WornBagMenu) menu).backpacksplus$first();
        if (first < 0) return;
        for (int k = 0; k < WornBag.SIZE; k++) {
            var cell = (Cell) menu.slots.get(first + k);
            cell.shown = panel.shown();
            // Not shown, a cell stands far off the screen: some screens draw a well for every slot of their
            // menu, active or not (Warehouse Manager's, Serfdom's, Craftlight's), and drew the hidden cells
            // as a stray grid left of the screen (D-0038).
            ((SlotAccessor) (Object) cell).backpacksplus$setX(panel.shown() ? panel.panelX() + 8 + cell.column() * 18 : HIDDEN_X);
            ((SlotAccessor) (Object) cell).backpacksplus$setY(panelY + cell.row());
        }
    }
    /** effects: moves as much of the stack as the worn bag's active cells take, storage before
     * mounts; returns whether any moved. */
    public static boolean moveInto(AbstractContainerMenu menu, ItemStack stack) {
        int first = ((WornBagMenu) menu).backpacksplus$first();
        return first >= 0 && ((AbstractContainerMenuAccessor) menu).backpacksplus$moveItemStackTo(stack, first, first + WornBag.SIZE, false);
    }
    /** Menus that show the player's inventory but get no cells (D-0038): a bag's own screen, which
     * may be the worn bag's (two views of one bag's cells), and the creative picker. A menu found to
     * break with the cells is named here by class. */
    private static final java.util.Set<String> NEVER = java.util.Set.of(
            "com.chunkworks.backpacksplus.BackpackMenu",
            "net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$ItemPickerMenu");

    /** effects: the player whose whole inventory (its 36 main and hotbar slots) the menu shows, or
     * null when it shows less or none. */
    static Player shown(AbstractContainerMenu menu) {
        Inventory inventory = null;
        long seen = 0;
        for (var slot : menu.slots) {
            if (!(slot.container instanceof Inventory inv)) continue;
            if (inventory == null) inventory = inv; else if (inv != inventory) return null;
            int k = slot.getContainerSlot();
            if (k >= 0 && k < Inventory.INVENTORY_SIZE) seen |= 1L << k;
        }
        return inventory != null && seen == (1L << Inventory.INVENTORY_SIZE) - 1 ? inventory.player : null;
    }
    /** effects: whether the menu gets the cells by D-0038: it carries none yet, it is not the player's
     * inventory menu or one {@link #NEVER} names, and it shows the player's whole inventory. */
    public static boolean eligible(AbstractContainerMenu menu) {
        return ((WornBagMenu) menu).backpacksplus$bag() == null && !(menu instanceof InventoryMenu)
                && !NEVER.contains(menu.getClass().getName()) && shown(menu) != null;
    }
    /** effects: adds the forty cells to a menu showing the player's whole inventory (D-0038), over a
     * live view of their worn bag; returns whether it did. */
    public static boolean carryAnywhere(AbstractContainerMenu menu) {
        var player = shown(menu);
        if (player == null) return false;
        var bag = new WornBag(player);
        ((WornBagMenu) menu).backpacksplus$carry(bag, add(menu, bag), true);
        return true;
    }
    /** effects: the menu index of the slot a cell's stack stands in for a shift-click on a D-0038
     * menu (see AbstractContainerMenuMixin): the first showing a main inventory slot (the rows above
     * the hotbar), where a stack shift-clicked goes into the menu's own slots on every vanilla menu;
     * else the first showing any inventory slot; −1 for none. */
    public static int standIn(AbstractContainerMenu menu) {
        int any = -1;
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            if (!(slot.container instanceof Inventory) || slot.getContainerSlot() >= Inventory.INVENTORY_SIZE) continue;
            if (slot.getContainerSlot() >= Inventory.getSelectionSize()) return i;
            if (any < 0) any = i;
        }
        return any;
    }
    /** effects: the panel's height for a tier with that many storage rows. */
    public static int panelHeight(int storageRows) { return STORAGE_Y + storageRows * 18 + 8; }
}
