package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.damage.ExplosionFeedback;

/** Frame-clock blur and game-clock hearing, independent of persistent concussion. */
public final class ExplosionFeedbackState {
    private double duration, remaining;
    private boolean firstFrame;
    private long hearingStartedAt = -1;
    public void trigger(float seconds, boolean hearing, long now) {
        if (Float.isFinite(seconds) && seconds > 0) {
            // A weaker nearby explosion must not cut a stronger ongoing flash short.
            duration = remaining = Math.max(remaining, Math.min(ExplosionFeedback.MAX_BLUR_SECONDS, seconds));
            firstFrame = true;
        }
        if (hearing && now >= 0) hearingStartedAt = now;
    }
    public void frame(double seconds) {
        // Ensure even a 0.1s pulse gets its first visible frame after a slow frame/packet arrival.
        if (firstFrame) { firstFrame = false; return; }
        if (Double.isFinite(seconds)) remaining = Math.max(0, remaining - Math.max(0, seconds));
    }
    public float pulse() {
        return duration <= 0 ? 0 : (float) Math.clamp(remaining / (duration * .4), 0, 1);
    }
    public float hearingStrength(long now) { return ExplosionFeedback.hearingStrength(hearingStartedAt, now); }
    public void clear() { duration = remaining = 0; firstFrame = false; hearingStartedAt = -1; }
}
