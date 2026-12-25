package com.swampd.superficialtrauma.common.config;

import com.swampd.superficialtrauma.common.body.BodyState;
import com.swampd.superficialtrauma.common.body.CollapseReason;
import com.swampd.superficialtrauma.common.qte.MedicalTimingQte;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-authoritative tuning. Constants at the calculation sites remain the 1x design values. */
public final class BalanceConfig {
    public enum HealthThresholdMode { MAX_HEALTH_RATIO, ABSOLUTE }

    public static final String FILE_NAME = "superficialtrauma-balance-server.toml";
    public static final long MAX_DAMAGE_WINDOW_TICKS = 3600L * 20L;
    private static final double REFERENCE_MAX_HEALTH = 20;
    private static final double BASE_LOW_AWAKENING_HEALTH = 5;
    private static final double BASE_HIGH_AWAKENING_HEALTH = 10;
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue TRAUMA, TRAUMATIC_PAIN, BLEEDING, HEALING,
            TREATMENT_TIME, DOWNED_TIME, DOWNED_DAMAGE;
    public static final ModConfigSpec.DoubleValue DAMAGE_WINDOW_SECONDS;
    public static final ModConfigSpec.EnumValue<HealthThresholdMode> HEALTH_MODE;
    public static final ModConfigSpec.DoubleValue LOW_HEALTH_POINTS, HIGH_HEALTH_POINTS,
            LOW_HEALTH_FRACTION, HIGH_HEALTH_FRACTION;
    public static final ModConfigSpec.DoubleValue LOW_VELOCITY_POWER, HIGH_VELOCITY_POWER,
            SHOTGUN_CLOSE_POWER, SHOTGUN_FAR_POWER, SHOTGUN_CLOSE_DISTANCE,
            ARROW_POWER, TRIDENT_POWER, OTHER_PROJECTILE_POWER, MELEE_POWER_FACTOR, STRONG_ARMOR_RATING;
    public static final ModConfigSpec.DoubleValue HEAD_DEATH_DAMAGE, HEAD_DEATH_CHANCE;
    public static final ModConfigSpec.BooleanValue QTE_ENABLED;
    public static final ModConfigSpec.DoubleValue QTE_CHANCE, QTE_SWEEP_SECONDS, QTE_COOLDOWN_SECONDS,
            QTE_PERFECT_REWARD_SECONDS, QTE_FAILURE_PENALTY_SECONDS;

    static {
        var b = new ModConfigSpec.Builder();
        b.comment("Balance settings: server authoritative and synchronized to clients.",
                "Stop/restart the server (or reopen a single-player world) after editing.",
                "All multipliers default to 1. Base values in code remain the design baseline.",
                "Existing saved deadlines are preserved; newly started windows/actions/phases use new durations.")
                .push("multipliers");
        TRAUMA = number(b, "traumaAccumulation", 1, 0.01, 100,
                "Damage used for wound severity and head/chest accumulation thresholds ONLY. Not HP, pain, penetration or forensic damage.");
        TRAUMATIC_PAIN = number(b, "traumaticPain", 1, 0, 100,
                "Base pain added by injuries. Not wound pain tags, pain recovery or analgesic potency.");
        BLEEDING = number(b, "bleedingDamage", 1, 0, 100,
                "Damage per wound bleeding pulse. Does not change bleeding levels or pulse intervals. Zero disables blood loss.");
        HEALING = number(b, "woundRecoverySpeed", 1, 0, 100,
                "Continuous H reduction, including coverings/ice/grafts. Floors and alcohol pauses still apply. Not instant ice treatment.");
        TREATMENT_TIME = number(b, "treatmentDuration", 1, 0.01, 100,
                "Timed wound treatment/removal, oral/injection administration, autopsy and defibrillator charging.",
                "Not drug lifetime, infusion (instant setup and timed delivery), CPR/breathing cadence, QTE timing, recipes or item consumption.");
        DOWNED_TIME = number(b, "downedPhaseDuration", 1, 0.01, 100,
                "Oxygen lifetime, cardiac arrest, ventricular fibrillation, awakening and awakening retry delay.",
                "Oxygen restored by breathing/CPR uses the same time scale. Not awake stress/protection or damage time-loss.");
        DOWNED_DAMAGE = number(b, "downedDamageTimeLoss", 1, 0, 100,
                "Countdown time lost per point of external damage or bleeding while downed. Zero disables time-loss, not awakening interruption.");
        b.pop();
        b.push("trauma");
        DAMAGE_WINDOW_SECONDS = number(b, "accumulationWindowSeconds", BodyState.DAMAGE_WINDOW_TICKS / 20.0, 0.05, 3600,
                "New wound and independent head/chest accumulation windows, in seconds. Existing windows keep their end time.");
        b.pop();
        b.comment("Strictly greater than the threshold is required; other pain/bleeding/infection/toxicity gates are unchanged.",
                "Low threshold: traumatic shock, sepsis, organophosphate poisoning. High: hemorrhagic shock and hypoxia.",
                "Overdose retains its existing concentration-only special gate; no new health gate is added.").push("awakening");
        HEALTH_MODE = b.comment("MAX_HEALTH_RATIO adapts to custom maximum HP. ABSOLUTE uses fixed health points.")
                .worldRestart().defineEnum("healthThresholdMode", HealthThresholdMode.MAX_HEALTH_RATIO);
        LOW_HEALTH_POINTS = number(b, "lowHealthPoints", BASE_LOW_AWAKENING_HEALTH, 0, 1000000, "Used only in ABSOLUTE mode.");
        HIGH_HEALTH_POINTS = number(b, "highHealthPoints", BASE_HIGH_AWAKENING_HEALTH, 0, 1000000, "Used only in ABSOLUTE mode.");
        LOW_HEALTH_FRACTION = number(b, "lowHealthFraction", BASE_LOW_AWAKENING_HEALTH / REFERENCE_MAX_HEALTH, 0, 0.99, "Used only in MAX_HEALTH_RATIO mode: 0.25 = 25%.");
        HIGH_HEALTH_FRACTION = number(b, "highHealthFraction", BASE_HIGH_AWAKENING_HEALTH / REFERENCE_MAX_HEALTH, 0, 0.99, "Used only in MAX_HEALTH_RATIO mode: 0.5 = 50%.");
        b.pop();
        b.comment("ST penetration routing only. Vanilla HP damage, enchantment reduction and equipment durability are unchanged.")
                .push("penetration");
        LOW_VELOCITY_POWER = power(b, "lowVelocityBulletPower", 5);
        HIGH_VELOCITY_POWER = power(b, "highVelocityBulletPower", 13);
        SHOTGUN_CLOSE_POWER = power(b, "closeShotgunPower", 8);
        SHOTGUN_FAR_POWER = power(b, "farShotgunPower", 5);
        SHOTGUN_CLOSE_DISTANCE = number(b, "closeShotgunDistance", 3, 0, 1024,
                "Blocks; shared by shotgun penetration and close-range level-three eligibility.");
        ARROW_POWER = power(b, "arrowPower", 4);
        TRIDENT_POWER = power(b, "tridentPower", 7);
        OTHER_PROJECTILE_POWER = power(b, "otherProjectilePower", 2);
        MELEE_POWER_FACTOR = number(b, "sharpMeleePowerPerDamage", 0.8, 0, 100,
                "Sharp melee penetration power = pre-armor damage times this factor.");
        STRONG_ARMOR_RATING = number(b, "strongArmorRating", 10, 0.01, 1000000,
                "Armor score qualifying a penetrating bullet for level three; sufficient accumulated wound damage is STILL required.");
        b.pop();
        b.push("seriousTrauma");
        HEAD_DEATH_DAMAGE = number(b, "downingHeadshotDamageThreshold", 5, 0, 1000000,
                "Strictly greater post-armor penetrating head damage on the downing shot. NOT multiplied by traumaAccumulation.",
                "Also controls forced concussion eligibility on that downing headshot. Requires serioustrauma.");
        HEAD_DEATH_CHANCE = number(b, "downingHeadshotBrainDeathChance", 0.5, 0, 1,
                "0 disables instant brain death without disabling concussion. 1 always succeeds on an eligible shot.");
        b.pop();
        b.comment("Enabled and sweepSeconds apply to all medical QTEs. The other settings affect only detailed autopsy.",
                "Skin grafts and pneumothorax repair use continuous checks: first failure adds 15 s and pauses checks for 5 s; second aborts.").push("qte");
        QTE_ENABLED = b.comment("False disables new medical timing QTEs.").worldRestart().define("enabled", true);
        QTE_CHANCE = number(b, "chancePerSecond", MedicalTimingQte.CHANCE_PER_SECOND, 0, 1, "One roll per second outside active QTE/cooldown.");
        QTE_SWEEP_SECONDS = number(b, "sweepSeconds", MedicalTimingQte.DEFINITION.sweepDurationTicks() / 20.0, 0.1, 30, "Seconds per full rotation. Snapshotted and sent to the client.");
        QTE_COOLDOWN_SECONDS = number(b, "cooldownSeconds", MedicalTimingQte.COOLDOWN_TICKS / 20.0, 0, 3600, "Delay after a completed QTE before rolling again.");
        QTE_PERFECT_REWARD_SECONDS = number(b, "perfectRewardSeconds", MedicalTimingQte.PERFECT_REWARD_TICKS / 20.0, 0, 3600, "Time removed from the action on a perfect result.");
        QTE_FAILURE_PENALTY_SECONDS = number(b, "failurePenaltySeconds", MedicalTimingQte.FAILURE_PENALTY_TICKS / 20.0, 0, 3600, "Time added to the action on failure.");
        b.pop();
        SPEC = b.build();
    }

    private BalanceConfig() { }

    public static void onLoad(net.neoforged.fml.event.config.ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != SPEC) return;
        SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
        primeValues(SPEC.getValues());
    }

    private static void primeValues(com.electronwill.nightconfig.core.UnmodifiableConfig values) {
        // Prime even rarely-used keys: a file watcher reload must not mix old cached keys with new unread ones.
        for (var configEntry : values.entrySet()) {
            Object entry = configEntry.getValue();
            if (entry instanceof ModConfigSpec.ConfigValue<?> setting) setting.get();
            else if (entry instanceof com.electronwill.nightconfig.core.UnmodifiableConfig section) primeValues(section);
        }
    }

    private static ModConfigSpec.DoubleValue number(ModConfigSpec.Builder b, String key, double base,
            double min, double max, String... comment) {
        return b.comment(comment).worldRestart().defineInRange(key, base, min, max);
    }

    private static ModConfigSpec.DoubleValue power(ModConfigSpec.Builder b, String key, double base) {
        return number(b, key, base, 0, 1000000, "Penetrates when power >= the applicable armor score; zero still penetrates zero armor.");
    }

    public static <T> T value(ModConfigSpec.ConfigValue<T> setting) {
        // Pure data tests and early registry initialization can run before SERVER configs are loaded.
        return SPEC.isLoaded() ? setting.get() : setting.getDefault();
    }

    public static double number(ModConfigSpec.DoubleValue setting) {
        double value = value(setting);
        return Double.isFinite(value) && value >= 0 ? value : setting.getDefault();
    }

    public static float traumaDamage(float raw) { return scale(raw, TRAUMA); }
    public static float traumaticPain(float base) { return scale(base, TRAUMATIC_PAIN); }
    public static float bleedingDamage(float base) { return scale(base, BLEEDING); }
    public static float woundRecovery(float base) { return scale(base, HEALING); }
    private static float scale(float base, ModConfigSpec.DoubleValue setting) {
        return (float) Math.min(Float.MAX_VALUE, Math.max(0, base) * number(setting));
    }

    public static long treatmentTicks(long base) { return scaledTicks(base, number(TREATMENT_TIME)); }
    public static long downedTicks(long base) { return scaledTicks(base, number(DOWNED_TIME)); }
    public static long scaledTicks(long base, double multiplier) {
        return base <= 0 ? 0 : Math.max(1, Math.round(base * multiplier));
    }
    public static long secondsToTicks(ModConfigSpec.DoubleValue setting) { return Math.round(number(setting) * 20); }
    public static long damageWindowTicks() { return Math.max(1, secondsToTicks(DAMAGE_WINDOW_SECONDS)); }
    public static long downedDamageTicks(float damage, long baseTicksPerPoint) {
        double amount = damage * (double) baseTicksPerPoint * number(DOWNED_DAMAGE);
        return amount <= 0 ? 0 : Math.max(1, Math.round(amount));
    }

    public static double awakeningHealthThreshold(CollapseReason reason, float maximumHealth) {
        boolean high = reason == CollapseReason.HEMORRHAGIC_SHOCK || reason == CollapseReason.HYPOXIA;
        if (value(HEALTH_MODE) == HealthThresholdMode.ABSOLUTE) return number(high ? HIGH_HEALTH_POINTS : LOW_HEALTH_POINTS);
        double max = Float.isFinite(maximumHealth) && maximumHealth > 0 ? maximumHealth : REFERENCE_MAX_HEALTH;
        return max * number(high ? HIGH_HEALTH_FRACTION : LOW_HEALTH_FRACTION);
    }
}
