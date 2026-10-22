/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.mixin.client;

import com.chunkworks.backpacksplus.WornBagMenu;
import com.chunkworks.backpacksplus.WornBagSlots;
import com.chunkworks.backpacksplus.client.AnywherePanel;
import com.chunkworks.backpacksplus.client.BagPanelArt;
import com.chunkworks.backpacksplus.client.BagPanelScreen;
import com.chunkworks.backpacksplus.client.CreativePanelScreen;
import com.chunkworks.backpacksplus.domain.InventoryPanel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every container screen: the creative screen's widening (D-0031), and the worn bag's panel on a
 * screen whose menu got the cells by D-0038.
 * <p>The creative screen places its tabs' page buttons and search box from leftPos straight after
 * the container screen's own layout, so its widening is applied there, at the end of that layout.
 * <p>D-0038: once the screen's own layout is done, with a bag worn and room for panel and screen side
 * by side, the screen and every widget the layout placed move half a panel right and the panel
 * stands to the screen's left, its bottom level with the player's inventory's, so the pair is
 * centred as the inventory and chest screens' are (D-0028, D-0030). No room, or the recipe book
 * open (it takes the room, as on the inventory screen at a narrow width), and the panel is not
 * shown and the cells are inactive; the screen is the screen's own. The inventory, chest, crafting
 * and creative screens keep their own panels; this is every other screen. */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin extends Screen implements AnywherePanel {
    private AbstractContainerScreenMixin() { super(Component.empty()); }
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;
    @Shadow @Final protected AbstractContainerMenu menu;
    @Unique private InventoryPanel backpacksplus$panel = InventoryPanel.NONE;
    @Unique private int backpacksplus$shift, backpacksplus$panelY, backpacksplus$laidOut = Integer.MIN_VALUE;

    @Inject(method = "init", at = @At("TAIL"))
    private void backpacksplus$creativeWiden(CallbackInfo ci) {
        if ((Object) this instanceof CreativePanelScreen creative) {
            int widen = creative.backpacksplus$widenForLayout();
            if (widen > 0) leftPos = (width + widen - imageWidth) / 2;
        }
    }

    @Unique private boolean backpacksplus$anywhere() { return ((WornBagMenu) menu).backpacksplus$anywhere(); }
    @Unique private boolean backpacksplus$bookOpen() {
        return minecraft != null && minecraft.player != null && menu instanceof RecipeBookMenu<?, ?> book
                && minecraft.player.getRecipeBook().isOpen(book.getRecipeBookType());
    }
    /** effects: what the layout reads, as one number: changed, the screen is laid out again; 0, and
     * so never changing, on a screen without D-0038 cells, until they arrive. */
    @Unique private int backpacksplus$key() {
        if (!backpacksplus$anywhere()) return 0;
        boolean worn = BagPanelArt.worn();
        return Objects.hash(true, worn, worn ? BagPanelArt.height() : 0, backpacksplus$bookOpen(), width, height);
    }
    /** effects: the bottom of the player's inventory rows in the screen, from its first hotbar slot
     * (vanilla's eight pixels of frame below it); the screen's bottom when there is none. */
    @Unique private int backpacksplus$inventoryBottom() {
        for (var slot : menu.slots) if (slot.container instanceof Inventory && slot.getContainerSlot() == 0) return slot.y + 16 + 8;
        return imageHeight;
    }

    @Override public int backpacksplus$shift() { return backpacksplus$shift; }
    @Override public void backpacksplus$afterInit() {
        backpacksplus$laidOut = backpacksplus$key();
        backpacksplus$shift = 0;
        backpacksplus$panel = InventoryPanel.NONE;
        if (!backpacksplus$anywhere()) return;
        int m = InventoryPanel.MARGIN, h = BagPanelArt.worn() ? BagPanelArt.height() : 0;
        int y = backpacksplus$inventoryBottom() - h;
        if (topPos + y < m) y = m - topPos;
        boolean fits = h > 0 && !backpacksplus$bookOpen()
                && width >= InventoryPanel.WIDTH + InventoryPanel.GAP + imageWidth + 2 * m
                && topPos + y + h <= height - m;
        if (fits) {
            backpacksplus$panel = new InventoryPanel(true, false, -(InventoryPanel.WIDTH + InventoryPanel.GAP));
            backpacksplus$shift = backpacksplus$panel.widen() / 2;
            leftPos += backpacksplus$shift;
            for (var child : children()) if (child instanceof AbstractWidget widget) widget.setX(widget.getX() + backpacksplus$shift);
        }
        backpacksplus$panelY = y;
        WornBagSlots.place(menu, backpacksplus$panel, y);
    }
    @Override public void backpacksplus$relayoutIfStale() {
        if (minecraft != null && backpacksplus$laidOut != Integer.MIN_VALUE && backpacksplus$key() != backpacksplus$laidOut) rebuildWidgets();
        // A screen that moves itself after its layout (one widening as a column appears) and leaves the
        // panel no room keeps its place, and the panel is not shown, rather than drawn off the edge.
        if (backpacksplus$panel.shown() && leftPos + backpacksplus$panel.panelX() < InventoryPanel.MARGIN) {
            backpacksplus$panel = InventoryPanel.NONE;
            WornBagSlots.place(menu, backpacksplus$panel, backpacksplus$panelY);
        }
    }
    @Override public int[] backpacksplus$anywherePanel() {
        if (!backpacksplus$panel.shown() || !backpacksplus$anywhere() || !BagPanelArt.worn()) return null;
        return new int[] { leftPos + backpacksplus$panel.panelX(), topPos + backpacksplus$panelY, WornBagSlots.PANEL_WIDTH, BagPanelArt.height() };
    }

    /** The panel is drawn with the screen's background, before the slots and their items. */
    @Inject(method = "renderBackground", at = @At("TAIL"))
    private void backpacksplus$drawPanel(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        var bounds = backpacksplus$anywherePanel();
        if (bounds != null) BagPanelArt.draw(g, font, bounds[0], bounds[1]);
    }
    /** A click on a panel, between its cells too, is not outside the screen: outside, with an item on
     * the cursor, would throw it. Asked where the screen asks, so a screen's own override counts. */
    @WrapOperation(method = { "mouseClicked", "mouseReleased" }, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;hasClickedOutside(DDIII)Z"))
    private boolean backpacksplus$onAPanel(AbstractContainerScreen<?> screen, double x, double y, int left, int top, int button, Operation<Boolean> original) {
        if (!original.call(screen, x, y, left, top, button)) return false;
        if (BagPanelArt.inside(backpacksplus$anywherePanel(), x, y)) return false;
        return !((Object) this instanceof BagPanelScreen own && BagPanelArt.inside(own.backpacksplus$panel(), x, y));
    }
}
