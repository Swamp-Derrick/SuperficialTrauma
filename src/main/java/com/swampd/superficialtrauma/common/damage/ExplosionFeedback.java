package com.swampd.superficialtrauma.common.damage;

/** Sensory feedback only; never creates concussion or modifies damage/medical state. */
public final class ExplosionFeedback {
    public static final double BLUR_RANGE = 3;
    public static final float MIN_BLUR_SECONDS = .1F, MAX_BLUR_SECONDS = .8F;
    public static final float HEARING_DAMAGE_THRESHOLD = 8;
    public static final long HEARING_FULL_TICKS = 200, HEARING_END_TICKS = 300;
    private ExplosionFeedback() {}

    public static float blurSeconds(double distance) {
        if (!Double.isFinite(distance) || distance < 0 || distance > BLUR_RANGE) return 0;
        return (float) (MAX_BLUR_SECONDS - (MAX_BLUR_SECONDS - MIN_BLUR_SECONDS) * distance / BLUR_RANGE);
    }
    public static boolean triggersHearing(float finalExplosionDamage) {
        return Float.isFinite(finalExplosionDamage) && finalExplosionDamage > HEARING_DAMAGE_THRESHOLD;
    }
    public static float hearingStrength(long startedAt, long now) {
        if (startedAt < 0 || now < startedAt) return 0;
        long age = now - startedAt;
        if (age < HEARING_FULL_TICKS) return 1;
        if (age >= HEARING_END_TICKS) return 0;
        return (HEARING_END_TICKS - age) / (float) (HEARING_END_TICKS - HEARING_FULL_TICKS);
    }
}
