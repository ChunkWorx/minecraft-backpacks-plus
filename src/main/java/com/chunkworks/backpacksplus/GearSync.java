/* Copyright (C) 2026 Chunkworks. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus;

import com.chunkworks.backpacksplus.domain.GearAction;
import java.util.function.Supplier;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Server tracking/state adapter. RI: one intent per tick; equipment identity/revision checks allocate only on changes.
 * A payload goes only to a connection that negotiated its channel: a player whose connection has not (a test's mock
 * server player, a client still in the handshake) is skipped, never a reason to abort the tick or the login.
 */
@EventBusSubscriber(modid=BackpacksPlus.ID)
public final class GearSync {
    private GearSync() {}
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, BackpacksPlus.ID);
    private static final Supplier<AttachmentType<Session>> SESSION = TYPES.register("session", () -> AttachmentType.builder(Session::new).build());
    private static final class Session {
        ItemStack seen = ItemStack.EMPTY;
        long revision = -1, sequence, lastRequest = Long.MIN_VALUE;
        long openedAt = -1;
        int openSource = -1, wornSource = -1;
        boolean visible;
        GearProtocol.Action action;
    }
    /** effects: registers nonpersistent session state and the network protocol. */
    public static void register(IEventBus bus) { TYPES.register(bus); bus.addListener(GearProtocol::register); }

    /** effects: returns the active Curios back bag, falling back to the native chest route. */
    public static ItemStack worn(ServerPlayer player) {
        return BagLocations.stack(player,BagLocations.worn(player));
    }
    private static GearProtocol.State snapshot(ServerPlayer player, Session session) {
        return new GearProtocol.State(player.getId(), player.getUUID(), player.level().dimension().location(), session.sequence, worn(player), session.openedAt, session.openSource, session.wornSource, session.visible);
    }
    private static void observe(ServerPlayer player) {
        Session state=player.getData(SESSION); int source=BagLocations.worn(player);
        ItemStack bag=BagLocations.stack(player,source); boolean visible=BagLocations.visible(player,source);
        if (!bag.isEmpty()) BagContents.identify(bag);
        long revision=bag.isEmpty() ? 0 : BagContents.revision(bag);
        int openSource=player.containerMenu instanceof BackpackMenu menu && menu.stillValid(player) ? menu.source() : -1;
        boolean changed=openSource!=state.openSource;
        if (changed) { state.openedAt=openSource>=0 ? player.level().getGameTime() : -1; state.openSource=openSource; }
        if (state.seen==bag && state.revision==revision && state.wornSource==source && state.visible==visible && !changed) return;
        state.seen=bag; state.revision=revision; state.wornSource=source; state.visible=visible; state.sequence++;
        broadcast(player, snapshot(player,state));
    }
    /** effects: returns whether this player's connection negotiated the payload's channel; a test's mock or a mid-handshake client has not. */
    private static boolean listens(ServerPlayer player, CustomPacketPayload payload) {
        return player.connection!=null && player.connection.hasChannel(payload);
    }
    /** effects: sends to the player and to every player whose view holds the player's chunk, each
     * only if their connection can take it, so an unnegotiated connection (a test's mock, a client
     * mid-handshake) is skipped rather than failing the tick. Those watching the chunk include
     * everyone tracking the player; a state sent a little wide is harmless, the client keeping a
     * bounded table of states for players it has not spawned yet. NeoForge's send to trackers
     * could not skip one: the first connection without the channel threw for all of them. */
    private static void broadcast(ServerPlayer player, CustomPacketPayload payload) {
        for (ServerPlayer viewer : player.serverLevel().getChunkSource().chunkMap.getPlayers(player.chunkPosition(), false))
            if (viewer != player && listens(viewer, payload)) PacketDistributor.sendToPlayer(viewer, payload);
        if (listens(player, payload)) PacketDistributor.sendToPlayer(player, payload);
    }
    /** effects: accepts one current intent per tick, using only the server's equipped bag and actual held item. */
    public static void swap(ServerPlayer player, GearProtocol.Swap request) {
        Session state=player.getData(SESSION); long now=player.level().getGameTime();
        if (state.lastRequest==now) return; state.lastRequest=now;
        ItemStack bag=worn(player);
        if (bag.isEmpty()) return;
        ItemStack before=player.getMainHandItem().copy();
        if (!MountExchange.swap(player,BagLocations.worn(player),request.bag(),request.revision(),request.mount(),request.selected())) return;
        observe(player);
        ItemStack after=player.getMainHandItem();
        GearAction kind=before.isEmpty() ? GearAction.DRAW : after.isEmpty() ? GearAction.STOW : GearAction.EXCHANGE;
        action(player,bag,kind,request.mount(),before,after);
    }
    /** effects: validates and commits one explicit whole-stack storage request per tick. */
    public static void stow(ServerPlayer player, GearProtocol.Stow request) {
        Session state=player.getData(SESSION); long now=player.level().getGameTime();
        if (state.lastRequest==now) return; state.lastRequest=now;
        ItemStack bag=worn(player);
        if (bag.isEmpty()) return;
        var result=MountExchange.stow(player,BagLocations.worn(player),request.bag(),request.revision(),request.mount(),request.selected());
        if (result==MountExchange.StowResult.STORED) {
            observe(player);
            action(player,bag,GearAction.STORE,request.mount(),ItemStack.EMPTY,ItemStack.EMPTY);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("backpacksplus.stowed"),true);
        } else if (result==MountExchange.StowResult.FULL || result==MountExchange.StowResult.FORBIDDEN) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    result==MountExchange.StowResult.FULL ? "backpacksplus.storage_full" : "backpacksplus.not_storable"),true);
        }
    }
    /** effects: opens only the exact current worn bag for a living, non-spectating player outside another menu. */
    public static void open(ServerPlayer player, GearProtocol.Open request) {
        ItemStack bag=worn(player);
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem() || player.containerMenu!=player.inventoryMenu
                || bag.isEmpty() || !request.bag().equals(bag.get(BackpackItems.ID)) || request.revision()!=BagContents.revision(bag)) return;
        BackpackItem.open(player,bag,BagLocations.worn(player));
        observe(player);
    }
    /** effects: broadcasts a semantic action after its associated server operation succeeds. */
    public static void action(ServerPlayer player, ItemStack bag, GearAction kind, int mount, ItemStack before, ItemStack after) {
        Session state=player.getData(SESSION);
        state.action=new GearProtocol.Action(player.getId(),player.getUUID(),player.level().dimension().location(),++state.sequence,
                BagContents.identify(bag),kind,mount,player.level().getGameTime(),before,after);
        broadcast(player,state.action);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            observe(player);
            Session state=player.getData(SESSION);
            if (state.action!=null && player.level().getGameTime()-state.action.startedAt()>40) state.action=null;
        }
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            observe(target); Session state=target.getData(SESSION);
            GearProtocol.State snapshot=snapshot(target,state);
            if (listens(viewer,snapshot)) PacketDistributor.sendToPlayer(viewer,snapshot);
            if (state.action!=null && target.level().getGameTime()-state.action.startedAt()<=40 && listens(viewer,state.action))
                PacketDistributor.sendToPlayer(viewer,state.action);
        }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { refresh(event.getEntity()); }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer next && event.getOriginal() instanceof ServerPlayer previous) {
            // Vanilla reuses the entity ID on respawn. Keep message ordering continuous
            // so owner and observer cannot reject the new session's snapshots as stale.
            // Never copy equipment references, open-menu state or expired actions.
            next.getData(SESSION).sequence = previous.getData(SESSION).sequence;
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { refresh(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { refresh(event.getEntity()); }
    private static void refresh(net.minecraft.world.entity.player.Player entity) {
        if (entity instanceof ServerPlayer player) {
            Session state=player.getData(SESSION); state.revision=-1; state.action=null; observe(player);
        }
    }
}
