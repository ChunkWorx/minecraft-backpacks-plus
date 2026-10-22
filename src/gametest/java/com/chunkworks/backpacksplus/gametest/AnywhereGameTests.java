/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.gametest;

import com.chunkworks.backpacksplus.*;
import com.chunkworks.backpacksplus.domain.BackpackTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real-server partitions for D-0038: the worn bag's cells on every menu that shows the player's
 * inventory, opened through the server's own path (`openMenu`, `initMenu`). Menu: vanilla blocks'
 * (furnace, brewing stand, hopper, anvil, enchanting table, smithing table), a mod's own that sends
 * a stack to the end of its slots, the menus with rules of their own (the inventory, a chest), one
 * not showing the whole inventory. Bag: Basic worn; none. Shift-click from: the menu's own slot,
 * the inventory, a cell. Inventory: room; full. The client's rule: contents forty more than the
 * slots; as many. */
@GameTestHolder("backpacksplus")
@PrefixGameTestTemplate(false)
public final class AnywhereGameTests {
    public AnywhereGameTests() {}

    /** effects: a player with a real packet handler over an embedded connection, never placed in the
     * level (as CreativeGameTests' players, for the same reason), wearing {@code bag} or nothing. */
    private static ServerPlayer player(GameTestHelper h, Item bag) {
        var server = h.getLevel().getServer();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "anywhere-mock"), false);
        var p = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        if (bag != null) p.getInventory().setItem(BagLocations.CHEST, new ItemStack(bag));
        return p;
    }
    private static AbstractContainerMenu open(ServerPlayer p, MenuProvider provider) {
        p.openMenu(provider);
        return p.containerMenu;
    }
    private static AbstractContainerMenu openBlock(GameTestHelper h, ServerPlayer p, net.minecraft.world.level.block.Block block) {
        var pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, block);
        var abs = h.absolutePos(pos);
        var state = h.getLevel().getBlockState(abs);
        MenuProvider provider = h.getLevel().getBlockEntity(abs) instanceof MenuProvider be ? be : state.getMenuProvider(h.getLevel(), abs);
        return open(p, provider);
    }
    private static int first(AbstractContainerMenu menu) { return ((WornBagMenu) menu).backpacksplus$first(); }
    private static List<ItemStack> worn(Player p) { return BagContents.copy(p.getInventory().getItem(BagLocations.CHEST)); }
    private static void fillMain(Player p) {
        for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
    }
    private static int inInventory(Player p, Item item) {
        int n = 0;
        for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    @GameTest(template = "empty") public void everyBlockMenuShowingTheInventoryCarriesTheCellsAfterItsOwn(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        record Case(net.minecraft.world.level.block.Block block, int own) {}
        for (var c : List.of(new Case(Blocks.FURNACE, 3), new Case(Blocks.BREWING_STAND, 5), new Case(Blocks.HOPPER, 5),
                new Case(Blocks.ANVIL, 3), new Case(Blocks.ENCHANTING_TABLE, 2), new Case(Blocks.SMITHING_TABLE, 4))) {
            var menu = openBlock(h, p, c.block());
            String name = c.block().getName().getString();
            h.assertTrue(((WornBagMenu) menu).backpacksplus$anywhere(), name + ": the cells by D-0038");
            h.assertValueEqual(first(menu), c.own() + 36, name + ": the cells begin after its own slots and the inventory");
            h.assertValueEqual(menu.slots.size(), c.own() + 36 + WornBag.SIZE, name + ": forty of them");
            int active = 0;
            for (int k = 0; k < WornBag.SIZE; k++) if (menu.slots.get(first(menu) + k).isActive()) active++;
            h.assertValueEqual(active, BackpackTier.BASIC.totalSlots(), name + ": active as far as the worn tier goes");
            p.closeContainer();
        }
        h.assertTrue(!((WornBagMenu) p.inventoryMenu).backpacksplus$anywhere() && first(p.inventoryMenu) == 46, "the inventory menu keeps its own (D-0027)");
        var chest = open(p, new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, new SimpleContainer(27)), Component.literal("chest")));
        h.assertTrue(!((WornBagMenu) chest).backpacksplus$anywhere() && first(chest) == 63, "a chest keeps its own (D-0030), once");
        h.succeed();
    }

    @GameTest(template = "empty") public void withoutABagTheCellsAreThereAndNoneActive(GameTestHelper h) {
        var p = player(h, null);
        var menu = openBlock(h, p, Blocks.FURNACE);
        h.assertValueEqual(first(menu), 39, "the cells are there, so client and server agree on the slots");
        for (int k = 0; k < WornBag.SIZE; k++) h.assertTrue(!menu.slots.get(39 + k).isActive(), "none active");
        h.succeed();
    }

    @GameTest(template = "empty") public void aMenuShowingLessThanTheWholeInventoryGetsNone(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        var menu = open(p, new SimpleMenuProvider((id, inv, pl) -> new ModMenu(id, inv, new SimpleContainer(5), 9), Component.literal("hotbar only")));
        h.assertValueEqual(first(menu), -1, "a menu with the hotbar alone carries no cells");
        h.succeed();
    }

    @GameTest(template = "empty") public void theFurnacesOutputFillsTheInventoryFirstThenTheBagsStorage(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        var menu = (FurnaceMenu) openBlock(h, p, Blocks.FURNACE);
        menu.slots.get(FurnaceMenu.RESULT_SLOT).set(new ItemStack(Items.IRON_INGOT, 20));
        menu.clicked(FurnaceMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, p);
        h.assertValueEqual(inInventory(p, Items.IRON_INGOT), 20, "with room, all into the inventory");
        h.assertTrue(worn(p).stream().allMatch(ItemStack::isEmpty), "none into the bag");
        p.getInventory().clearContent();
        p.getInventory().setItem(BagLocations.CHEST, new ItemStack(BackpackItems.BASIC.get()));
        fillMain(p);
        menu.slots.get(FurnaceMenu.RESULT_SLOT).set(new ItemStack(Items.IRON_INGOT, 20));
        menu.clicked(FurnaceMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, p);
        var cells = worn(p);
        h.assertTrue(cells.get(0).is(Items.IRON_INGOT) && cells.get(0).getCount() == 20, "with the inventory full, into the bag's first storage cell: " + cells.get(0));
        h.assertTrue(menu.slots.get(FurnaceMenu.RESULT_SLOT).getItem().isEmpty(), "and out of the furnace");
        var tier = BackpackTier.BASIC;
        for (int m = tier.storageSlots(); m < tier.totalSlots(); m++) h.assertTrue(cells.get(m).isEmpty(), "no mount filled: " + m);
        h.succeed();
    }

    @GameTest(template = "empty") public void fromTheInventoryAStackStillGoesWhereTheFurnaceSendsIt(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        p.getInventory().setItem(9, new ItemStack(Items.COAL, 8));
        for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        p.getInventory().setItem(10, new ItemStack(Items.APPLE, 1));
        var menu = (FurnaceMenu) openBlock(h, p, Blocks.FURNACE);
        int coal = indexOf(menu, 9), apple = indexOf(menu, 10);
        menu.clicked(coal, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(menu.slots.get(FurnaceMenu.FUEL_SLOT).getItem().is(Items.COAL), "coal into the fuel slot, as vanilla");
        menu.clicked(apple, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(p.getInventory().getItem(10).is(Items.APPLE), "an apple the furnace refuses stays, the hotbar being full, as vanilla");
        h.assertTrue(worn(p).stream().allMatch(ItemStack::isEmpty), "nothing went into the bag");
        h.succeed();
    }

    @GameTest(template = "empty") public void aBagCellsStackGoesWhereTheMenuSendsOneFromTheInventory(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        p.getInventory().setItem(9, new ItemStack(Items.APPLE, 3));  // the stand-in slot's own stack
        var menu = (FurnaceMenu) openBlock(h, p, Blocks.FURNACE);
        int f = first(menu);
        menu.slots.get(f).set(new ItemStack(Items.COAL, 12));
        menu.slots.get(f + 1).set(new ItemStack(Items.RAW_IRON, 5));
        menu.clicked(f, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(menu.slots.get(FurnaceMenu.FUEL_SLOT).getItem().is(Items.COAL) && menu.slots.get(FurnaceMenu.FUEL_SLOT).getItem().getCount() == 12, "the bag's coal into the fuel slot: " + menu.slots.get(FurnaceMenu.FUEL_SLOT).getItem());
        menu.clicked(f + 1, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(menu.slots.get(FurnaceMenu.INGREDIENT_SLOT).getItem().is(Items.RAW_IRON), "the bag's ore into the input: " + menu.slots.get(FurnaceMenu.INGREDIENT_SLOT).getItem());
        var cells = worn(p);
        h.assertTrue(cells.get(0).isEmpty() && cells.get(1).isEmpty(), "both cells emptied: " + cells);
        h.assertTrue(p.getInventory().getItem(9).is(Items.APPLE) && p.getInventory().getItem(9).getCount() == 3, "the stand-in slot kept its own apples: " + p.getInventory().getItem(9));
        h.assertValueEqual(inInventory(p, Items.COAL) + inInventory(p, Items.RAW_IRON), 0, "and none of it landed in the inventory");
        menu.slots.get(FurnaceMenu.FUEL_SLOT).set(new ItemStack(Items.COAL, 64));
        menu.slots.get(f).set(new ItemStack(Items.COAL, 10));
        menu.clicked(f, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(worn(p).get(0).is(Items.COAL) && worn(p).get(0).getCount() == 10, "a full fuel slot leaves the cell as it was: " + worn(p).get(0));
        h.succeed();
    }

    @GameTest(template = "empty") public void aModsMenuSendingToTheEndOfItsSlotsFillsTheInventoryBeforeTheBag(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        var box = new SimpleContainer(5);
        box.setItem(0, new ItemStack(Items.COBBLESTONE, 30));
        var menu = open(p, new SimpleMenuProvider((id, inv, pl) -> new ModMenu(id, inv, box, 36), Component.literal("mod")));
        h.assertValueEqual(first(menu), 41, "a mod's menu showing the whole inventory gets the cells");
        menu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        h.assertValueEqual(inInventory(p, Items.COBBLESTONE), 30, "into the inventory");
        h.assertTrue(worn(p).stream().allMatch(ItemStack::isEmpty), "not the bag, though its range ran to the end of the slots");
        fillMain(p);
        box.setItem(1, new ItemStack(Items.ANDESITE, 64));
        menu.clicked(1, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(worn(p).get(0).is(Items.ANDESITE) && worn(p).get(0).getCount() == 64, "with the inventory full, into the bag's storage: " + worn(p).get(0));
        menu.clicked(first(menu), 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(box.getItem(0).is(Items.ANDESITE) && box.getItem(0).getCount() == 64 && worn(p).get(0).isEmpty(),
                "from the cell into the mod's first empty slot, as from the inventory: " + box.getItem(0) + " / " + worn(p).get(0));
        h.succeed();
    }

    @GameTest(template = "empty") public void theClientAddsTheCellsExactlyWhenTheServersContentsCarryThem(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        var mirror = new ModMenu(7, p.getInventory(), new SimpleContainer(5), 36);
        h.assertValueEqual(first(mirror), -1, "built, a menu carries none (the server adds them as it opens one)");
        var items = new ArrayList<ItemStack>();
        for (int i = 0; i < mirror.slots.size(); i++) items.add(ItemStack.EMPTY);
        mirror.initializeContents(1, items, ItemStack.EMPTY);
        h.assertValueEqual(first(mirror), -1, "contents as many as its slots: none added");
        for (int k = 0; k < WornBag.SIZE; k++) items.add(ItemStack.EMPTY);
        items.set(41, new ItemStack(Items.BREAD, 4));
        mirror.initializeContents(2, items, ItemStack.EMPTY);
        h.assertValueEqual(first(mirror), 41, "forty more: the cells, where the server has them");
        h.assertTrue(mirror.slots.get(41).getItem().is(Items.BREAD), "and the server's first cell's stack set into them");
        h.succeed();
    }

    @GameTest(template = "empty") public void aMenuThatAnswersOnlyItsOwnIndicesTakesACellsStackAsFromTheInventory(GameTestHelper h) {
        var p = player(h, BackpackItems.BASIC.get());
        var box = new SimpleContainer(5);
        var menu = open(p, new SimpleMenuProvider((id, inv, pl) -> new ModMenu(id, inv, box, 36, true), Component.literal("strict")));
        menu.slots.get(first(menu)).set(new ItemStack(Items.GLOWSTONE_DUST, 9));
        menu.clicked(first(menu), 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(box.getItem(0).is(Items.GLOWSTONE_DUST) && box.getItem(0).getCount() == 9, "into the menu's own slot, though it never knew the cell: " + box.getItem(0));
        h.assertTrue(worn(p).get(0).isEmpty(), "out of the bag");
        h.succeed();
    }

    /** effects: the menu index showing the player's inventory slot {@code k}. */
    private static int indexOf(AbstractContainerMenu menu, int k) {
        for (int i = 0; i < menu.slots.size(); i++) if (menu.slots.get(i).container instanceof Inventory && menu.slots.get(i).getContainerSlot() == k) return i;
        throw new IllegalArgumentException("no slot for " + k);
    }

    /** A menu as another mod might write one: its own slots, then the player's (the whole inventory,
     * or the hotbar alone), and a shift-click that sends its own stacks to the end of the menu's slots
     * and the player's into its own; strict, it answers only the indices it laid out, as a menu
     * checking its ranges does, and ignores any other. */
    static final class ModMenu extends AbstractContainerMenu {
        private final int own;
        private final boolean strict;
        ModMenu(int id, Inventory inventory, SimpleContainer box, int shown) { this(id, inventory, box, shown, false); }
        ModMenu(int id, Inventory inventory, SimpleContainer box, int shown, boolean strict) {
            super(MenuType.GENERIC_9x1, id);
            this.strict = strict;
            own = box.getContainerSize();
            for (int i = 0; i < own; i++) addSlot(new Slot(box, i, 8 + i * 18, 18));
            if (shown == 36) for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, 9 + r * 9 + c, 8 + c * 18, 51 + r * 18));
            for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, c, 8 + c * 18, 109));
        }
        @Override public ItemStack quickMoveStack(Player player, int index) {
            var slot = slots.get(index);
            if (!slot.hasItem() || strict && index >= own + 36) return ItemStack.EMPTY;
            var stack = slot.getItem();
            var before = stack.copy();
            if (index < own ? !moveItemStackTo(stack, own, slots.size(), true) : !moveItemStackTo(stack, 0, own, false)) return ItemStack.EMPTY;
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
            return before;
        }
        @Override public boolean stillValid(Player player) { return true; }
    }
}
