package com.swampd.superficialtrauma.common.damage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class BloodImpactFeedbackTest {
    @ParameterizedTest @EnumSource(DamageKind.class)
    void onlyCuttingPiercingAndPenetratingBullets(DamageKind kind) {
        boolean expected = switch (kind) {
            case SHARP, PUNCTURE, CGM_LOW_VELOCITY, CGM_HIGH_VELOCITY, CGM_SHOTGUN,
                    TACZ_LOW_VELOCITY, TACZ_HIGH_VELOCITY, TACZ_SHOTGUN -> true;
            default -> false;
        };
        assertEquals(expected, BloodImpactFeedback.shouldShow(kind, true, 2));
        assertEquals(kind == DamageKind.SHARP || kind == DamageKind.PUNCTURE,
                BloodImpactFeedback.shouldShow(kind, false, 2));
    }

    @Test void armorStoppedRoutesAndInvalidDamageNeverShow() {
        assertFalse(BloodImpactFeedback.shouldShow(DamageClassification.blunt("sharp_stopped_by_armor").kind(), false, 4));
        assertFalse(BloodImpactFeedback.shouldShow(DamageClassification.deferred("projectile_stopped_by_armor").kind(), false, 4));
        for (float damage : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            assertFalse(BloodImpactFeedback.shouldShow(DamageKind.PUNCTURE, true, damage));
        }
        assertFalse(BloodImpactFeedback.shouldShow(null, true, 2));
        assertTrue(BloodImpactFeedback.shouldShow(DamageKind.PUNCTURE, false, .1F),
                "Feedback must not depend on reaching the wound-generation threshold");
    }
}
