/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus;

/** What a menu carrying the worn bag's cells knows about them (the player's inventory menu,
 * D-0027; a chest's, D-0030; the crafting table's, D-0033; any other menu showing the player's
 * inventory, D-0038), implemented on every menu by one mixin: the bag they show, the menu index of
 * the first of them, which is whatever the menu held when they were added, since other mods add
 * slots of their own, and whether they were added by the D-0038 rule rather than for one of the
 * menus with rules of their own; −1, null and false on a menu that carries none. */
public interface WornBagMenu {
    WornBag backpacksplus$bag();
    int backpacksplus$first();
    /** effects: whether the cells were added because the menu shows the player's inventory (D-0038). */
    boolean backpacksplus$anywhere();
    /** requires: the cells were just added at {@code first}; effects: records them. */
    void backpacksplus$carry(WornBag bag, int first, boolean anywhere);
}
