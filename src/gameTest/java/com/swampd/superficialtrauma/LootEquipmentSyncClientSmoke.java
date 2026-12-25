package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.client.LootTargetScreen;
import com.swampd.superficialtrauma.common.body.CollapseReason;
import com.swampd.superficialtrauma.common.entity.CorpseEntity;
import com.swampd.superficialtrauma.common.entity.CorpseSnapshot;
import com.swampd.superficialtrauma.common.init.ModEntities;
import com.swampd.superficialtrauma.common.loot.LootTargetMenu;
import com.swampd.superficialtrauma.common.loot.LootingService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Real button packet and client inventory regression, never included in the shipped mod. */
public final class LootEquipmentSyncClientSmoke {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };
    private static final Item[] UPGRADES = {
            Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_HELMET
    };
    private static final Item[] OLD_ARMOR = {
            Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.IRON_HELMET
    };
    private static int ticks, stage, scenario;
    private static CorpseEntity corpse;
    private static CompletableFuture<Void> pending;

    public static void tick() {
        var mc = Minecraft.getInstance();
        if (++ticks > 1800) throw new AssertionError("Loot equipment sync smoke timed out");
        if (pending != null) {
            if (!pending.isDone()) return;
            pending.join();
            pending = null;
        }
        if (ticks < 60 || ticks % 30 != 0) return;
        switch (stage++) {
            case 0 -> pending = onServer(LootEquipmentSyncClientSmoke::prepare);
            case 1 -> pending = onServer(p -> check(LootingService.tryOpen(p, corpse), "Open actual loot menu"));
            case 2 -> {
                check(mc.screen instanceof LootTargetScreen, "Loot screen received from server");
                // Keep a real cursor stack during the replacement-armor scenario.
                if (scenario == 1) mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,
                        0, 0, ClickType.PICKUP, mc.player);
            }
            case 3 -> {
                check(mc.screen instanceof LootTargetScreen, "Loot menu remains active");
                var button = mc.screen.children().stream().filter(Button.class::isInstance)
                        .map(Button.class::cast).findFirst().orElseThrow();
                check(button.active, "One-click transfer button enabled");
                button.onPress(); // Same outgoing button packet as an actual click, no client-side equip.
            }
            case 4 -> pending = onServer(LootEquipmentSyncClientSmoke::assertServer);
            case 5 -> {
                assertClient(); // Must already be correct BEFORE closing loot or clicking any armor slot.
                if (scenario == 1) check(mc.player.containerMenu.getCarried().is(Items.EMERALD)
                        && mc.player.containerMenu.getCarried().getCount() == 3, "Inventory sync preserves active cursor");
                mc.player.closeContainer();
            }
            case 6 -> {
                mc.setScreen(new InventoryScreen(mc.player));
                assertClient();
                check(mc.player.containerMenu == mc.player.inventoryMenu, "Owner inventory is now active");
            }
            case 7 -> {
                assertClient();
                if (scenario == 1) check(mc.player.getInventory().countItem(Items.EMERALD) == 3,
                        "Closing menu returns cursor stack exactly once");
                mc.setScreen(null);
                pending = onServer(p -> corpse.discard());
                SuperficialTrauma.LOGGER.info("LOOT SYNC scenario {} PASSED", scenario);
                if (++scenario < 3) stage = 0;
            }
            case 8 -> {
                SuperficialTrauma.LOGGER.info("LOOT EQUIPMENT SYNC CLIENT SMOKE PASSED: empty slots, four replacements, "
                        + "components, full backpack, cursor, owner armor during loot and after opening inventory without slot clicks");
                mc.stop();
            }
        }
    }

    private static void prepare(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(.5, -60, .5);
        p.getInventory().clearContent();
        p.getInventory().setItem(40, new ItemStack(Items.SHIELD));
        if (scenario > 0) for (int i = 0; i < 4; i++) p.setItemSlot(SLOTS[i], new ItemStack(OLD_ARMOR[i]));
        if (scenario == 2) for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        p.inventoryMenu.broadcastFullState();
        corpse = ModEntities.CORPSE.get().create(p.serverLevel());
        corpse.initialize(new CorpseSnapshot(UUID.randomUUID(), "Loot sync fixture", "", "", p.level().getGameTime(),
                null, List.of(), null, CollapseReason.NONE, false, false), 1.5, -60, .5);
        for (int i = 0; i < 4; i++) corpse.setItem(36 + i, upgraded(i));
        corpse.setItem(9, new ItemStack(Items.EMERALD, 3));
        p.serverLevel().addFreshEntity(corpse);
    }

    private static ItemStack upgraded(int index) {
        var stack = new ItemStack(UPGRADES[index]);
        stack.setDamageValue(11 + index);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Loot armor " + index));
        return stack;
    }

    private static void assertServer(ServerPlayer p) {
        check(p.containerMenu instanceof LootTargetMenu, "Server is still in loot menu");
        for (int i = 0; i < 4; i++) {
            var expected = scenario == 2 ? new ItemStack(OLD_ARMOR[i]) : upgraded(i);
            check(ItemStack.matches(p.getItemBySlot(SLOTS[i]), expected), "Server equips expected armor " + i);
            check(corpse.getItem(36 + i).isEmpty() == (scenario != 2), "Corpse equipment conservation " + i);
            if (scenario == 1) check(p.getInventory().countItem(OLD_ARMOR[i]) == 1, "Old armor retained once " + i);
        }
        check(p.getOffhandItem().is(Items.SHIELD), "Unrelated offhand unchanged");
    }

    private static void assertClient() {
        var p = Minecraft.getInstance().player;
        for (int i = 0; i < 4; i++) {
            var expected = scenario == 2 ? new ItemStack(OLD_ARMOR[i]) : upgraded(i);
            check(ItemStack.matches(p.getItemBySlot(SLOTS[i]), expected),
                    "Owner client armor must update without equipment clicks: " + SLOTS[i] + ", got " + p.getItemBySlot(SLOTS[i]));
            check(ItemStack.matches(p.inventoryMenu.getSlot(8 - i).getItem(), expected), "Owner armor GUI slot " + i);
            if (scenario == 1) check(p.getInventory().countItem(OLD_ARMOR[i]) == 1, "Old armor visible in backpack once " + i);
        }
        check(p.getOffhandItem().is(Items.SHIELD), "Client offhand unchanged");
    }

    private static CompletableFuture<Void> onServer(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var done = new CompletableFuture<Void>();
        mc.getSingleplayerServer().execute(() -> {
            try {
                action.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id));
                done.complete(null);
            } catch (Throwable e) { done.completeExceptionally(e); }
        });
        return done;
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
