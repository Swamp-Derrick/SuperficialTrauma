package com.swampd.superficialtrauma.common.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.swampd.superficialtrauma.common.body.*;
import com.swampd.superficialtrauma.common.damage.*;
import com.swampd.superficialtrauma.common.forensics.AutopsyAction;
import com.swampd.superficialtrauma.common.medication.MedicationType;
import com.swampd.superficialtrauma.common.qte.*;
import com.swampd.superficialtrauma.common.treatment.*;
import com.swampd.superficialtrauma.common.wound.*;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.*;

import static com.swampd.superficialtrauma.common.config.BalanceConfig.*;
import static org.junit.jupiter.api.Assertions.*;

class BalanceConfigTest {
    @BeforeEach void loadDefaults() throws Exception {
        CommentedConfig config = CommentedConfig.inMemory();
        SPEC.correct(config);
        // FML's ILoadedConfig is sealed. Use its real in-memory implementation, never a production override hook.
        var constructor = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        SPEC.acceptConfig((IConfigSpec.ILoadedConfig) constructor.newInstance(config, null, null));
        SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
    }

    @AfterEach void unload() {
        SPEC.acceptConfig(null);
        SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
    }

    private static <T> void set(ModConfigSpec.ConfigValue<T> value, T replacement) {
        value.set(replacement);
        SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
    }

    @Test void defaultsAndRestartBehavior() {
        for (var value : List.of(TRAUMA, TRAUMATIC_PAIN, BLEEDING, HEALING, TREATMENT_TIME, DOWNED_TIME, DOWNED_DAMAGE)) {
            assertEquals(1, number(value));
        }
        assertEquals(HealthThresholdMode.MAX_HEALTH_RATIO, value(HEALTH_MODE));
        assertEquals(400, damageWindowTicks());
        assertEquals(1, number(TRAUMA)); // Prime cache, as in a running world.
        TRAUMA.set(2.0);
        SPEC.afterReload();
        assertEquals(1, number(TRAUMA), "Live file reload must not reinterpret an active world's balance");
        SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
        assertEquals(2, number(TRAUMA));
    }

    @Test void rejectsInvalidConfigValuesAndPreservesIntentionalZero() {
        var config = CommentedConfig.inMemory();
        SPEC.correct(config);
        config.set(TRAUMA.getPath(), -1.0);
        config.set(QTE_SWEEP_SECONDS.getPath(), 0.0);
        config.set(QTE_CHANCE.getPath(), 7.0);
        assertFalse(SPEC.isCorrect(config));
        SPEC.correct(config);
        assertTrue(SPEC.isCorrect(config));
        set(BLEEDING, 0.0);
        set(HEALING, 0.0);
        assertEquals(0, bleedingDamage(2));
        assertEquals(0, woundRecovery(2));
        assertEquals(1, scaledTicks(1, 0.01));
        assertEquals(0, treatmentTicks(0));
    }

    @ParameterizedTest @EnumSource(WoundType.class)
    void everyWoundSeverityUsesOneTraumaMultiplier(WoundType type) {
        int[] baseline = new int[81];
        for (int i = 0; i < baseline.length; i++) baseline[i] = severity(type, i / 2.0F);
        set(TRAUMA, 2.0);
        for (int i = 0; i < baseline.length; i++) assertEquals(baseline[i], severity(type, i / 4.0F), type + " at " + i);
        set(TRAUMA, 0.5);
        for (int i = 0; i < baseline.length; i++) assertEquals(baseline[i], severity(type, (float) i), type + " at " + i);
    }
    private static int severity(WoundType type, float damage) {
        return type.isGunshot() ? WoundInstance.gunshotSeverityFor(type, damage, true, true)
                : WoundInstance.severityFor(type, damage);
    }

    @Test void pendingAccumulationAndForensicRawDamageAndPainStayIndependent() {
        set(TRAUMA, 2.0);
        set(TRAUMATIC_PAIN, 0.5);
        var body = new BodyState();
        assertNull(body.applyDamage(WoundType.PUNCTURE, 1, 0).wound());
        var wound = body.applyDamage(WoundType.PUNCTURE, 1, 1).wound();
        assertNotNull(wound);
        assertEquals(1, wound.severity());
        assertEquals(2, wound.accumulatedDamage());
        assertEquals(1, body.basePain());
        var copy = new BodyState();
        copy.deserializeNBT(body.serializeNBT());
        assertEquals(2, copy.wounds().getFirst().accumulatedDamage());
        assertEquals(1, copy.wounds().getFirst().severity());
        assertEquals(1, copy.basePain());
        assertEquals(5, ArmorPenetration.bulletPower(WoundType.GUNSHOT_LOW_VELOCITY, 10));
    }

    @Test void shotgunAggregationAndIndependentRegionalPoolsScaleOnlyOnce() {
        set(TRAUMA, 2.0);
        var accumulator = new ShotgunVolleyAccumulator();
        UUID patient = UUID.randomUUID();
        var key = new ShotgunVolleyAccumulator.VolleyKey(patient, UUID.randomUUID(), "shell", "shotgun", 0);
        for (int i = 0; i < 6; i++) accumulator.addHit(key, 1, 0, 2, 0, "bullet", GunshotRegion.HEAD);
        var volley = accumulator.drainReady(patient, 2).getFirst();
        assertEquals(6, volley.totalFinalDamage());
        var body = new BodyState();
        body.configureSeriousTrauma(true, 0);
        var result = body.applyGunshotDamage(WoundType.GUNSHOT_SHOTGUN, volley.totalFinalDamage(), 0, 2, false, 0);
        body.recordGunshotLocations(result, 6, 6, 0, 0);
        assertEquals(3, result.wound().severity());
        assertEquals(6, result.wound().accumulatedDamage());
        assertEquals(6, body.seriousTrauma().damage(GunshotRegion.HEAD));
        assertTrue(body.seriousTrauma().hasConcussion());
        assertFalse(body.seriousTrauma().hasPneumothorax());
        assertEquals(6, body.basePain());
    }

    @Test void longerAndShorterWindowsAndSavedWindowsAndRegionalBoundaries() {
        set(DAMAGE_WINDOW_SECONDS, 60.0);
        var body = new BodyState();
        var first = body.applyDamage(WoundType.BLUNT, 2, 0).wound();
        assertSame(first, body.applyDamage(WoundType.BLUNT, 2, 1100).wound());
        var regional = new SeriousTraumaState();
        regional.configure(true);
        regional.record(GunshotRegion.HEAD, 6, 0);
        var saved = regional.save();
        set(DAMAGE_WINDOW_SECONDS, 2.0);
        var loaded = new SeriousTraumaState();
        loaded.load(saved);
        loaded.record(GunshotRegion.HEAD, 5, 1100);
        assertTrue(loaded.hasConcussion(), "Previously started long windows survive a shorter new config");
        var restored = new BodyState();
        restored.deserializeNBT(body.serializeNBT());
        assertEquals(first.id(), restored.applyDamage(WoundType.BLUNT, 1, 1199).wound().id());
        assertNotEquals(first.id(), restored.applyDamage(WoundType.BLUNT, 2, 1200).wound().id());
        var shortWindow = new BodyState();
        shortWindow.applyDamage(WoundType.CRUSH, 1, 0);
        assertNull(shortWindow.applyDamage(WoundType.CRUSH, 1, 40).wound());
        var regionShort = new SeriousTraumaState();
        regionShort.configure(true);
        regionShort.record(GunshotRegion.CHEST, 10, 0);
        regionShort.record(GunshotRegion.CHEST, 10, 40);
        assertFalse(regionShort.hasPneumothorax());
    }

    @Test void allBleedingLevelsKeepCadenceAndComposeWithDownedLossOnce() {
        set(BLEEDING, 2.0);
        set(DOWNED_DAMAGE, 0.5);
        for (int level = 1; level <= 4; level++) {
            var wound = WoundInstance.create(WoundType.PUNCTURE, 4, 0, 400);
            var tag = wound.serializeNBT();
            var tags = new net.minecraft.nbt.ListTag();
            tags.add(net.minecraft.nbt.StringTag.valueOf("bleeding_" + level));
            tag.put("WoundTags", tags);
            wound = WoundInstance.deserializeNBT(tag);
            long interval = switch (level) { case 1 -> 200; case 2 -> 140; case 3 -> 100; default -> 120; };
            wound.advanceBleeding(0, true);
            assertEquals(0, wound.advanceBleeding(interval - 1, true));
            float damage = wound.advanceBleeding(interval, true);
            assertEquals((level == 4 ? 2 : 1) * 2, damage);
            var body = new BodyState();
            body.incapacitate(CollapseReason.HEMORRHAGIC_SHOCK, 0);
            assertEquals((level == 4 ? 2 : 1) * 200, body.applyDownedDamage(damage, 0).shortenedTicks());
        }
    }

    @ParameterizedTest @EnumSource(WoundType.class)
    void recoveryMultiplierCoversEveryNaturalRateWithoutChangingBase(WoundType type) {
        var wound = type.isGunshot() ? WoundInstance.createGunshot(type, 4, false, false, false, 0, 400)
                : WoundInstance.create(type, 6, 0, 400);
        float base = wound.baseHealingPerSecond();
        set(HEALING, 2.0);
        wound.advanceNaturalHealing(1, false, 20);
        assertEquals(100 - 2 * base, wound.healingProgress(), 0.0001);
        assertEquals(base, wound.baseHealingPerSecond());
    }

    @Test void recoveryCoversCoveringsIceGraftAndKeepsFloorsAndAlcoholPause() {
        set(HEALING, 2.0);
        var covered = WoundInstance.create(WoundType.SHARP, 6, 0, 400);
        covered.applyCovering(WoundCovering.BANDAGE_WITH_MEDICAL_TAPE, 0);
        covered.advanceNaturalHealing(1, false, 20);
        assertEquals(100 - 2 * covered.baseHealingPerSecond(), covered.healingProgress(), 0.0001);
        var ice = WoundInstance.create(WoundType.CRUSH, 2, 0, 400);
        ice.applyIcePack();
        ice.advanceNaturalHealing(1, false, 20);
        assertEquals(94, ice.healingProgress(), 0.0001);
        ice.advanceNaturalHealing(1, true, 40);
        assertEquals(92.4, ice.healingProgress(), 0.0001);
        var dirty = WoundInstance.create(WoundType.PUNCTURE, 6, true, 0, 400);
        dirty.advanceNaturalHealing(10000, false, 20);
        assertEquals(40, dirty.healingProgress());
        var alcohol = WoundInstance.create(WoundType.SHARP, 1, 0, 400);
        alcohol.disinfect(WoundDisinfectant.MEDICAL_ALCOHOL, 0);
        alcohol.advanceNaturalHealing(1, false, 1199);
        assertEquals(100, alcohol.healingProgress());
        var graft = WoundInstance.create(WoundType.BURN, 20, 0, 400);
        graft.skinGraft(0);
        graft.advanceNaturalHealing(1, false, 20);
        assertEquals(98, graft.healingProgress());
    }

    @Test void allTimedActionsScaleButDrugLifetimesIngredientsAndInfusionDoNot() {
        Map<TreatmentProcedure, Long> procedures = new EnumMap<>(TreatmentProcedure.class);
        for (var p : TreatmentProcedure.values()) procedures.put(p, p.durationTicks());
        Map<MedicationType, Long> meds = new EnumMap<>(MedicationType.class);
        Map<MedicationType, Long> effects = new EnumMap<>(MedicationType.class);
        for (var m : MedicationType.values()) { meds.put(m, m.actionDurationTicks()); effects.put(m, m.effectDurationTicks()); }
        set(TREATMENT_TIME, 0.5);
        procedures.forEach((p, base) -> assertEquals(Math.round(base * 0.5), p.durationTicks()));
        meds.forEach((m, base) -> { assertEquals(Math.round(base * 0.5), m.actionDurationTicks()); assertEquals(effects.get(m).longValue(), m.effectDurationTicks()); });
        assertEquals(300, AutopsyAction.CHECKLIST.durationTicks());
        assertEquals(100, AutopsyAction.PENLIGHT.durationTicks());
        assertEquals(0, AutopsyAction.NONE.durationTicks());
        assertEquals(20, DefibrillationService.chargeDurationTicks());
        var body = new BodyState();
        body.incapacitate(CollapseReason.HEMORRHAGIC_SHOCK, 0);
        body.startInfusion(InfusionType.BLOOD_BAG, 0);
        assertEquals(600, body.infusionRemainingTicks(0));
        assertEquals(15, body.advanceInfusion(600).healingAmount());
    }

    @Test void downedClocksOxygenBreathingCprFibrillationAwakeningAndSavedDeadlines() {
        set(DOWNED_TIME, 2.0);
        var body = new BodyState();
        body.incapacitate(CollapseReason.HEMORRHAGIC_SHOCK, 0);
        assertEquals(7200, body.downedDangerRemainingTicks(0));
        assertEquals(14400, body.totalDownedDangerRemainingTicks(0));
        body.advanceAssistedBreathing(20, 1, 20, true);
        assertEquals(7560, body.downedDangerRemainingTicks(20));
        body.forceCardiacRhythmForDebug(BodyLifeState.CARDIAC_ARREST, 100);
        assertEquals(7200, body.downedDangerRemainingTicks(100));
        body.applyCprSecond(0, 1, 101);
        assertEquals(3600, body.downedDangerRemainingTicks(101));
        var copy = new BodyState();
        set(DOWNED_TIME, 0.5);
        copy.deserializeNBT(body.serializeNBT());
        assertEquals(3600, copy.downedDangerRemainingTicks(101), "Stored deadline is not rescaled on reload");
        assertEquals(200, copy.awakeningDurationTicks());
        body.forceCardiacRhythmForDebug(BodyLifeState.CARDIAC_ARREST, 200);
        body.applyCprSecond(0, 0, 201);
        assertEquals(BodyLifeState.VENTRICULAR_FIBRILLATION, body.lifeState());
        assertEquals(600, body.ventricularFibrillationRemainingTicks(201));
    }

    @Test void zeroCountdownLossDoesNotFallBackToOneTickAndStillInterruptsAwakening() {
        set(DOWNED_DAMAGE, 0.0);
        var body = new BodyState();
        body.incapacitate(CollapseReason.TRAUMATIC_SHOCK, 0);
        body.advanceAwakening(20, 20, 0);
        var result = body.applyDownedDamage(10, 1);
        assertEquals(0, result.shortenedTicks());
        assertEquals(BodyLifeState.INCAPACITATED, body.lifeState());
        assertEquals(3599, body.downedDangerRemainingTicks(1));
        assertFalse(body.applyDownedDamage(Float.NaN, 2).applied());
    }

    @Test void healthModesCoverAllHealthGatedReasonsAndStrictBoundaries() {
        for (var reason : List.of(CollapseReason.TRAUMATIC_SHOCK, CollapseReason.HEMORRHAGIC_SHOCK,
                CollapseReason.HYPOXIA, CollapseReason.ORGANOPHOSPHATE_POISONING, CollapseReason.SEPSIS)) {
            double fraction = reason == CollapseReason.HEMORRHAGIC_SHOCK || reason == CollapseReason.HYPOXIA ? 0.5 : 0.25;
            for (float max : new float[]{10, 20, 100}) {
                var body = new BodyState(); body.incapacitate(reason, 0);
                body.advanceAwakening((float) (max * fraction), max, 0);
                assertEquals(BodyLifeState.INCAPACITATED, body.lifeState(), reason.toString());
                body.advanceAwakening((float) (max * fraction + 0.01), max, 1);
                assertEquals(BodyLifeState.AWAKENING, body.lifeState(), reason.toString());
            }
        }
        set(HEALTH_MODE, HealthThresholdMode.ABSOLUTE);
        set(LOW_HEALTH_POINTS, 7.0); set(HIGH_HEALTH_POINTS, 12.0);
        assertEquals(7, awakeningHealthThreshold(CollapseReason.TRAUMATIC_SHOCK, 100));
        assertEquals(12, awakeningHealthThreshold(CollapseReason.HYPOXIA, 100));
        set(HEALTH_MODE, HealthThresholdMode.MAX_HEALTH_RATIO);
        set(LOW_HEALTH_FRACTION, .3); set(HIGH_HEALTH_FRACTION, .6);
        assertEquals(30, awakeningHealthThreshold(CollapseReason.SEPSIS, 100));
        assertEquals(60, awakeningHealthThreshold(CollapseReason.HEMORRHAGIC_SHOCK, 100));
        var overdose = new BodyState(); overdose.incapacitate(CollapseReason.OVERDOSE, 0);
        overdose.advanceAwakening(1, 100, 0);
        assertEquals(BodyLifeState.AWAKENING, overdose.lifeState());
    }

    @Test void headFatalThresholdChanceAndHistoricalEvidenceAreIndependentOfTraumaMultiplier() {
        set(TRAUMA, 100.0); set(HEAD_DEATH_DAMAGE, 2.0); set(HEAD_DEATH_CHANCE, 1.0);
        var body = downingBullet(3);
        body.completeDowningBulletHit(body.downingHitRecord().orElseThrow(), BulletHitLocation.HEAD, 3, () -> .999);
        assertEquals(BodyLifeState.BRAIN_DEAD, body.lifeState());
        assertTrue(body.downingHitRecord().orElseThrow().fatalBrainInjury());
        set(HEAD_DEATH_DAMAGE, 100.0);
        var copy = new BodyState(); copy.deserializeNBT(body.serializeNBT());
        assertTrue(copy.downingHitRecord().orElseThrow().fatalBrainInjury());
        var below = downingBullet(3);
        below.completeDowningBulletHit(below.downingHitRecord().orElseThrow(), BulletHitLocation.HEAD, 3, () -> 0);
        assertEquals(BodyLifeState.INCAPACITATED, below.lifeState());
        set(HEAD_DEATH_DAMAGE, 2.0); set(HEAD_DEATH_CHANCE, 0.0);
        var disabled = downingBullet(3);
        disabled.completeDowningBulletHit(disabled.downingHitRecord().orElseThrow(), BulletHitLocation.HEAD, 3, () -> 0);
        assertEquals(BodyLifeState.INCAPACITATED, disabled.lifeState());
        assertTrue(disabled.seriousTrauma().hasConcussion());
    }
    private static BodyState downingBullet(float damage) {
        var state = new BodyState(); state.configureSeriousTrauma(true, 100);
        state.recordFinalDamage(damage, "cgm.bullet", new DamageClassification(null, DamageKind.CGM_HIGH_VELOCITY,
                "test", "cgm:projectile", "cgm:advanced_bullet", "cgm:rifle"), 10, 100);
        state.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, 100);
        return state;
    }

    @Test void penetrationPowersAndStrongArmorAndCloseRangeAreIndependentSettings() {
        set(LOW_VELOCITY_POWER, 1.0); set(HIGH_VELOCITY_POWER, 2.0);
        set(SHOTGUN_CLOSE_POWER, 3.0); set(SHOTGUN_FAR_POWER, 4.0); set(SHOTGUN_CLOSE_DISTANCE, 6.0);
        set(MELEE_POWER_FACTOR, 2.0); set(STRONG_ARMOR_RATING, 2.0);
        assertEquals(1, ArmorPenetration.bulletPower(WoundType.GUNSHOT_LOW_VELOCITY, 0));
        assertEquals(2, ArmorPenetration.bulletPower(WoundType.GUNSHOT_HIGH_VELOCITY, 0));
        assertEquals(3, ArmorPenetration.bulletPower(WoundType.GUNSHOT_SHOTGUN, 6));
        assertEquals(4, ArmorPenetration.bulletPower(WoundType.GUNSHOT_SHOTGUN, 6.01));
        assertEquals(8, ArmorPenetration.meleePower(4));
        var body = new BodyState();
        var wound = body.applyGunshotDamage(WoundType.GUNSHOT_HIGH_VELOCITY, 6, 2, 10, false, 0).wound();
        assertEquals(1, wound.severity());
        body.applyGunshotDamage(WoundType.GUNSHOT_HIGH_VELOCITY, 6, 2, 10, false, 1);
        assertEquals(3, wound.severity());
    }

    @Test void qteOptionsAreRuntimeReadsNotStaticCopiesAndRewardsDoNotDoubleScale() {
        var baseline = MedicalTimingQte.definition();
        set(QTE_SWEEP_SECONDS, 3.0); set(QTE_CHANCE, 1.0); set(QTE_COOLDOWN_SECONDS, 7.0);
        set(QTE_PERFECT_REWARD_SECONDS, 4.0); set(QTE_FAILURE_PENALTY_SECONDS, 9.0); set(TREATMENT_TIME, 10.0);
        assertEquals(26, baseline.sweepDurationTicks());
        assertEquals(60, MedicalTimingQte.definition().sweepDurationTicks());
        assertEquals(1, MedicalTimingQte.chancePerSecond());
        assertEquals(140, MedicalTimingQte.cooldownTicks());
        assertTrue(MedicalTimingQte.finalBufferTicks() >= 100);
        assertEquals(920, MedicalTimingQte.adjustedDeadline(1000, 0, TimingQteResult.PERFECT));
        assertEquals(1180, MedicalTimingQte.adjustedDeadline(1000, 0, TimingQteResult.EARLY_FAILURE));
        set(QTE_ENABLED, false);
        assertEquals(0, MedicalTimingQte.chancePerSecond());
        assertEquals(0, MedicalTimingQte.adjustedDeadline(20, 0, TimingQteResult.PERFECT));
    }
}
