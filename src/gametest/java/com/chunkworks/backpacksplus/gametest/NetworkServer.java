/* Copyright (C) 2026 Rusty Shackleford and nfx. SPDX-License-Identifier: AGPL-3.0-or-later */
package com.chunkworks.backpacksplus.gametest;

import com.chunkworks.backpacksplus.*;
import com.chunkworks.quickslot.Slot;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Dedicated test server fixtures. All tested user exchanges still arrive over normal mod packets. */
@EventBusSubscriber(modid="backpacksplus_gametest")
public final class NetworkServer {
    private NetworkServer() {}
    private static int ticks;
    /** The vehicle helper links against Vanilla Wheels, a compile-only dependency: touch it only when the mod is on. */
    private static final boolean WHEELS=net.neoforged.fml.ModList.get().isLoaded("vanillawheels");
    private static int completed=NetworkFiles.initialSequence("server");
    private static String error="";
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!NetworkFiles.ENABLED || ++ticks%5!=0) return;
        var server=event.getServer();
        try {
            var command=NetworkFiles.read("server-command");
            if (NetworkFiles.sequence(command)>completed) {
                completed=NetworkFiles.sequence(command); error=""; String op=command.get("op").getAsString();
                if (op.equals("quit")) { server.halt(false); return; }
                var p=server.getPlayerList().getPlayerByName(command.has("target") ? command.get("target").getAsString() : "QuickDriver");
                if (p==null) throw new IllegalStateException("Target not connected");
                switch (op) {
                    case "release" -> ReleaseNetwork.execute(p,command);
                    case "wheels" -> { if (!WHEELS) throw new IllegalStateException("Vanilla Wheels is not loaded"); WheelsNetwork.execute(p,command); }
                    case "life" -> LifecycleNetwork.execute(p,command);
                    case "curiosPrepare" -> CuriosNetwork.prepare(p,command);
                    case "curiosControl" -> CuriosNetwork.control(p,command);
                    case "darkRoom" -> LightingScene.setup(p);
                    case "water" -> LightingScene.water(p,command.get("wet").getAsBoolean());
                    case "cell" -> BagInventory.bind(p,BagLocations.worn(p)).setItem(command.get("slot").getAsInt(),new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(command.get("item").getAsString()))));
                    case "pocketBag" -> { var bag=p.getInventory().getItem(38);p.getInventory().setItem(38,ItemStack.EMPTY);p.getInventory().setItem(9,bag); }
                    case "unPocketBag" -> { var bag=p.getInventory().getItem(9);p.getInventory().setItem(9,ItemStack.EMPTY);p.getInventory().setItem(38,bag); }
                    case "craftSetup" -> CraftingNetwork.setup(p,command);
                    case "craftFill" -> CraftingNetwork.fill(p);
                    case "creativeRace" -> CreativeRaceNetwork.setup(p);
                    case "seed" -> {
                        p.closeContainer(); p.stopRiding();
                        if(net.neoforged.fml.ModList.get().isLoaded("curios"))CuriosNetwork.clear(p); p.getInventory().clearContent(); p.getInventory().selected=0;
                        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
                        p.setGameMode(GameType.SURVIVAL); p.setHealth(20); p.getFoodData().setFoodLevel(20);
                        ItemStack bag=new ItemStack(BackpackItems.EXPEDITION.get()); p.getInventory().setItem(38,bag);
                        var inventory=BagInventory.bind(p,38);
                        inventory.setItem(36,new ItemStack(Items.DIAMOND_PICKAXE)); inventory.setItem(37,new ItemStack(Items.DIAMOND_SWORD));
                        inventory.setItem(38,new ItemStack(Items.APPLE,12)); inventory.setItem(39,new ItemStack(Items.TORCH,32));
                        inventory.setItem(0,new ItemStack(Items.BREAD,8));
                        Slot.replace(p,new ItemStack(Items.SHEARS)); p.getInventory().setItem(0,new ItemStack(Items.DIAMOND_AXE));
                        p.getInventory().setItem(1,new ItemStack(Items.FURNACE,16)); p.getInventory().setItem(2,new ItemStack(Items.SHULKER_BOX));
                        for (int x=-7;x<=7;x++) for (int z=-7;z<=7;z++) p.serverLevel().setBlock(new BlockPos(x,70,z),Blocks.STONE.defaultBlockState(),3);
                        p.teleportTo(p.serverLevel(),0,71,0,0,0); p.serverLevel().setDayTime(6000);
                        server.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                        server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
                    }
                    case "wear" -> {
                        // A worn bag of the named tier with a few stacks and its mounts filled, for the inventory-screen captures.
                        var tier=com.chunkworks.backpacksplus.domain.BackpackTier.valueOf(command.get("tier").getAsString().toUpperCase(java.util.Locale.ROOT));
                        var item=switch (tier) { case BASIC -> BackpackItems.BASIC; case REINFORCED -> BackpackItems.REINFORCED; case EXPEDITION -> BackpackItems.EXPEDITION; };
                        p.closeContainer(); p.getInventory().setItem(38,new ItemStack(item.get()));
                        var inv=BagInventory.bind(p,38);
                        ItemStack[] samples={new ItemStack(Items.BREAD,8),new ItemStack(Items.TORCH,32),new ItemStack(Items.COBBLESTONE,64),new ItemStack(Items.OAK_LOG,12),new ItemStack(Items.IRON_INGOT,5)};
                        for (int i=0;i<samples.length&&i<tier.storageSlots();i++) inv.setItem(i,samples[i]);
                        ItemStack[] longs={new ItemStack(Items.DIAMOND_PICKAXE),new ItemStack(Items.DIAMOND_SWORD)}, smalls={new ItemStack(Items.APPLE,12),new ItemStack(Items.TORCH,16)};
                        int l=0,s=0;
                        for (int i=0;i<tier.mounts().size();i++) inv.setItem(tier.mountSlot(i),tier.mounts().get(i)==com.chunkworks.backpacksplus.domain.BackpackTier.Mount.LONG ? longs[l++] : smalls[s++]);
                    }
                    case "chest" -> {
                        // A chest (or, with "double", two side by side) at the player's feet with a few stacks, opened for them: the chest-screen captures (D-0030).
                        boolean pair=command.has("double") && command.get("double").getAsBoolean();
                        p.closeContainer();
                        // Facing north, a LEFT half joins the RIGHT half east of it.
                        BlockPos at=p.blockPosition().offset(2,0,0), next=at.east();
                        p.serverLevel().setBlock(at,Blocks.AIR.defaultBlockState(),3); p.serverLevel().setBlock(next,Blocks.AIR.defaultBlockState(),3);
                        var state=Blocks.CHEST.defaultBlockState();
                        if (pair) {
                            p.serverLevel().setBlock(at,state.setValue(net.minecraft.world.level.block.ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.LEFT),3);
                            p.serverLevel().setBlock(next,state.setValue(net.minecraft.world.level.block.ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.RIGHT),3);
                        } else p.serverLevel().setBlock(at,state,3);
                        var box=(net.minecraft.world.level.block.entity.ChestBlockEntity)p.serverLevel().getBlockEntity(at);
                        box.clearContent();
                        ItemStack[] samples={new ItemStack(Items.OAK_PLANKS,64),new ItemStack(Items.COAL,23),new ItemStack(Items.WHEAT,17),new ItemStack(Items.IRON_INGOT,9),new ItemStack(Items.GOLDEN_APPLE,2)};
                        for (int i=0;i<samples.length;i++) box.setItem(i*2,samples[i]);
                        var menu=p.serverLevel().getBlockState(at).getMenuProvider(p.serverLevel(),at);
                        p.openMenu(menu);
                    }
                    case "table" -> {
                        // A crafting table two blocks east, opened for the player: the table captures (D-0033).
                        p.closeContainer();
                        BlockPos at=p.blockPosition().offset(2,0,0);
                        p.serverLevel().setBlock(at,Blocks.CRAFTING_TABLE.defaultBlockState(),3);
                        p.openMenu(p.serverLevel().getBlockState(at).getMenuProvider(p.serverLevel(),at));
                    }
                    case "block" -> {
                        // Any block's screen (D-0038): the block two east, a few stacks in it if it has room, opened for the player.
                        p.closeContainer();
                        BlockPos at=p.blockPosition().offset(2,0,0);
                        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(command.get("id").getAsString()));
                        p.serverLevel().setBlock(at,Blocks.AIR.defaultBlockState(),3);
                        p.serverLevel().setBlock(at,block.defaultBlockState(),3);
                        var be=p.serverLevel().getBlockEntity(at);
                        if (be instanceof net.minecraft.world.Container box && box.getContainerSize() >= 3) { box.clearContent(); box.setItem(0,new ItemStack(Items.COAL,12)); box.setItem(box.getContainerSize()-1,new ItemStack(Items.IRON_INGOT,5)); }
                        var provider=be instanceof net.minecraft.world.MenuProvider mp ? mp : p.serverLevel().getBlockState(at).getMenuProvider(p.serverLevel(),at);
                        p.openMenu(provider);
                    }
                    case "trader" -> {
                        // A farmer's trades opened for the player (D-0038).
                        p.closeContainer();
                        var villager=new net.minecraft.world.entity.npc.Villager(net.minecraft.world.entity.EntityType.VILLAGER,p.serverLevel());
                        villager.setVillagerData(villager.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER).setLevel(2));
                        villager.moveTo(p.getX()+2,p.getY(),p.getZ());
                        villager.setNoAi(true);
                        p.serverLevel().addFreshEntity(villager);
                        villager.getOffers();
                        villager.setTradingPlayer(p);
                        villager.openTradingScreen(p,villager.getDisplayName(),villager.getVillagerData().getLevel());
                    }
                    case "guard" -> {
                        // Guard Villagers' guard inventory, when that mod is loaded (D-0038's centring mods): a guard summoned and its screen opened.
                        p.closeContainer();
                        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("guardvillagers:guard"));
                        var guard=type.create(p.serverLevel());
                        guard.moveTo(p.getX()+2,p.getY(),p.getZ());
                        if (guard instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
                        p.serverLevel().addFreshEntity(guard);
                        try { guard.getClass().getMethod("openGui",net.minecraft.server.level.ServerPlayer.class).invoke(guard,p); }
                        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
                    }
                    case "horse" -> {
                        // A tamed, saddled donkey with a chest, its inventory opened for the player (D-0038).
                        p.closeContainer();
                        var donkey=new net.minecraft.world.entity.animal.horse.Donkey(net.minecraft.world.entity.EntityType.DONKEY,p.serverLevel());
                        donkey.moveTo(p.getX()+2,p.getY(),p.getZ());
                        donkey.setNoAi(true);
                        donkey.setTamed(true);
                        donkey.setChest(true);
                        p.serverLevel().addFreshEntity(donkey);
                        donkey.openCustomInventoryScreen(p);
                    }
                    case "holdBag" -> { var bag=p.getInventory().getItem(38); p.getInventory().setItem(38,ItemStack.EMPTY); p.getInventory().setItem(0,bag); }
                    case "wearBag" -> { var bag=p.getInventory().getItem(0); p.getInventory().setItem(0,ItemStack.EMPTY); p.getInventory().setItem(38,bag); }
                    case "quick" -> Slot.replace(p,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(command.get("item").getAsString())),command.has("count") ? command.get("count").getAsInt() : 1));
                    case "held" -> p.getInventory().setItem(p.getInventory().selected,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(command.get("item").getAsString())),command.has("count") ? command.get("count").getAsInt() : 1));
                    case "full" -> { var inv=BagInventory.bind(p,BagLocations.worn(p)); for (int i=0;i<BagContents.tier(GearSync.worn(p)).storageSlots();i++) inv.setItem(i,new ItemStack(Items.STONE,64)); }
                    case "mounts" -> {
                        var bag=GearSync.worn(p); var inv=BagInventory.bind(p,BagLocations.worn(p)); var tier=BagContents.tier(bag);
                        var mounts=command.getAsJsonArray("items");
                        if (mounts.size()!=tier.mounts().size()) throw new IllegalArgumentException("Wrong mount count");
                        for (int i=0;i<mounts.size();i++) {
                            var id=ResourceLocation.parse(mounts.get(i).getAsString());
                            if (!BuiltInRegistries.ITEM.containsKey(id)) throw new IllegalArgumentException("Unknown item "+id);
                            inv.setItem(tier.mountSlot(i),new ItemStack(BuiltInRegistries.ITEM.get(id)));
                        }
                        Slot.replace(p,ItemStack.EMPTY); p.getInventory().setItem(p.getInventory().selected,ItemStack.EMPTY);
                    }
                    case "position" -> p.teleportTo(p.serverLevel(),command.get("x").getAsDouble(),command.has("y") ? command.get("y").getAsDouble() : 71,command.get("z").getAsDouble(),0,0);
                    case "save" -> server.getPlayerList().saveAll();
                    case "gamemode" -> p.setGameMode(GameType.byName(command.get("mode").getAsString()));
                    default -> throw new IllegalArgumentException("Unknown operation "+op);
                }
                p.containerMenu.broadcastChanges(); p.inventoryMenu.broadcastChanges();
            }
        } catch (Exception failure) { error=failure.toString(); LogUtils.getLogger().error("Backpack fixture failed",failure); }
        JsonObject state=new JsonObject(); state.addProperty("seq",completed); state.addProperty("tick",ticks); state.addProperty("error",error);
        JsonObject players=new JsonObject(); for (var p : server.getPlayerList().getPlayers()) players.add(p.getGameProfile().getName(),NetworkFiles.player(p)); state.add("players",players);
        var vehicles=new com.google.gson.JsonArray();if(WHEELS)for(var entity:server.overworld().getAllEntities()){
            var vehicle=WheelsNetwork.describe(entity);if(vehicle!=null)vehicles.add(vehicle);
        }state.add("vehicles",vehicles);
        var actor=server.getPlayerList().getPlayerByName("QuickDriver");
        if(actor!=null && net.neoforged.fml.ModList.get().isLoaded("curios"))state.add("lifecycle",LifecycleNetwork.observe(actor));
        try { NetworkFiles.write("server-state",state); } catch (Exception failure) { LogUtils.getLogger().error("Backpack evidence failed",failure); }
    }
}
