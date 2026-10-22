/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.client;

/** The worn bag's panel on a container screen whose menu got the cells by D-0038, implemented on
 * every container screen by one mixin. The screen and every widget its own layout placed stand half
 * a panel right while the panel is shown ({@link #backpacksplus$shift}), and a vanilla screen that
 * centres itself by the screen's width rather than by its left edge reads the width that much
 * wider outside its layout, so it draws and hit-tests where its slots now are. */
public interface AnywherePanel {
    /** effects: how far right of its own layout the screen stands now: half the panel and its gap
     * while the panel is shown, 0 otherwise. */
    int backpacksplus$shift();
    /** effects: the panel's {x, y, width, height} in GUI pixels, or null while none is shown. */
    int[] backpacksplus$anywherePanel();
    /** effects: lays the panel out once the screen's own layout is done (Screen's init and rebuild). */
    void backpacksplus$afterInit();
    /** effects: lays the screen out again when what the layout read has changed since: the cells
     * arriving, a bag put on, off or swapped, the recipe book opened or closed. */
    void backpacksplus$relayoutIfStale();

    /** effects: {@code width} as a centring vanilla screen should read it outside its layout. */
    static int widened(Object screen, int width) {
        return screen instanceof AnywherePanel p ? width + 2 * p.backpacksplus$shift() : width;
    }
}
