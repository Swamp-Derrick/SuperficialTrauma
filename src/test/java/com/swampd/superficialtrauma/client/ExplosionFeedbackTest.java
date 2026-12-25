package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.audio.WorldHearingProfile;
import com.swampd.superficialtrauma.common.damage.ExplosionFeedback;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExplosionFeedbackTest {
    @Test void distanceIsInclusiveLinearAndBounded() {
        assertEquals(.8, ExplosionFeedback.blurSeconds(0), 1E-6);
        assertEquals(.45, ExplosionFeedback.blurSeconds(1.5), 1E-6);
        assertEquals(.1, ExplosionFeedback.blurSeconds(3), 1E-6);
        for (double d : new double[]{3.00001, -1, Double.NaN, Double.POSITIVE_INFINITY})
            assertEquals(0, ExplosionFeedback.blurSeconds(d));
    }
    @Test void damageThresholdIsStrict() {
        for (float damage : new float[]{0, -1, 7.9F, 8, Float.NaN, Float.POSITIVE_INFINITY})
            assertFalse(ExplosionFeedback.triggersHearing(damage));
        assertTrue(ExplosionFeedback.triggersHearing(8.0001F));
    }
    @Test void holdTenSecondsThenFadeFiveSecondsExactly() {
        assertEquals(0, ExplosionFeedback.hearingStrength(-1, 0));
        assertEquals(0, ExplosionFeedback.hearingStrength(100, 99));
        assertEquals(1, ExplosionFeedback.hearingStrength(100, 299));
        assertEquals(1, ExplosionFeedback.hearingStrength(100, 300));
        assertEquals(.5, ExplosionFeedback.hearingStrength(100, 350));
        assertEquals(.01, ExplosionFeedback.hearingStrength(100, 399), 1E-6);
        assertEquals(0, ExplosionFeedback.hearingStrength(100, 400));
    }
    @Test void fullScreenPulseExpiresAndIsFrameRateIndependent() {
        for (float duration : new float[]{.1F, .45F, .8F}) {
            for (int fps : new int[]{20, 60, 144}) {
                var state = new ExplosionFeedbackState(); state.trigger(duration, false, 0);
                state.frame(.3); assertEquals(1, state.pulse()); // First frame cannot swallow a short pulse.
                for (int i = 0; i < (int)(duration * fps * .4); i++) state.frame(1D/fps);
                assertEquals(1, state.pulse());
                for (int i = 0; i < (int)Math.ceil(duration * fps) + 1; i++) state.frame(1D/fps);
                assertEquals(0, state.pulse()); assertEquals(0, state.hearingStrength(0));
            }
        }
    }
    @Test void repeatedHitsRefreshWithoutStackingOrCuttingShort() {
        var state = new ExplosionFeedbackState(); state.trigger(.8F, true, 100); state.frame(0); state.frame(.1);
        state.trigger(.1F, false, 200); state.frame(0); state.frame(.2);
        assertTrue(state.pulse() > 0); assertEquals(.5, state.hearingStrength(350));
        state.trigger(0, true, 350); assertEquals(1, state.hearingStrength(550));
        assertEquals(0, state.hearingStrength(650));
        state.clear(); assertEquals(0, state.pulse()); assertEquals(0, state.hearingStrength(350));
    }
    @Test void pauseDoesNotAdvancePulseAndAudioUsesSameProfileWithoutStacking() {
        var state = new ExplosionFeedbackState(); state.trigger(.1F, true, 0); state.frame(0);
        for (int i = 0; i < 100; i++) state.frame(0);
        assertEquals(1, state.pulse()); assertEquals(1, state.hearingStrength(0));
        assertEquals(WorldHearingProfile.MUFFLED, WorldHearingProfile.CLEAR.withConcussion(state.hearingStrength(0)));
        assertEquals(WorldHearingProfile.ARREST, WorldHearingProfile.ARREST.withConcussion(1));
        assertEquals(WorldHearingProfile.MUFFLED, WorldHearingProfile.MUFFLED.withConcussion(.5F));
    }
}
