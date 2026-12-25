package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.client.ClientBodyState;
import com.swampd.superficialtrauma.common.body.*;
import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.*;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Real integrated server injury/snapshot and TACZ client events, kept out of the release jar. */
public final class TaczClientSmoke {
    private static int ticks, stage;
    private static CompletableFuture<Void> pending;
    public static void tick() throws Exception {
        var mc = Minecraft.getInstance();
        if (++ticks > 1600) throw new AssertionError("TACZ client smoke timed out");
        if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
        if (ticks < 80 || ticks % 40 != 0) return;
        switch (stage++) {
            case 0 -> pending = server(0);
            case 1 -> { checkEvents(false); pending = server(1); }
            case 2 -> {
                check(!ClientBodyState.snapshot().wounds().isEmpty(), "Real TACZ wound must reach client snapshot");
                check(ClientBodyState.snapshot().canAct(), "Nonfatal shot leaves client active");
                pending = server(2);
            }
            case 3 -> { checkEvents(true); pending = server(3); }
            case 4 -> {
                checkEvents(false);
                SuperficialTrauma.LOGGER.info("TACZ CLIENT SMOKE PASSED: actual damage/snapshot, visible gun, four active/downed/recovered action events");
                mc.stop();
            }
        }
    }
    private static CompletableFuture<Void> server(int action) {
        var mc = Minecraft.getInstance(); var id = mc.player.getUUID();
        var done = new CompletableFuture<Void>();
        mc.getSingleplayerServer().execute(() -> {
            try {
                var p = mc.getSingleplayerServer().getPlayerList().getPlayer(id);
                var body = BodyStateCapability.get(p).orElseThrow();
                if (action == 0) {
                    p.setGameMode(GameType.SURVIVAL);
                    p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); p.setHealth(200);
                    p.teleportTo(.5, -60, .5);
                    var field = net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                    field.setAccessible(true); field.setInt(p, 0);
                    var gun = new TaczCompatibilityGameTests.Shots(p.level(), p, "tacz:glock_17");
                    p.getInventory().setItem(p.getInventory().selected, gun.weapon);
                } else if (action == 1) new TaczCompatibilityGameTests.Shots(p.level(), p, "tacz:glock_17").fire(1.1, .5F);
                else if (action == 2) body.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, p.level().getGameTime());
                else { body.resetAllForDebug(); p.setHealth(200); }
                ModNetworking.syncBodyState(p); done.complete(null);
            } catch (Throwable e) { done.completeExceptionally(e); }
        });
        return done;
    }
    private static void checkEvents(boolean blocked) throws Exception {
        var p = Minecraft.getInstance().player;
        for (String name : List.of("GunShootEvent", "GunFireEvent", "GunReloadEvent", "GunMeleeEvent")) {
            var type = Class.forName("com.tacz.guns.api.event.common." + name);
            var event = (Event) type.getConstructor(LivingEntity.class, ItemStack.class, LogicalSide.class)
                    .newInstance(p, p.getMainHandItem(), LogicalSide.CLIENT);
            NeoForge.EVENT_BUS.post(event);
            check(((ICancellableEvent) event).isCanceled() == blocked, name + " client cancellation=" + blocked);
        }
    }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
