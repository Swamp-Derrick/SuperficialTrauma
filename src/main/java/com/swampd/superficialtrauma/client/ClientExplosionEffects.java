package com.swampd.superficialtrauma.client;

import net.minecraft.client.Minecraft;

/** Transient, recipient-only feedback. Login/respawn/world changes never replay it. */
public final class ClientExplosionEffects {
    private static final ExplosionFeedbackState STATE = new ExplosionFeedbackState();
    private static Object level, player;
    private ClientExplosionEffects() {}
    public static void trigger(float blurSeconds, boolean hearing) {
        tick();
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        STATE.trigger(blurSeconds, hearing, mc.level.getGameTime());
        if (hearing) {
            ClientVoicechatState.refreshHearing();
            ClientConcussionEffects.playTinnitus();
        }
    }
    public static void tick() {
        var mc = Minecraft.getInstance();
        if (level != mc.level || player != mc.player) {
            clear(); level = mc.level; player = mc.player;
        }
    }
    public static void frame(double seconds) { tick(); STATE.frame(seconds); }
    public static float pulse() { return STATE.pulse(); }
    public static float hearingStrength() {
        tick();
        var mc = Minecraft.getInstance();
        return mc.level == null || mc.player == null ? 0 : STATE.hearingStrength(mc.level.getGameTime());
    }
    public static void clear() { STATE.clear(); level = player = null; }
}
