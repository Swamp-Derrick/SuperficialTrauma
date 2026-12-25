package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.client.*;
import com.swampd.superficialtrauma.client.audio.ClientWorldHearing;
import com.swampd.superficialtrauma.common.audio.WorldHearingProfile;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.voice.VoicechatStates;
import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.*;
import java.util.concurrent.CompletableFuture;

/** Actual server events/packets, GL pixel checks, native OpenAL, and installed SVC callbacks. */
@EventBusSubscriber(modid = SuperficialTrauma.MOD_ID, value = Dist.CLIENT)
public final class ExplosionFeedbackClientSmoke {
    private static int ticks, phase, waitUntil, tinnitusRequests, tinnitusDecoded, pixelPeaks;
    private static long hearingSeenAt;
    private static int audioReadyAfter = -1;
    private static boolean clearPixels;
    private static CompletableFuture<Void> pending;

    public static void tick() throws Exception {
        var mc = Minecraft.getInstance();
        if (++ticks > 1200) throw new AssertionError("Explosion feedback smoke timeout phase " + phase);
        if (ticks < 50) return;
        if (pending != null) { if (!pending.isDone()) return; pending.join(); pending = null; }
        if (ticks < waitUntil) return;
        int before = phase;
        switch (phase) {
            case 0 -> { mc.setScreen(new ProbeScreen()); WorldAudioClientSmoke.playProbes(); phase++; }
            case 1 -> {
                if (WorldAudioClientSmoke.probeCount() < 4) return;
                pending = WorldAudioClientSmoke.checkAudio(WorldHearingProfile.CLEAR, true); phase++;
            }
            case 2 -> {
                // Creative player: true explosion, zero health damage, still full-screen proximity flash.
                pending = server(p -> p.serverLevel().explode(null, p.getX(), p.getY(), p.getZ(), .1F, Level.ExplosionInteraction.NONE));
                phase++; waitUntil = ticks + 25;
            }
            case 3 -> {
                check(pixelPeaks >= 1 && clearPixels, "GPU full-screen flash then complete recovery");
                check(ClientExplosionEffects.hearingStrength() == 0 && tinnitusRequests == 0, "Nearby harmless blast cannot cause tinnitus");
                pending = server(p -> p.serverLevel().explode(null, p.getX() + 3, p.getY(), p.getZ(), .1F, Level.ExplosionInteraction.NONE));
                phase++; waitUntil = ticks + 10;
            }
            case 4 -> {
                check(pixelPeaks >= 2, "0.1s range-limit flash must actually be rendered");
                pending = server(p -> {
                    prepare(p); p.setAbsorptionAmount(10); p.hurt(p.damageSources().explosion(null, null), 18);
                }); phase++; waitUntil = ticks + 8;
            }
            case 5 -> {
                check(ClientExplosionEffects.hearingStrength() == 0 && tinnitusRequests == 0, "Exactly8 after absorption stays clear");
                pending = server(p -> { prepare(p); p.hurt(p.damageSources().explosion(null, null), 8.5F); });
                phase++;
            }
            case 6 -> {
                if (ClientExplosionEffects.hearingStrength() != 1 || tinnitusDecoded < 1) return;
                // Existing OpenAL channels update asynchronously on Minecraft's sound executor.
                if (audioReadyAfter < 0) { audioReadyAfter = ticks + 3; return; }
                if (ticks < audioReadyAfter) return;
                hearingSeenAt = mc.level.getGameTime();
                check(tinnitusRequests == 1, "One actual decoded tinnitus for qualifying damage");
                check(!ClientBodyState.snapshot().seriousTrauma().hasConcussion(), "Sensory event is not medical concussion");
                check(!VoicechatStates.client().downed() && !VoicechatStates.client().muted(), "Blast hearing impairment does not mute player");
                ConcussionFeedbackClientSmoke.audioHooks(true);
                Screen settings = (Screen)Class.forName("de.maxhenkel.voicechat.gui.VoiceChatSettingsScreen").getConstructor().newInstance();
                mc.setScreen(settings); check(mc.screen == settings, "SVC menu remains usable"); mc.setScreen(new ProbeScreen());
                pending = WorldAudioClientSmoke.checkAudio(WorldHearingProfile.MUFFLED, false); phase++;
            }
            case 7 -> {
                long age = mc.level.getGameTime() - hearingSeenAt;
                if (age < 185) return;
                check(ClientExplosionEffects.hearingStrength() == 1, "Full hearing filter at >9 seconds");
                pending = server(p -> check(!VoicechatSmokeChecks.microphoneCancelled(p.getUUID()), "Server microphone remains allowed"));
                phase++;
            }
            case 8 -> {
                long age = mc.level.getGameTime() - hearingSeenAt;
                if (age < 245) return;
                float amount = ClientExplosionEffects.hearingStrength();
                check(amount > .45F && amount < .6F, "Half strength around12.5s, 10s hold +5s linear fade");
                check(Math.abs(ClientWorldHearing.profile().gain() - (1 - .45F * amount)) < .015F, "World audio shares linear fade");
                check(Math.abs(VoicechatStates.clientConcussionHearing() - amount) < .02F, "SVC shares same fade strength");
                phase++;
            }
            case 9 -> {
                if (mc.level.getGameTime() - hearingSeenAt < 310) return;
                check(ClientExplosionEffects.hearingStrength() == 0 && ClientWorldHearing.profile().equals(WorldHearingProfile.CLEAR), "All sound filters clear after15s");
                ConcussionFeedbackClientSmoke.audioHooks(false);
                pending = WorldAudioClientSmoke.checkAudio(WorldHearingProfile.CLEAR, false); phase++;
            }
            case 10 -> {
                check(tinnitusRequests == 1 && tinnitusDecoded == 1, "No tinnitus restart on normal body-state syncs");
                check(ClientExplosionEffects.pulse() == 0, "No lingering blur");
                SuperficialTrauma.LOGGER.info("EXPLOSION FEEDBACK CLIENT SMOKE PASSED: true server proximity event, full-screen GL blur 0.8s/0.1s and recovery, final damage threshold, decoded tinnitus once, 10s hold/5s fade, native OpenAL UI/medical exemptions, installed SVC incoming filtering and unchanged microphone/menu permissions");
                mc.stop(); phase++;
            }
        }
        if (before != phase) SuperficialTrauma.LOGGER.info("Explosion feedback phase {} completed at tick {}", before, ticks);
    }
    private static void prepare(ServerPlayer p) throws Exception {
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        p.setGameMode(GameType.SURVIVAL);
        p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); p.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(1000);
        p.setHealth(1000); p.setAbsorptionAmount(0); p.invulnerableTime = 0;
        var field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); field.setAccessible(true); field.setInt(p, 0);
        BodyStateCapability.get(p).orElseThrow().resetAllForDebug();
    }
    @SubscribeEvent public static void sound(PlaySoundEvent e) {
        if (Boolean.getBoolean("superficialtrauma.explosionFeedbackSmoke") && e.getSound() != null
                && e.getSound().getLocation().toString().equals("superficialtrauma:tinnitus")) tinnitusRequests++;
    }
    @SubscribeEvent public static void stream(PlayStreamingSourceEvent e) {
        if (Boolean.getBoolean("superficialtrauma.explosionFeedbackSmoke")
                && e.getSound().getLocation().toString().equals("superficialtrauma:tinnitus")) tinnitusDecoded++;
    }
    private interface Action { void apply(ServerPlayer player) throws Exception; }
    private static CompletableFuture<Void> server(Action action) {
        var mc = Minecraft.getInstance(); var id = mc.player.getUUID(); var future = new CompletableFuture<Void>();
        mc.getSingleplayerServer().execute(() -> {
            try { var p = mc.getSingleplayerServer().getPlayerList().getPlayer(id); action.apply(p); ModNetworking.syncBodyState(p); future.complete(null); }
            catch (Throwable error) { future.completeExceptionally(error); }
        });
        return future;
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static final class ProbeScreen extends Screen {
        private boolean peakRecorded;
        ProbeScreen() { super(Component.literal("Explosion feedback visual probe")); }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
            for (int row = 0; row < height; row += 4) for (int col = 0; col < width; col += 4)
                graphics.fill(col, row, col + 4, row + 4, (row/4 + col/4) % 2 == 0 ? 0xFFEEEEEE : 0xFF222222);
            graphics.flush(); ClientConcussionEffects.render();
            float pulse = ClientExplosionEffects.pulse();
            if (pulse == 0) peakRecorded = false;
            boolean peak = pulse > .99 && !peakRecorded;
            boolean recovery = phase == 3 && pulse == 0 && pixelPeaks > 0 && !clearPixels;
            if (peak || recovery) {
                try (var pixels = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
                    int center = pixels.getPixelRGBA(pixels.getWidth()/2 + 2, pixels.getHeight()/2 + 2) & 255;
                    int corner = pixels.getPixelRGBA(8, pixels.getHeight()-8) & 255;
                    if (peak) {
                        check(center > 45 && center < 215 && corner > 45 && corner < 215, "Whole screen including center must really blur");
                        pixelPeaks++; peakRecorded = true;
                    } else {
                        check((center < 45 || center > 215) && (corner < 45 || corner > 215), "Whole screen must recover sharply");
                        clearPixels = true;
                    }
                    SuperficialTrauma.LOGGER.info("EXPLOSION BLUR PIXELS peak={} center={} corner={}", peak, center, corner);
                }
                Screenshot.grab(Minecraft.getInstance().gameDirectory, "explosion-feedback-" + (peak ? "peak-" + pixelPeaks : "clear") + ".png",
                        Minecraft.getInstance().getMainRenderTarget(), text -> {});
            }
            graphics.fill(10, 10, 350, 34, 0xFF142626);
            graphics.drawString(font, "Full-screen blast blur; GUI remains sharp", 16, 18, 0xFFFFFFFF);
        }
    }
}
