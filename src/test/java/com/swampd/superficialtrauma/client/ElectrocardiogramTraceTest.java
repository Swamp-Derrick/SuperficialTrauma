package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.body.BodyLifeState;
import org.junit.jupiter.api.Test;

import static com.swampd.superficialtrauma.common.body.BodyLifeState.*;
import static org.junit.jupiter.api.Assertions.*;

class ElectrocardiogramTraceTest {
    private static final int WIDTH = 111;

    @Test void rhythmAndRateChangesOnlyAffectNewColumnsEvenAcrossWraps() {
        var trace = new ElectrocardiogramTrace(WIDTH);
        trace.tick(ACTIVE, 0);
        var before = new float[WIDTH];
        var rhythms = new BodyLifeState[]{ACTIVE, INCAPACITATED, CARDIAC_ARREST,
                VENTRICULAR_FIBRILLATION, AWAKENING, BRAIN_DEAD, ACTIVE};
        for (var rhythm : rhythms) {
            for (int tick = 0; tick < 50; tick++) {
                for (int age = 0; age < WIDTH; age++) before[age] = trace.sample(age);
                trace.tick(rhythm, tick / 8 - 3);
                for (int age = 1; age < WIDTH; age++) assertEquals(before[age - 1], trace.sample(age));
                if (rhythm == CARDIAC_ARREST || rhythm == BRAIN_DEAD) assertEquals(0.0F, trace.sample(0));
            }
        }
    }

    @Test void arrestGraduallyReplacesTheStripAndRecoveryOnlyStartsAtTheLiveEdge() {
        var trace = new ElectrocardiogramTrace(WIDTH);
        trace.tick(ACTIVE, 0);
        for (int i = 0; i < 30; i++) trace.tick(CARDIAC_ARREST, 3);
        for (int age = 0; age < 30; age++) assertEquals(0.0F, trace.sample(age));
        assertEquals(1.0F, peak(trace, 30, WIDTH));
        for (int i = 30; i < WIDTH; i++) trace.tick(CARDIAC_ARREST, -2);
        assertEquals(0.0F, peak(trace, 0, WIDTH));
        for (int i = 0; i < 28; i++) trace.tick(AWAKENING, 0);
        assertEquals(1.0F, peak(trace, 0, 28));
        assertEquals(0.0F, peak(trace, 28, WIDTH));
    }

    @Test void ratesKeepStablePeakHeightsAndFasterLevelsShortenIntervals() {
        int previous = Integer.MAX_VALUE;
        for (int level = -3; level <= 3; level++) {
            var trace = new ElectrocardiogramTrace(WIDTH);
            int lastPeak = -1;
            int period = 0;
            for (int t = 0; t < 240; t++) {
                trace.tick(ACTIVE, level);
                float value = trace.sample(0);
                if (value < 0.8F) continue;
                assertEquals(level > 0 ? 0.9F : 1.0F, value);
                if (lastPeak >= 0) {
                    if (period == 0) period = t - lastPeak;
                    assertEquals(period, t - lastPeak);
                }
                lastPeak = t;
            }
            assertTrue(period > 0 && period < previous);
            previous = period;
        }
    }

    @Test void freshMonitorsDoNotSharePatientHistoryOrMissFibrillation() {
        var first = new ElectrocardiogramTrace(WIDTH);
        var second = new ElectrocardiogramTrace(WIDTH);
        first.tick(VENTRICULAR_FIBRILLATION, 3);
        second.tick(CARDIAC_ARREST, 3);
        assertTrue(peak(first, 0, WIDTH) > 0.5F);
        assertEquals(0.0F, peak(second, 0, WIDTH));
        float latest = first.sample(0);
        first.tick(VENTRICULAR_FIBRILLATION, -3);
        assertEquals(latest, first.sample(1));
        assertNotEquals(latest, first.sample(0));
    }

    private static float peak(ElectrocardiogramTrace trace, int from, int to) {
        float maximum = 0;
        for (int age = from; age < to; age++) maximum = Math.max(maximum, Math.abs(trace.sample(age)));
        return maximum;
    }
}
