package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.body.BodyLifeState;

/** One rolling strip per open health screen. Rendering only reads the recorded columns. */
final class ElectrocardiogramTrace {
    private final float[] history;
    private int next;
    private boolean initialized;
    private int beatTick;
    private int period;
    private long fibrillationTick;

    ElectrocardiogramTrace(int capacity) {
        history = new float[capacity];
    }

    boolean initialized() {
        return initialized;
    }

    void tick(BodyLifeState life, int level) {
        // Populate the monitor on first contact only. A new snapshot is not a new patient.
        int columns = initialized ? 1 : history.length;
        initialized = true;
        for (int i = 0; i < columns; i++) {
            history[next] = switch (life) {
                case CARDIAC_ARREST, BRAIN_DEAD, VENTRICULAR_FIBRILLATION -> {
                    period = 0;
                    yield life == BodyLifeState.VENTRICULAR_FIBRILLATION ? fibrillationSample(fibrillationTick++) : 0.0F;
                }
                default -> nextBeat(level);
            };
            next = (next + 1) % history.length;
        }
    }

    /** Age zero is the newest sample at the right edge of the monitor. */
    float sample(int age) {
        return history[(next + history.length - 1 - age) % history.length];
    }

    private float nextBeat(int level) {
        int ticks = level > 0 ? ClientHeartRateSounds.heartbeatIntervalTicks(level) : 28 - level * 8;
        if (period != ticks) {
            // Carry the current beat through a rate change instead of starting another beat.
            beatTick = period == 0 ? 0 : beatTick * ticks / period;
            period = ticks;
        }
        // Align the R peak to an integer column even for short beats.
        float phase = 0.37F + (beatTick - Math.round(0.37F * ticks)) / (float) ticks;
        beatTick = (beatTick + 1) % ticks;
        return heartbeatSample(phase) * (level > 0 ? 0.9F : 1.0F);
    }

    private static float fibrillationSample(long t) {
        return (float) (Math.sin(t * 0.51D) * 0.42D
                + Math.sin(t * 1.19D + 0.8D) * 0.27D
                + Math.sin(t * 2.03D + 1.7D) * 0.18D);
    }

    private static float heartbeatSample(float phase) {
        if (phase < 0.12F) {
            return 0.0F;
        }
        if (phase < 0.20F) {
            return (float) Math.sin((phase - 0.12F) / 0.08F * Math.PI) * 0.16F;
        }
        if (phase < 0.30F) {
            return 0.0F;
        }
        if (phase < 0.34F) {
            return -((phase - 0.30F) / 0.04F) * 0.22F;
        }
        if (phase < 0.37F) {
            return -0.22F + ((phase - 0.34F) / 0.03F) * 1.22F;
        }
        if (phase < 0.41F) {
            return 1.0F - ((phase - 0.37F) / 0.04F) * 1.46F;
        }
        if (phase < 0.47F) {
            return -0.46F + ((phase - 0.41F) / 0.06F) * 0.46F;
        }
        if (phase < 0.62F) {
            return 0.0F;
        }
        if (phase < 0.78F) {
            return (float) Math.sin((phase - 0.62F) / 0.16F * Math.PI) * 0.28F;
        }
        return 0.0F;
    }
}
