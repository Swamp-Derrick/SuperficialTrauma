package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.network.packet.ExplosionFeedbackS2CPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
import java.util.function.Consumer;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public class ExplosionFeedbackGameTests {
    @GameTest(template = "migration_empty")
    public static void realExplosionDistanceWithoutDamage(GameTestHelper h) throws Exception {
        for (double distance : new double[]{0, 1.5, 3, 3.001}) try (var f = new Fixture(h)) {
            var p = f.player;
            p.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(1000); p.setAbsorptionAmount(1000);
            var origin = p.position().add(distance, 0, 0);
            h.getLevel().explode(null, origin.x, origin.y, origin.z, .1F, Level.ExplosionInteraction.NONE);
            var blur = f.packets.stream().filter(packet -> packet.blurSeconds() > 0).toList();
            h.assertTrue(blur.size() == (distance <= 3 ? 1 : 0), "Proximity visual cutoff and single server packet");
            if (distance <= 3) h.assertTrue(Math.abs(blur.getFirst().blurSeconds() - (.8 - .7 * distance / 3)) < .00001,
                    "Real event computes linear distance duration");
            h.assertTrue(f.packets.stream().noneMatch(ExplosionFeedbackS2CPacket::hearing), "Absorbed blast cannot cause tinnitus");
            h.assertTrue(!BodyStateCapability.get(p).orElseThrow().seriousTrauma().hasConcussion(), "Feedback does not grant concussion");
        }
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void actualPostAbsorptionExplosionThreshold(GameTestHelper h) throws Exception {
        for (float damage : new float[]{8, 8.001F, 18, 18.01F}) try (var f = new Fixture(h)) {
            var p = f.player;
            if (damage >= 18) { p.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(10); p.setAbsorptionAmount(10); }
            p.hurt(p.damageSources().explosion(null, null), damage);
            boolean expected = damage == 8.001F || damage == 18.01F;
            h.assertTrue(f.packets.stream().filter(ExplosionFeedbackS2CPacket::hearing).count() == (expected ? 1 : 0),
                    "Hearing uses strict final damage >8 after absorption: " + damage);
            h.assertTrue(f.packets.stream().noneMatch(packet -> packet.blurSeconds() > 0), "Damage alone without an explosion location cannot invent nearby blur");
        }
        try (var f = new Fixture(h)) {
            f.player.hurt(f.player.damageSources().generic(), 30);
            h.assertTrue(f.packets.isEmpty(), "Non-explosion damage never grants explosion feedback");
        }
        for (float damage : new float[]{20, 30}) try (var f = new Fixture(h)) {
            var p = f.player;
            p.getAttribute(Attributes.ARMOR).setBaseValue(20);
            p.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(8);
            float before = p.getHealth();
            p.hurt(p.damageSources().explosion(null, null), damage);
            float actual = before - p.getHealth();
            h.assertTrue(actual < damage, "Armor genuinely mitigates the blast before feedback");
            h.assertTrue(f.packets.stream().filter(ExplosionFeedbackS2CPacket::hearing).count() == (actual > 8 ? 1 : 0),
                    "Raw damage above8 is insufficient when armor reduces final damage to8 or below");
        }
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void canceledExplosionDoesNotFlash(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            Consumer<ExplosionEvent.Start> cancel = e -> { if (e.getLevel() == h.getLevel()) e.setCanceled(true); };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ExplosionEvent.Start.class, cancel);
            try { var p = f.player; h.getLevel().explode(null, p.getX(), p.getY(), p.getZ(), 2, Level.ExplosionInteraction.NONE); }
            finally { NeoForge.EVENT_BUS.unregister(cancel); }
            h.assertTrue(f.packets.isEmpty(), "Canceled explosion has neither blur nor tinnitus");
        }
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void taczDirectDamageCannotBorrowBlastThreshold(GameTestHelper h) throws Exception {
        if (!ModList.get().isLoaded("tacz")) { h.succeed(); return; }
        for (float blastPower : new float[]{4, 20}) try (var f = new Fixture(h)) {
            var gun = new TaczCompatibilityGameTests.Shots(h, f.player, "tacz:rpg7");
            Entity rocket = gun.projectile(0);
            var power = rocket.getClass().getDeclaredField("explosionDamage"); power.setAccessible(true); power.setFloat(rocket, blastPower);
            gun.impact(rocket, 1.1);
            h.assertTrue(BodyStateCapability.get(f.player).orElseThrow().lastFinalDamage() > 20, "Real merged rocket total exceeds threshold in both cases");
            h.assertTrue(f.packets.stream().filter(ExplosionFeedbackS2CPacket::hearing).count() == (blastPower > 8 ? 1 : 0),
                    "TACZ tinnitus depends only on actual explosion portion, never direct20+blast4");
            h.assertTrue(f.packets.stream().filter(p -> p.blurSeconds() > 0).count() == 1, "TACZ native blast emits proximity flash exactly once");
        }
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void packetRoundTripClampsInvalidVisualDurations(GameTestHelper h) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            for (float duration : new float[]{.1F, .8F, -5, Float.NaN, 90}) {
                var packet = new ExplosionFeedbackS2CPacket(duration, true);
                ExplosionFeedbackS2CPacket.STREAM_CODEC.encode(buf, packet);
                var decoded = ExplosionFeedbackS2CPacket.STREAM_CODEC.decode(buf);
                h.assertTrue(decoded.equals(packet) && decoded.blurSeconds() >= 0 && decoded.blurSeconds() <= .8F,
                        "Bounded independent visual/audio feedback survives actual network codec");
            }
        } finally { buf.release(); }
        h.succeed();
    }
    private static final class Fixture implements AutoCloseable {
        final ServerPlayer player;
        final List<ExplosionFeedbackS2CPacket> packets = new ArrayList<>();
        Fixture(GameTestHelper h) throws Exception {
            player = SeriousTraumaGameTests.victim(h);
            player.connection = new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND),
                    player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) {
                    if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof ExplosionFeedbackS2CPacket feedback)
                        packets.add(feedback);
                }
            };
            h.getLevel().addNewPlayer(player);
        }
        @Override public void close() { player.discard(); }
    }
}
