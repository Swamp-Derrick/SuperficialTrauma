package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.init.ModEntities;
import com.swampd.superficialtrauma.common.loot.LootTargetMenu;
import com.swampd.superficialtrauma.common.entity.CorpseEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LootEquipmentSyncGameTests {
    @GameTest(template = "migration_empty")
    public static void takeAllSynchronizesOwnerArmorWhileLootMenuIsOpen(GameTestHelper h) throws Exception {
        for (boolean replace : new boolean[]{false, true}) try (var f = new Fixture(h)) {
            var p = f.player;
            if (replace) p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            p.getInventory().setItem(40, new ItemStack(Items.SHIELD));
            p.inventoryMenu.broadcastFullState();
            var armor = new ItemStack(Items.DIAMOND_CHESTPLATE);
            armor.setDamageValue(17);
            armor.set(DataComponents.CUSTOM_NAME, Component.literal("Loot sync regression"));
            f.corpse.setItem(38, armor.copy());
            f.corpse.setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
            f.menu.setCarried(new ItemStack(Items.EMERALD, 2));
            f.packets.clear();

            h.assertTrue(f.menu.clickMenuButton(p, LootTargetMenu.TAKE_ALL_BUTTON_ID), "Take-all is accepted");
            h.assertTrue(p.containerMenu == f.menu, "Loot menu stays open while armor changes");
            h.assertTrue(ItemStack.matches(p.getItemBySlot(EquipmentSlot.CHEST), armor), "Actual equipped armor upgraded");
            // Container 0 full-content packets apply even when another menu is open;
            // its individual armor-slot packets are ignored by the vanilla client.
            var refreshes = f.packets.stream().filter(ClientboundContainerSetContentPacket.class::isInstance)
                    .map(ClientboundContainerSetContentPacket.class::cast).filter(packet -> packet.getContainerId() == 0).toList();
            h.assertTrue(refreshes.size() == 1, "Exactly one owner inventory refresh per successful batch");
            h.assertTrue(ItemStack.matches(refreshes.getFirst().getItems().get(6), armor), "Refresh includes armor components");
            h.assertTrue(refreshes.getFirst().getItems().get(45).is(Items.SHIELD), "Offhand preserved");
            h.assertTrue(f.menu.getCarried().getCount() == 2 && f.menu.getCarried().is(Items.EMERALD), "Active cursor untouched");
            h.assertTrue(p.getInventory().countItem(Items.IRON_CHESTPLATE) == (replace ? 1 : 0), "Old armor conserved");
            h.assertTrue(p.getInventory().countItem(Items.GOLD_INGOT) == 3 && f.corpse.isEmpty(), "Ordinary loot still transfers");
            f.packets.clear();
            f.menu.clickMenuButton(p, LootTargetMenu.TAKE_ALL_BUTTON_ID);
            f.menu.broadcastChanges();
            h.assertTrue(f.packets.stream().noneMatch(ClientboundContainerSetContentPacket.class::isInstance),
                    "Empty transfer / idle tick must not continuously resend full inventory");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void fullBackpackDoesNotLoseOrReplaceArmor(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            var p = f.player;
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            p.inventoryMenu.broadcastFullState();
            f.corpse.setItem(38, new ItemStack(Items.DIAMOND_CHESTPLATE));
            f.packets.clear();
            f.menu.clickMenuButton(p, LootTargetMenu.TAKE_ALL_BUTTON_ID);
            h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
                    && f.corpse.getItem(38).is(Items.DIAMOND_CHESTPLATE), "No upgrade without space to retain old armor");
            h.assertTrue(f.packets.stream().noneMatch(ClientboundContainerSetContentPacket.class::isInstance),
                    "No successful equipment change needs no extra inventory refresh");
        }
        h.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final ServerPlayer player;
        final CorpseEntity corpse;
        final LootTargetMenu menu;
        final List<Packet<?>> packets = new ArrayList<>();

        Fixture(GameTestHelper h) throws Exception {
            player = SeriousTraumaGameTests.victim(h);
            player.connection = new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND),
                    player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) { packets.add(packet); }
            };
            player.initInventoryMenu();
            corpse = ModEntities.CORPSE.get().create(h.getLevel());
            corpse.setPos(player.position());
            menu = new LootTargetMenu(1, player.getInventory(), corpse);
            player.containerMenu = menu;
        }

        @Override public void close() {
            player.containerMenu = player.inventoryMenu;
            corpse.discard();
            player.discard();
        }
    }
}
