package com.swampd.superficialtrauma.common.qte;

import com.swampd.superficialtrauma.common.config.BalanceConfig;

/** Shared rules for detailed autopsy, skin grafts and pneumothorax repair. */
public final class MedicalTimingQte {
    public static final double CHANCE_PER_SECOND = 0.13D;
    public static final long ROLL_INTERVAL_TICKS = 20L;
    public static final long COOLDOWN_TICKS = 60L;
    public static final long FINAL_BUFFER_TICKS = 80L;
    public static final TimingQteDefinition DEFINITION = new TimingQteDefinition(
            10, 26, 0.28F, 0.68F, 0.06F, 0.18F, 8);
    public static final long PERFECT_REWARD_TICKS = 40L;
    public static final long FAILURE_PENALTY_TICKS = 100L;
    public static final long SURGERY_RETRY_TICKS = 5 * 20L;
    public static final long SURGERY_FAILURE_PENALTY_TICKS = 15 * 20L;

    private MedicalTimingQte() { }

    public static boolean enabled() { return BalanceConfig.value(BalanceConfig.QTE_ENABLED); }

    public static double chancePerSecond() {
        return enabled() ? BalanceConfig.number(BalanceConfig.QTE_CHANCE) : 0;
    }
    public static long cooldownTicks() { return BalanceConfig.secondsToTicks(BalanceConfig.QTE_COOLDOWN_SECONDS); }
    public static TimingQteDefinition definition() {
        return new TimingQteDefinition(DEFINITION.leadInTicks(),
                (int) BalanceConfig.secondsToTicks(BalanceConfig.QTE_SWEEP_SECONDS),
                DEFINITION.earliestPerfectStart(), DEFINITION.latestPerfectStart(), DEFINITION.perfectArcWidth(),
                DEFINITION.successArcWidth(), DEFINITION.serverResponseGraceTicks());
    }
    public static long finalBufferTicks() {
        // Preserve the baseline buffer; longer configured sweeps need enough action time to finish.
        return Math.max(FINAL_BUFFER_TICKS, definition().leadInTicks() + definition().sweepDurationTicks() + 40L);
    }

    public static long adjustedDeadline(long deadline, long now, TimingQteResult result) {
        if (result == TimingQteResult.PERFECT) {
            return Math.max(now, deadline - BalanceConfig.secondsToTicks(BalanceConfig.QTE_PERFECT_REWARD_SECONDS));
        }
        return result.failed() ? deadline + BalanceConfig.secondsToTicks(BalanceConfig.QTE_FAILURE_PENALTY_SECONDS) : deadline;
    }
}
