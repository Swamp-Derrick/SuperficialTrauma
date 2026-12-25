package com.swampd.superficialtrauma.common.damage;

/** Immediate blood feedback uses the injury AFTER armor routing, not the incoming weapon. */
public final class BloodImpactFeedback {
    private BloodImpactFeedback() { }

    public static boolean shouldShow(DamageKind routedKind, boolean bulletPenetrated, float finalDamage) {
        if (!Float.isFinite(finalDamage) || finalDamage <= 0 || routedKind == null) return false;
        return switch (routedKind) {
            case SHARP, PUNCTURE -> true;
            case CGM_LOW_VELOCITY, CGM_HIGH_VELOCITY, CGM_SHOTGUN,
                    TACZ_LOW_VELOCITY, TACZ_HIGH_VELOCITY, TACZ_SHOTGUN -> bulletPenetrated;
            default -> false;
        };
    }
}
