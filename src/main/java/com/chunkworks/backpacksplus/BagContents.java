/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus;

import com.chunkworks.backpacksplus.domain.BackpackTier;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.ItemContainerContents;

/** Immutable item-component snapshots. Mutators replace complete contents, never expose stored mutable stacks. */
public final class BagContents {
    private BagContents() {}
    public static final TagKey<Item> FORBIDDEN = TagKey.create(Registries.ITEM, BackpacksPlus.id("forbidden_containers"));
    public static final TagKey<Item> LONG = TagKey.create(Registries.ITEM, BackpacksPlus.id("mounts/long"));
    public static final TagKey<Item> SMALL = TagKey.create(Registries.ITEM, BackpacksPlus.id("mounts/small"));

    /** effects: returns the tier; throws: IllegalArgumentException unless this is a single backpack. */
    public static BackpackTier tier(ItemStack bag) {
        if (bag.getCount() != 1 || !(bag.getItem() instanceof BackpackItem item)) throw new IllegalArgumentException("Not one backpack");
        return item.tier();
    }
    /** requires: server-owned bag. effects: assigns an identity if absent, retaining all contents. */
    public static UUID identify(ItemStack bag) {
        tier(bag);
        UUID id = bag.get(BackpackItems.ID);
        if (id == null) { id = UUID.randomUUID(); bag.set(BackpackItems.ID, id); }
        return id;
    }
    /** effects: returns the mutation revision, zero for a new bag. */
    public static long revision(ItemStack bag) { return bag.getOrDefault(BackpackItems.REVISION, 0L); }
    /** effects: returns independent copies of all cells; throws: IllegalStateException on unsupported overflow, never truncates. */
    public static NonNullList<ItemStack> copy(ItemStack bag) {
        int size = tier(bag).totalSlots();
        ItemContainerContents contents = bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        if (contents.getSlots() > size) throw new IllegalStateException("Backpack overflow requires recovery; not truncating");
        NonNullList<ItemStack> result = NonNullList.withSize(size, ItemStack.EMPTY);
        contents.copyInto(result);
        return result;
    }
    /**
     * requires: server-owned bag and a complete working inventory.
     * effects: replaces its immutable contents and advances the revision exactly once if changed.
     * throws: IllegalArgumentException on a wrong size or invalid stack; no partial mutation.
     */
    public static boolean store(ItemStack bag, List<ItemStack> cells) {
        BackpackTier tier = tier(bag);
        if (cells.size() != tier.totalSlots()) throw new IllegalArgumentException("Wrong inventory size");
        NonNullList<ItemStack> old = copy(bag);
        for (int cell = 0; cell < cells.size(); cell++) {
            ItemStack item = cells.get(cell), before = old.get(cell);
            boolean withdrawing = ItemStack.isSameItemSameComponents(before, item) && item.getCount() <= before.getCount();
            if (!validCount(item) || !(withdrawing || admits(tier, cell, item))) throw new IllegalArgumentException("Cell rejects item");
        }
        ItemContainerContents next = ItemContainerContents.fromItems(cells);
        if (bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).equals(next)) return false;
        long revision = Math.incrementExact(revision(bag));
        bag.set(DataComponents.CONTAINER, next);
        bag.set(BackpackItems.REVISION, revision);
        return true;
    }
    /** effects: returns whether a stack obeys its actual item/component stack limit. */
    public static boolean validCount(ItemStack item) { return item.isEmpty() || item.getCount() > 0 && item.getCount() <= item.getMaxStackSize(); }
    /**
     * effects: whether a bag takes this stack: whatever the inventory takes, bar portable storage
     * (D-0003, D-0010, D-0037). Refused: a bag; what the game says fits in no container item
     * (shulker boxes, and what a mod marks so); the {@code forbidden_containers} tag (chests,
     * barrels, other mods' bags, a packed vehicle); a block picked up with its inventory in it. A
     * bundle is taken when everything in it would be (D-0035). What an item holds in a component of
     * its own -- an atlas's maps, a keyring's keys, a magazine's rounds -- is not storage, and no
     * item-ID substring is guessed.
     */
    public static boolean storable(ItemStack item) {
        if (item.isEmpty()) return true;
        if (!validCount(item) || item.getItem() instanceof BackpackItem || !item.canFitInsideContainerItems()
                || item.is(FORBIDDEN)) return false;
        // A bundle rides in a bag (Rusty, 2026-09-29; D-0035). It cannot hold a bag -- a bag fits in no
        // container item -- so no bag nests through it; what it holds must be what a bag could hold.
        var bundle = item.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            for (ItemStack inner : bundle.items()) if (!storable(inner)) return false;
        }
        if (!(item.getItem() instanceof BlockItem)) return true;
        // A furnace, hopper or dispenser is a utility block (D-0010) until it is picked up with its
        // inventory still in it: then it is a container, whatever it is called. Minecraft gives
        // such blocks an empty CONTAINER by default; only contents make it storage.
        var contents = item.get(DataComponents.CONTAINER);
        if (contents != null && contents.getSlots() > 0) return false;
        var blockData = item.get(DataComponents.BLOCK_ENTITY_DATA);
        return blockData == null || !blockData.contains("Items");
    }
    /** effects: classifies current tagged gear; explicit tags win, with vanilla tool defaults. */
    public static boolean longGear(ItemStack item) {
        if (item.is(SMALL)) return false;
        return item.is(LONG) || item.is(ItemTags.SWORDS) || item.is(ItemTags.AXES) || item.is(ItemTags.PICKAXES)
                || item.is(ItemTags.SHOVELS) || item.is(ItemTags.HOES)
                || item.getItem() instanceof net.minecraft.world.item.SwordItem
                || item.getItem() instanceof net.minecraft.world.item.DiggerItem;
    }
    /** effects: returns whether the cell admits this stack; invalid indices reject rather than wrap. */
    public static boolean admits(BackpackTier tier, int cell, ItemStack item) {
        if (cell < 0 || cell >= tier.totalSlots()) return false;
        if (item.isEmpty()) return true;
        if (!storable(item)) return false;
        if (cell < tier.storageSlots()) return true;
        boolean large = longGear(item);
        return tier.mounts().get(cell - tier.storageSlots()) == BackpackTier.Mount.LONG ? large : !large;
    }
}
