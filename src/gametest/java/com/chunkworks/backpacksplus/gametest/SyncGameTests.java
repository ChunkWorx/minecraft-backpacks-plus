/* Copyright (C) 2026 Chunkworks. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.gametest;

import com.chunkworks.backpacksplus.BackpackItems;
import com.chunkworks.backpacksplus.BagContents;
import com.chunkworks.backpacksplus.GearSync;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Partitions: a server player whose connection never negotiated the gear channel (the framework's
 * mock) logging in, then ticking, with a bag worn: the sync must skip them rather than throw out
 * of the event, which took every later listener of that event down with it.
 */
@GameTestHolder("backpacksplus")
@PrefixGameTestTemplate(false)
public final class SyncGameTests {
    public SyncGameTests() {}

    @GameTest(template="empty") public void aPlayerWithoutTheChannelIsSkippedNotCrashed(GameTestHelper h) {
        ServerPlayer p=mock(h);
        ItemStack bag=new ItemStack(BackpackItems.EXPEDITION.get()); BagContents.identify(bag);
        p.getInventory().setItem(38,bag);
        h.assertFalse(p.connection.hasChannel(com.chunkworks.backpacksplus.GearProtocol.State.TYPE),"the mock negotiated nothing");
        // This mod's listeners, called as the bus would call them. Not posted on the bus: Quick Slot,
        // on this classpath, still sends its own state to any player and would fail the test for us.
        GearSync.login(new PlayerEvent.PlayerLoggedInEvent(p));   // 0.2.1 threw here: the state payload may not be sent
        GearSync.tick(new PlayerTickEvent.Post(p));
        p.getInventory().setItem(38,ItemStack.EMPTY);              // a change the sync would announce
        GearSync.tick(new PlayerTickEvent.Post(p));
        h.succeed();
    }
    /** A player who sees the wearer but whose connection never negotiated this mod's channel (a
     * mock beside them in another mod's GameTests, 2026-09-28: Warehouse Manager's suite with
     * Backpacks+ loaded failed six tests this way) is skipped, not sent to, which threw out of the
     * wearer's tick. */
    @GameTest(template="empty",timeoutTicks=100) public void aViewerWithoutTheChannelIsSkippedNotCrashed(GameTestHelper h) {
        ServerPlayer wearer=mock(h), viewer=mock(h);
        h.runAfterDelay(5,() -> {
            h.assertTrue(!viewer.connection.hasChannel(com.chunkworks.backpacksplus.GearProtocol.State.TYPE),"the viewer negotiated nothing");
            ItemStack bag=new ItemStack(BackpackItems.BASIC.get()); BagContents.identify(bag);
            wearer.getInventory().setItem(38,bag);
            GearSync.tick(new PlayerTickEvent.Post(wearer));
            wearer.getInventory().setItem(38,ItemStack.EMPTY);
            GearSync.tick(new PlayerTickEvent.Post(wearer));
            wearer.server.getPlayerList().remove(wearer); viewer.server.getPlayerList().remove(viewer);
            h.succeed();
        });
    }
    /** effects: the framework's mock player, built by hand so that, when Curios is on the
     * classpath, its channels are declared before the player is placed: Curios syncs its own
     * state to any player as they join and would throw for a mock that negotiated nothing,
     * before this mod's listeners are reached. Only this mod's channel is left missing. */
    private static ServerPlayer mock(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var cookie=net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"test-mock-player"),false);
        var player=new ServerPlayer(server,h.getLevel(),cookie.gameProfile(),cookie.clientInformation()) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return true; }
        };
        var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        if(net.neoforged.fml.ModList.get().isLoaded("curios")) {
            var channels=net.neoforged.neoforge.network.registration.ChannelAttributes.getOrCreateAdHocChannels(connection);
            for(String id:new String[]{"sync_data","sync_curios","sync_modifiers","sync_render","sync_active","sync_stack","break","quick_move","server_page","grabbed_item","set_icons"})
                channels.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("curios",id));
        }
        // Quick Slot, on this classpath, broadcasts its own state to everyone watching a player
        // whose equipment changes, the same unguarded way this mod did before; its channel is
        // declared so only this mod's is missing.
        if(net.neoforged.fml.ModList.get().isLoaded("quickslot"))
            net.neoforged.neoforge.network.registration.ChannelAttributes.getOrCreateAdHocChannels(connection).add(com.chunkworks.quickslot.Payloads.State.TYPE.id());
        server.getPlayerList().placeNewPlayer(connection,player,cookie);
        return player;
    }
}
