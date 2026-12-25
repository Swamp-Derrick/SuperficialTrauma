package com.swampd.superficialtrauma.common.wound;

import com.swampd.superficialtrauma.common.config.BalanceConfig;

import com.swampd.superficialtrauma.common.damage.GunshotRegion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

public final class WoundInstance {
    private static final String TAG_ID = "Id";
    private static final String TAG_TYPE = "Type";
    private static final String TAG_SEVERITY = "Severity";
    private static final String TAG_ACCUMULATED_DAMAGE = "AccumulatedDamage";
    private static final String TAG_HEALING_PROGRESS = "HealingProgress";
    private static final String TAG_CREATED_GAME_TIME = "CreatedGameTime";
    private static final String TAG_WINDOW_END_GAME_TIME = "WindowEndGameTime";
    private static final String TAG_WOUND_TAGS = "WoundTags";
    private static final String TAG_TRANSIENT_PAIN_END_GAME_TIME = "TransientPainEndGameTime";
    private static final String TAG_NEXT_BLEEDING_GAME_TIME = "NextBleedingGameTime";
    private static final String TAG_BLEEDING_TIMER_LEVEL = "BleedingTimerLevel";
    private static final String TAG_FRAGMENTATION_ELIGIBLE = "FragmentationEligible";
    private static final String TAG_CLOSE_RANGE_SHOT = "CloseRangeShot";
    private static final String TAG_ICE_PACK_APPLIED = "IcePackApplied";
    private static final String TAG_SKIN_GRAFTED = "SkinGrafted";
    private static final String TAG_TEMPORARY_DRESSING = "TemporaryDressing";
    private static final String TAG_COVERING = "Covering";
    private static final String TAG_WOUND_PACKING = "WoundPacking";
    private static final String TAG_TOURNIQUET = "Tourniquet";
    private static final String TAG_TOURNIQUET_ACCUMULATED_TICKS = "TourniquetAccumulatedTicks";
    private static final String TAG_TOURNIQUET_LAST_UPDATE_GAME_TIME = "TourniquetLastUpdateGameTime";
    private static final String TAG_TOURNIQUET_REMOVED_GAME_TIME = "TourniquetRemovedGameTime";
    private static final String TAG_TOURNIQUET_NECROSIS_LEVEL = "TourniquetNecrosisLevel";
    private static final String TAG_INFECTION_ONSET_GAME_TIME = "InfectionOnsetGameTime";
    private static final String TAG_NEXT_INFECTION_SPREAD_GAME_TIME = "NextInfectionSpreadGameTime";
    private static final String TAG_INFECTION_CONTRIBUTION = "InfectionContribution";
    private static final String TAG_DISINFECTION_END_GAME_TIME = "DisinfectionEndGameTime";
    private static final String TAG_ALCOHOL_PAIN_END_GAME_TIME = "AlcoholPainEndGameTime";
    private static final String TAG_HEALING_PAUSED_UNTIL_GAME_TIME = "HealingPausedUntilGameTime";
    private static final long SHARP_LEVEL_ONE_PAIN_TICKS = 10L * 20L;
    public static final long INFECTION_ONSET_DELAY_TICKS = 2L * 60L * 20L;
    public static final long INFECTION_SPREAD_INTERVAL_TICKS = 3L * 60L * 20L;
    public static final long ALCOHOL_IRRITATION_DURATION_TICKS = 60L * 20L;
    public static final float INFECTED_HEALING_PROGRESS_FLOOR = 40.0F;
    public static final long TOURNIQUET_NECROSIS_ONE_TICKS = 5L * 60L * 20L;
    public static final long TOURNIQUET_NECROSIS_TWO_TICKS = 10L * 60L * 20L;
    public static final long TOURNIQUET_RECOVERY_DELAY_TICKS = 60L * 20L;
    public static final long NECROSIS_ONE_RECOVERY_TICKS = 3L * 60L * 20L;
    public static final long NECROSIS_TWO_RECOVERY_TICKS = 4L * 60L * 20L;

    private final UUID id;
    private final WoundType type;
    private int severity;
    private float accumulatedDamage;
    private float healingProgress;
    private final long createdGameTime;
    private final long windowEndGameTime;
    private final EnumSet<WoundTag> woundTags;
    private final EnumSet<GunshotRegion> gunshotRegions = EnumSet.noneOf(GunshotRegion.class);
    private String gunshotAmmoId = "none";
    private long transientPainEndGameTime;
    private long nextBleedingGameTime;
    private int bleedingTimerLevel;
    private boolean fragmentationEligible;
    private boolean closeRangeShot;
    private boolean icePackApplied;
    private boolean skinGrafted;
    private WoundCovering covering;
    private boolean woundPackingApplied;
    private boolean pneumothoraxWound;
    private boolean chestSealApplied;

    public boolean pneumothoraxWound() { return pneumothoraxWound; }
    public boolean chestSealApplied() { return chestSealApplied; }
    public boolean chestClosed() { return pneumothoraxWound && (chestSealApplied || woundPackingApplied); }
    public boolean packingSecured() {
        return chestSealApplied || (covering.isApplied() && covering != WoundCovering.TEMPORARY_DRESSING);
    }
    public void markPneumothoraxWound() {
        pneumothoraxWound = true;
        healingProgress = Math.max(1, healingProgress);
    }
    public void clearPneumothoraxWound() { pneumothoraxWound = chestSealApplied = false; }
    public boolean applyChestSeal() {
        if (!pneumothoraxWound || chestSealApplied) return false;
        chestSealApplied = true;
        return true;
    }
    public void reopenChest(long gameTime) {
        if (!pneumothoraxWound) return;
        chestSealApplied = woundPackingApplied = false;
        covering = WoundCovering.NONE;
        rescheduleBleeding(gameTime);
    }
    private boolean tourniquetApplied;
    private long tourniquetAccumulatedTicks;
    private long tourniquetLastUpdateGameTime;
    private long tourniquetRemovedGameTime;
    private int tourniquetNecrosisLevel;
    private long infectionOnsetGameTime;
    private long nextInfectionSpreadGameTime;
    private float infectionContribution;
    private long disinfectionEndGameTime;
    private long alcoholPainEndGameTime;
    private long healingPausedUntilGameTime;

    private WoundInstance(
            UUID id,
            WoundType type,
            int severity,
            float accumulatedDamage,
            float healingProgress,
            long createdGameTime,
            long windowEndGameTime,
            EnumSet<WoundTag> woundTags,
            long transientPainEndGameTime,
            long nextBleedingGameTime,
            int bleedingTimerLevel,
            boolean fragmentationEligible,
            boolean closeRangeShot,
            boolean icePackApplied,
            WoundCovering covering,
            boolean woundPackingApplied,
            boolean tourniquetApplied,
            long tourniquetAccumulatedTicks,
            long tourniquetLastUpdateGameTime,
            long tourniquetRemovedGameTime,
            int tourniquetNecrosisLevel,
            long infectionOnsetGameTime,
            long nextInfectionSpreadGameTime,
            float infectionContribution,
            long disinfectionEndGameTime,
            long alcoholPainEndGameTime,
            long healingPausedUntilGameTime,
            boolean skinGrafted
    ) {
        this.id = id;
        this.type = type;
        this.severity = Math.max(1, Math.min(3, severity));
        this.accumulatedDamage = Math.max(0.0F, accumulatedDamage);
        this.healingProgress = Math.max(0.0F, Math.min(100.0F, healingProgress));
        this.createdGameTime = createdGameTime;
        this.windowEndGameTime = Math.max(createdGameTime, windowEndGameTime);
        this.woundTags = woundTags.clone();
        this.transientPainEndGameTime = transientPainEndGameTime;
        this.nextBleedingGameTime = nextBleedingGameTime;
        this.bleedingTimerLevel = Math.max(0, Math.min(4, bleedingTimerLevel));
        this.fragmentationEligible = fragmentationEligible;
        this.closeRangeShot = closeRangeShot;
        this.icePackApplied = icePackApplied;
        this.skinGrafted = skinGrafted;
        this.covering = covering == null ? WoundCovering.NONE : covering;
        this.woundPackingApplied = woundPackingApplied;
        this.tourniquetApplied = tourniquetApplied;
        this.tourniquetAccumulatedTicks = Math.max(0L, tourniquetAccumulatedTicks);
        this.tourniquetLastUpdateGameTime = tourniquetLastUpdateGameTime;
        this.tourniquetRemovedGameTime = tourniquetRemovedGameTime;
        this.tourniquetNecrosisLevel = Math.max(0, Math.min(2, tourniquetNecrosisLevel));
        syncTourniquetNecrosisTags();
        this.infectionOnsetGameTime = infectionOnsetGameTime;
        this.nextInfectionSpreadGameTime = nextInfectionSpreadGameTime;
        this.infectionContribution = Math.max(0.0F, infectionContribution);
        this.disinfectionEndGameTime = disinfectionEndGameTime;
        this.alcoholPainEndGameTime = alcoholPainEndGameTime;
        this.healingPausedUntilGameTime = healingPausedUntilGameTime;
    }

    public static WoundInstance createBlunt(float accumulatedDamage, long createdGameTime, long windowEndGameTime) {
        return create(WoundType.BLUNT, accumulatedDamage, createdGameTime, windowEndGameTime);
    }

    public static WoundInstance create(
            WoundType type,
            float accumulatedDamage,
            long createdGameTime,
            long windowEndGameTime
    ) {
        return create(type, accumulatedDamage, false, createdGameTime, windowEndGameTime);
    }

    public static WoundInstance create(
            WoundType type,
            float accumulatedDamage,
            boolean needsDebridement,
            long createdGameTime,
            long windowEndGameTime
    ) {
        int severity = severityFor(type, accumulatedDamage);
        if (severity == 0) {
            throw new IllegalArgumentException(
                    type.serializedName() + " wounds do not meet their minimum accumulated-damage threshold"
            );
        }
        EnumSet<WoundTag> initialTags = tagsFor(type, severity);
        if (needsDebridement) {
            initialTags.add(WoundTag.NEEDS_DEBRIDEMENT_1);
        }
        int initialBleedingLevel = bleedingLevel(initialTags, false);
        return new WoundInstance(
                UUID.randomUUID(),
                type,
                severity,
                accumulatedDamage,
                100.0F,
                createdGameTime,
                windowEndGameTime,
                initialTags,
                transientPainEndFor(type, severity, createdGameTime),
                initialBleedingLevel > 0
                        ? createdGameTime + bleedingIntervalTicksFor(initialBleedingLevel)
                        : -1L,
                initialBleedingLevel,
                false,
                false,
                false,
                WoundCovering.NONE,
                false,
                false,
                0L,
                -1L,
                -1L,
                0,
                infectionOnsetFor(type, severity, createdGameTime),
                debridementInfectionFor(type, severity, initialTags, createdGameTime),
                0.0F,
                -1L,
                -1L,
                -1L,
                false
        );
    }

    public static WoundInstance createGunshot(
            WoundType type,
            float accumulatedDamage,
            boolean fragmentationEligible,
            boolean closeRangeShot,
            boolean needsDebridement,
            long createdGameTime,
            long windowEndGameTime
    ) {
        if (!type.isGunshot()) {
            throw new IllegalArgumentException("Not a gunshot wound type: " + type);
        }
        int severity = severityFor(type, accumulatedDamage, fragmentationEligible, closeRangeShot);
        if (severity == 0) {
            throw new IllegalArgumentException("Penetrating gunshot wounds require positive finite damage");
        }
        EnumSet<WoundTag> initialTags = tagsFor(type, severity);
        if (needsDebridement) {
            initialTags.add(WoundTag.NEEDS_DEBRIDEMENT_1);
        }
        int initialBleedingLevel = bleedingLevel(initialTags, false);
        return new WoundInstance(
                UUID.randomUUID(),
                type,
                severity,
                accumulatedDamage,
                100.0F,
                createdGameTime,
                windowEndGameTime,
                initialTags,
                -1L,
                createdGameTime + bleedingIntervalTicksFor(initialBleedingLevel),
                initialBleedingLevel,
                fragmentationEligible,
                closeRangeShot,
                false,
                WoundCovering.NONE,
                false,
                false,
                0L,
                -1L,
                -1L,
                0,
                infectionOnsetFor(type, severity, createdGameTime),
                debridementInfectionFor(type, severity, initialTags, createdGameTime),
                0.0F,
                -1L,
                -1L,
                -1L,
                false
        );
    }

    public UUID id() {
        return id;
    }

    public WoundType type() {
        return type;
    }

    public int severity() {
        return severity;
    }

    public float accumulatedDamage() {
        return accumulatedDamage;
    }

    public float healingProgress() {
        return healingProgress;
    }

    public long createdGameTime() {
        return createdGameTime;
    }

    public long windowEndGameTime() {
        return windowEndGameTime;
    }

    public Set<WoundTag> woundTags() {
        return Collections.unmodifiableSet(woundTags);
    }

    /**
     * Returns the one-time whole-body heart-rate impulse caused when this wound first reaches the supplied severity.
     * Heart-rate state is owned by BodyState; it is deliberately not retained as a wound tag.
     */
    public static int heartRateImpactFor(WoundType type, int severity) {
        return switch (type) {
            case SHARP -> severity >= 3 ? 1 : 0;
            case GUNSHOT_LOW_VELOCITY -> switch (severity) {
                case 2 -> 1;
                case 3 -> 2;
                default -> 0;
            };
            case GUNSHOT_HIGH_VELOCITY -> severity >= 3 ? 2 : 0;
            case GUNSHOT_SHOTGUN -> switch (severity) {
                case 2 -> 1;
                case 3 -> 3;
                default -> 0;
            };
            default -> 0;
        };
    }

    /**
     * Removes pre-v23 wound-local disorientation data and returns its former level for BodyState migration.
     */
    public int removeLegacyDisorientationTags() {
        int migratedLevel = 0;
        for (WoundTag tag : woundTags) {
            migratedLevel = Math.max(migratedLevel, tag.disorientationLevel());
        }
        woundTags.removeIf(tag -> tag.disorientationLevel() > 0);
        return migratedLevel;
    }

    public long transientPainEndGameTime() {
        return transientPainEndGameTime;
    }

    public long nextBleedingGameTime() {
        return nextBleedingGameTime;
    }

    public int bleedingLevel(boolean movementBleedingActive) {
        int treatmentReduction = covering.bleedingReduction()
                + (woundPackingApplied ? 2 : 0)
                + (tourniquetApplied ? 3 : 0);
        return Math.max(0, untreatedBleedingLevel(movementBleedingActive) - treatmentReduction);
    }

    public int untreatedBleedingLevel(boolean movementBleedingActive) {
        return bleedingLevel(woundTags, movementBleedingActive);
    }

    public boolean fragmentationEligible() {
        return fragmentationEligible;
    }

    public boolean closeRangeShot() {
        return closeRangeShot;
    }

    public boolean icePackApplied() {
        return icePackApplied;
    }

    public boolean temporaryDressingApplied() {
        return covering == WoundCovering.TEMPORARY_DRESSING;
    }

    public boolean applyTemporaryDressing(long gameTime) {
        return applyCovering(WoundCovering.TEMPORARY_DRESSING, gameTime);
    }

    public boolean removeTemporaryDressing(long gameTime) {
        return removeCovering(WoundCovering.TEMPORARY_DRESSING, gameTime);
    }

    public WoundCovering covering() {
        return covering;
    }

    public boolean woundPackingApplied() {
        return woundPackingApplied;
    }

    public boolean tourniquetApplied() {
        return tourniquetApplied;
    }

    public long tourniquetAccumulatedTicks() {
        return tourniquetAccumulatedTicks;
    }

    public long tourniquetRemovedGameTime() {
        return tourniquetRemovedGameTime;
    }

    public int tourniquetNecrosisLevel() {
        return tourniquetNecrosisLevel;
    }

    public boolean isInfected() {
        return woundTags.contains(WoundTag.INFECTED_1);
    }

    public boolean isDebrided() {
        return woundTags.contains(WoundTag.DEBRIDED);
    }

    public long infectionOnsetGameTime() {
        return infectionOnsetGameTime;
    }

    public long nextInfectionSpreadGameTime() {
        return nextInfectionSpreadGameTime;
    }

    public float infectionContribution() {
        return infectionContribution;
    }

    public long disinfectionEndGameTime() {
        return disinfectionEndGameTime;
    }

    public long alcoholPainEndGameTime() {
        return alcoholPainEndGameTime;
    }

    public long healingPausedUntilGameTime() {
        return healingPausedUntilGameTime;
    }

    public boolean canApplyIcePack() {
        if (isHealed() || icePackApplied) {
            return false;
        }
        if (type == WoundType.CRUSH) {
            return severity <= 2;
        }
        return type == WoundType.BLUNT
                && severity == 2
                && woundTags.contains(WoundTag.PAIN_1);
    }

    public boolean applyIcePack() {
        if (!canApplyIcePack()) {
            return false;
        }
        if (type == WoundType.CRUSH) {
            icePackApplied = true;
            return true;
        }
        healingProgress = Math.max(Math.min(healingProgress, minimumHealingProgress()), healingProgress - 90.0F);
        woundTags.remove(WoundTag.PAIN_1);
        transientPainEndGameTime = -1L;
        return true;
    }

    public boolean markNeedsDebridement(long gameTime) {
        if (isHealed() || isDebrided() || !woundTags.add(WoundTag.NEEDS_DEBRIDEMENT_1)) {
            return false;
        }
        clearDisinfectionProtection();
        if (infectionOnsetGameTime < 0L) {
            infectionOnsetGameTime = gameTime + INFECTION_ONSET_DELAY_TICKS;
        }
        if (nextInfectionSpreadGameTime < 0L) {
            nextInfectionSpreadGameTime = gameTime + INFECTION_SPREAD_INTERVAL_TICKS;
        }
        return true;
    }

    public boolean canDebride() {
        return !isHealed()
                && !covering.isApplied()
                && !woundPackingApplied
                && (woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1) || isInfected());
    }

    public boolean hasNecrosis() {
        return woundTags.contains(WoundTag.NECROSIS_1)
                || woundTags.contains(WoundTag.NECROSIS_2)
                || woundTags.contains(WoundTag.NECROSIS_3);
    }

    public boolean canSkinGraft() {
        return !isHealed() && hasNecrosis() && !covering.isApplied() && !woundPackingApplied;
    }

    public boolean skinGrafted() {
        return skinGrafted;
    }

    public boolean skinGraft(long gameTime) {
        if (!canSkinGraft()) {
            return false;
        }
        skinGrafted = true;
        woundTags.remove(WoundTag.NECROSIS_1);
        woundTags.remove(WoundTag.NECROSIS_2);
        woundTags.remove(WoundTag.NECROSIS_3);
        tourniquetNecrosisLevel = 0;
        tourniquetAccumulatedTicks = 0L;
        tourniquetLastUpdateGameTime = gameTime;
        return true;
    }

    public boolean debride() {
        if (!canDebride()) {
            return false;
        }
        woundTags.remove(WoundTag.NEEDS_DEBRIDEMENT_1);
        woundTags.remove(WoundTag.INFECTED_1);
        woundTags.remove(WoundTag.DISINFECTED);
        woundTags.add(WoundTag.DEBRIDED);
        infectionContribution = 0.0F;
        infectionOnsetGameTime = -1L;
        nextInfectionSpreadGameTime = -1L;
        disinfectionEndGameTime = -1L;
        return true;
    }

    public boolean canDisinfect() {
        return !isHealed() && !isDebrided() && !covering.isApplied();
    }

    public boolean disinfect(WoundDisinfectant disinfectant, long gameTime) {
        if (disinfectant == null || !canDisinfect()) {
            return false;
        }

        boolean needsDebridement = woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1);
        float targetContribution = needsDebridement
                ? disinfectant.debridementWoundInfectionFloor()
                : 0.0F;
        infectionContribution = Math.min(infectionContribution, targetContribution);
        if (infectionContribution < 1.5F) {
            woundTags.remove(WoundTag.INFECTED_1);
        }

        disinfectionEndGameTime = gameTime + disinfectant.protectionDurationTicks();
        woundTags.add(WoundTag.DISINFECTED);
        infectionOnsetGameTime = disinfectionEndGameTime + INFECTION_ONSET_DELAY_TICKS;
        nextInfectionSpreadGameTime = needsDebridement
                ? disinfectionEndGameTime + INFECTION_SPREAD_INTERVAL_TICKS
                : -1L;

        if (disinfectant.causesAlcoholIrritation()) {
            alcoholPainEndGameTime = gameTime + ALCOHOL_IRRITATION_DURATION_TICKS;
            healingPausedUntilGameTime = alcoholPainEndGameTime;
            woundTags.add(WoundTag.ALCOHOL_PAIN_2);
        }
        return true;
    }

    public float applyTemporaryDressingContamination(long gameTime) {
        if (severity <= 1 || isHealed() || isDebrided() || isDisinfectionActive(gameTime)) {
            return 0.0F;
        }
        addInfectionContribution(1.0F);
        if (nextInfectionSpreadGameTime < 0L) {
            nextInfectionSpreadGameTime = gameTime + INFECTION_SPREAD_INTERVAL_TICKS;
        }
        return 1.0F;
    }

    public float advanceInfection(long gameTime) {
        if (isHealed() || isDebrided()) {
            infectionOnsetGameTime = -1L;
            nextInfectionSpreadGameTime = -1L;
            return 0.0F;
        }
        if (isDisinfectionActive(gameTime)) {
            return 0.0F;
        }

        float increase = 0.0F;
        if (infectionOnsetGameTime >= 0L && gameTime >= infectionOnsetGameTime) {
            long onsetGameTime = infectionOnsetGameTime;
            infectionOnsetGameTime = -1L;
            increase += 0.5F;
            if (nextInfectionSpreadGameTime < 0L) {
                nextInfectionSpreadGameTime = onsetGameTime + INFECTION_SPREAD_INTERVAL_TICKS;
            }
        }

        if (nextInfectionSpreadGameTime >= 0L && gameTime >= nextInfectionSpreadGameTime) {
            long completedPulses = 1L
                    + (gameTime - nextInfectionSpreadGameTime) / INFECTION_SPREAD_INTERVAL_TICKS;
            nextInfectionSpreadGameTime += completedPulses * INFECTION_SPREAD_INTERVAL_TICKS;
            increase += completedPulses * 0.5F;
        }

        if (increase > 0.0F) {
            addInfectionContribution(increase);
        }
        return increase;
    }

    private boolean isDisinfectionActive(long gameTime) {
        return disinfectionEndGameTime >= 0L && gameTime < disinfectionEndGameTime;
    }

    private void clearDisinfectionProtection() {
        disinfectionEndGameTime = -1L;
        woundTags.remove(WoundTag.DISINFECTED);
    }

    private void addInfectionContribution(float amount) {
        infectionContribution = Math.max(0.0F, infectionContribution + amount);
        if (infectionContribution >= 1.5F) {
            woundTags.add(WoundTag.INFECTED_1);
        }
    }

    public boolean applyCovering(WoundCovering newCovering, long gameTime) {
        if (newCovering == null || !newCovering.isApplied() || covering.isApplied() || isHealed()) {
            return false;
        }
        covering = newCovering;
        rescheduleBleeding(gameTime);
        return true;
    }

    public boolean removeCovering(WoundCovering expectedCovering, long gameTime) {
        if (!covering.isApplied() || covering != expectedCovering || isHealed()) {
            return false;
        }
        covering = WoundCovering.NONE;
        rescheduleBleeding(gameTime);
        return true;
    }

    public boolean applyWoundPacking(long gameTime) {
        if (woundPackingApplied || (!pneumothoraxWound && untreatedBleedingLevel(true) <= 0) || isHealed()) {
            return false;
        }
        woundPackingApplied = true;
        rescheduleBleeding(gameTime);
        return true;
    }

    public boolean removeWoundPacking(long gameTime) {
        if (!woundPackingApplied || isHealed()) {
            return false;
        }
        woundPackingApplied = false;
        rescheduleBleeding(gameTime);
        return true;
    }

    public boolean canApplyTourniquet() {
        return !tourniquetApplied
                && !isHealed()
                && severity >= 2
                && untreatedBleedingLevel(true) > 0;
    }

    public boolean applyTourniquet(long gameTime) {
        if (!canApplyTourniquet()) {
            return false;
        }
        advanceTourniquet(gameTime);
        tourniquetApplied = true;
        tourniquetRemovedGameTime = -1L;
        tourniquetLastUpdateGameTime = Math.max(0L, gameTime);
        updateTourniquetNecrosisFromAccumulation();
        rescheduleBleeding(gameTime);
        return true;
    }

    public boolean removeTourniquet(long gameTime) {
        if (!tourniquetApplied || isHealed()) {
            return false;
        }
        advanceTourniquet(gameTime);
        tourniquetApplied = false;
        tourniquetRemovedGameTime = Math.max(0L, gameTime);
        tourniquetLastUpdateGameTime = Math.max(0L, gameTime);
        rescheduleBleeding(gameTime);
        return true;
    }

    public boolean advanceTourniquet(long gameTime) {
        if (gameTime < 0L) {
            return false;
        }
        if (tourniquetLastUpdateGameTime < 0L || gameTime < tourniquetLastUpdateGameTime) {
            tourniquetLastUpdateGameTime = gameTime;
            return false;
        }

        boolean changed = false;
        if (tourniquetApplied) {
            long elapsedTicks = gameTime - tourniquetLastUpdateGameTime;
            if (elapsedTicks > 0L) {
                tourniquetAccumulatedTicks = saturatingAdd(tourniquetAccumulatedTicks, elapsedTicks);
                changed = true;
            }
            int previousLevel = tourniquetNecrosisLevel;
            updateTourniquetNecrosisFromAccumulation();
            changed |= previousLevel != tourniquetNecrosisLevel;
        } else if (tourniquetRemovedGameTime >= 0L) {
            long recoveryStart = saturatingAdd(
                    tourniquetRemovedGameTime,
                    TOURNIQUET_RECOVERY_DELAY_TICKS
            );
            long recoveryFrom = Math.max(tourniquetLastUpdateGameTime, recoveryStart);
            if (gameTime > recoveryFrom && tourniquetAccumulatedTicks > 0L) {
                tourniquetAccumulatedTicks = Math.max(
                        0L,
                        tourniquetAccumulatedTicks - (gameTime - recoveryFrom)
                );
                changed = true;
            }

            long necrosisRecoveryTicks = switch (tourniquetNecrosisLevel) {
                case 1 -> NECROSIS_ONE_RECOVERY_TICKS;
                case 2 -> NECROSIS_TWO_RECOVERY_TICKS;
                default -> -1L;
            };
            if (necrosisRecoveryTicks > 0L
                    && gameTime >= saturatingAdd(tourniquetRemovedGameTime, necrosisRecoveryTicks)) {
                tourniquetNecrosisLevel = 0;
                syncTourniquetNecrosisTags();
                changed = true;
            }
        }
        tourniquetLastUpdateGameTime = gameTime;
        return changed;
    }

    public boolean setTourniquetAccumulatedTicksForDebug(long accumulatedTicks, long gameTime) {
        if (!tourniquetApplied) {
            return false;
        }
        tourniquetAccumulatedTicks = Math.max(0L, accumulatedTicks);
        tourniquetLastUpdateGameTime = Math.max(0L, gameTime);
        tourniquetNecrosisLevel = tourniquetAccumulatedTicks >= TOURNIQUET_NECROSIS_TWO_TICKS
                ? 2
                : tourniquetAccumulatedTicks >= TOURNIQUET_NECROSIS_ONE_TICKS ? 1 : 0;
        syncTourniquetNecrosisTags();
        return true;
    }

    private void updateTourniquetNecrosisFromAccumulation() {
        int accumulatedLevel = tourniquetAccumulatedTicks >= TOURNIQUET_NECROSIS_TWO_TICKS
                ? 2
                : tourniquetAccumulatedTicks >= TOURNIQUET_NECROSIS_ONE_TICKS ? 1 : 0;
        if (accumulatedLevel > tourniquetNecrosisLevel) {
            tourniquetNecrosisLevel = accumulatedLevel;
            syncTourniquetNecrosisTags();
        }
    }

    private void syncTourniquetNecrosisTags() {
        woundTags.remove(WoundTag.NECROSIS_1);
        woundTags.remove(WoundTag.NECROSIS_2);
        if (woundTags.contains(WoundTag.NECROSIS_3)) {
            return;
        }
        int effectiveNecrosisLevel = Math.max(tourniquetNecrosisLevel, intrinsicNecrosisLevel());
        if (effectiveNecrosisLevel == 1) {
            woundTags.add(WoundTag.NECROSIS_1);
        } else if (effectiveNecrosisLevel == 2) {
            woundTags.add(WoundTag.NECROSIS_2);
        }
    }

    private int intrinsicNecrosisLevel() {
        if (skinGrafted) {
            return 0;
        }
        return type == WoundType.CRUSH && severity >= 3 ? 2 : 0;
    }

    private void rescheduleBleeding(long gameTime) {
        int effectiveBleedingLevel = bleedingLevel(false);
        bleedingTimerLevel = effectiveBleedingLevel;
        nextBleedingGameTime = effectiveBleedingLevel > 0
                ? gameTime + bleedingIntervalTicksFor(effectiveBleedingLevel)
                : -1L;
    }

    public boolean isAccumulationWindowOpen(long gameTime) {
        return gameTime >= createdGameTime && gameTime < windowEndGameTime;
    }

    public void addAccumulatedDamage(float amount, long gameTime) {
        updateAccumulatedDamage(amount, false, false, gameTime);
    }

    public void addGunshotAccumulatedDamage(
            float amount,
            boolean hitFragmentationEligible,
            boolean hitAtCloseRange,
            long gameTime
    ) {
        if (!type.isGunshot()) {
            throw new IllegalStateException("Cannot add gunshot context to " + type);
        }
        updateAccumulatedDamage(amount, hitFragmentationEligible, hitAtCloseRange, gameTime);
    }

    private void updateAccumulatedDamage(
            float amount,
            boolean hitFragmentationEligible,
            boolean hitAtCloseRange,
            long gameTime
    ) {
        int previousBleedingLevel = bleedingLevel(false);
        if (amount > 0.0F) {
            boolean wasDisinfected = disinfectionEndGameTime >= 0L;
            healingProgress = 100.0F;
            // A gunshot instance may combine chest and limb hits. The regional resolver
            // reopens chest treatment only after it confirms another penetrating chest hit.
            if (!pneumothoraxWound) {
                covering = WoundCovering.NONE;
                woundPackingApplied = false;
            }
            icePackApplied = false;
            skinGrafted = false;
            boolean wasDebrided = woundTags.remove(WoundTag.DEBRIDED);
            // Reopen the treated tissue even when the severity does not change.
            woundTags.addAll(tagsFor(type, severity));
            if (wasDebrided || wasDisinfected) {
                infectionOnsetGameTime = gameTime + INFECTION_ONSET_DELAY_TICKS;
                nextInfectionSpreadGameTime = woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1)
                        ? gameTime + INFECTION_SPREAD_INTERVAL_TICKS : -1L;
            }
            transientPainEndGameTime = transientPainEndFor(type, severity, gameTime);
            clearDisinfectionProtection();
        }
        accumulatedDamage = Math.max(0.0F, accumulatedDamage + amount);
        fragmentationEligible |= hitFragmentationEligible;
        closeRangeShot |= hitAtCloseRange;
        int newSeverity = severityFor(type, accumulatedDamage, fragmentationEligible, closeRangeShot);
        if (newSeverity > severity) {
            boolean needsDebridement = woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1);
            boolean infected = woundTags.contains(WoundTag.INFECTED_1);
            boolean debrided = woundTags.contains(WoundTag.DEBRIDED);
            boolean alcoholPain = woundTags.contains(WoundTag.ALCOHOL_PAIN_2)
                    && alcoholPainEndGameTime >= 0L
                    && gameTime < alcoholPainEndGameTime;
            severity = newSeverity;
            woundTags.clear();
            woundTags.addAll(tagsFor(type, severity));
            if (type == WoundType.CRUSH && severity >= 3) {
                icePackApplied = false;
            }
            if (needsDebridement) {
                woundTags.add(WoundTag.NEEDS_DEBRIDEMENT_1);
            }
            if (infected) {
                woundTags.add(WoundTag.INFECTED_1);
            }
            if (alcoholPain) {
                woundTags.add(WoundTag.ALCOHOL_PAIN_2);
            }
            if (debrided) {
                woundTags.add(WoundTag.DEBRIDED);
                woundTags.remove(WoundTag.NEEDS_DEBRIDEMENT_1);
            }
            syncTourniquetNecrosisTags();
            if (!debrided) {
                if (infectionOnsetGameTime < 0L && isNaturallyInfectable(type, severity)) {
                    infectionOnsetGameTime = gameTime + INFECTION_ONSET_DELAY_TICKS;
                }
                if (nextInfectionSpreadGameTime < 0L
                        && woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1)) {
                    nextInfectionSpreadGameTime = gameTime + INFECTION_SPREAD_INTERVAL_TICKS;
                }
            }
            transientPainEndGameTime = transientPainEndFor(type, severity, gameTime);

        }

        int newBleedingLevel = bleedingLevel(false);
        if (newBleedingLevel != previousBleedingLevel) {
            bleedingTimerLevel = newBleedingLevel;
            nextBleedingGameTime = newBleedingLevel > 0
                    ? gameTime + bleedingIntervalTicksFor(newBleedingLevel)
                    : -1L;
        }
    }

    public float advanceBleeding(long gameTime, boolean movementBleedingActive) {
        int effectiveLevel = bleedingLevel(movementBleedingActive);
        if (effectiveLevel <= 0) {
            nextBleedingGameTime = -1L;
            bleedingTimerLevel = 0;
            return 0.0F;
        }

        long intervalTicks = bleedingIntervalTicksFor(effectiveLevel);
        if (nextBleedingGameTime < 0L || bleedingTimerLevel != effectiveLevel) {
            bleedingTimerLevel = effectiveLevel;
            nextBleedingGameTime = gameTime + intervalTicks;
            return 0.0F;
        }
        if (gameTime < nextBleedingGameTime) {
            return 0.0F;
        }

        long completedPulses = 1L + (gameTime - nextBleedingGameTime) / intervalTicks;
        nextBleedingGameTime += completedPulses * intervalTicks;
        return BalanceConfig.bleedingDamage(completedPulses * bleedingDamagePerPulseFor(effectiveLevel));
    }

    public boolean expireTransientTags(long gameTime) {
        boolean changed = false;
        if (transientPainEndGameTime >= 0L && gameTime >= transientPainEndGameTime) {
            transientPainEndGameTime = -1L;
            changed |= woundTags.remove(WoundTag.PAIN_1);
        }
        if (disinfectionEndGameTime >= 0L && gameTime >= disinfectionEndGameTime) {
            long protectionEndGameTime = disinfectionEndGameTime;
            disinfectionEndGameTime = -1L;
            changed |= woundTags.remove(WoundTag.DISINFECTED);
            if (!isDebrided() && !isHealed()) {
                if (infectionOnsetGameTime < 0L) {
                    infectionOnsetGameTime = protectionEndGameTime + INFECTION_ONSET_DELAY_TICKS;
                }
                if (woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1)
                        && nextInfectionSpreadGameTime < 0L) {
                    nextInfectionSpreadGameTime = protectionEndGameTime + INFECTION_SPREAD_INTERVAL_TICKS;
                }
            }
        }
        if (alcoholPainEndGameTime >= 0L && gameTime >= alcoholPainEndGameTime) {
            alcoholPainEndGameTime = -1L;
            changed |= woundTags.remove(WoundTag.ALCOHOL_PAIN_2);
        }
        if (healingPausedUntilGameTime >= 0L && gameTime >= healingPausedUntilGameTime) {
            healingPausedUntilGameTime = -1L;
        }
        return changed;
    }

    public void shiftProgressionDeadlines(long deltaTicks) {
        if (transientPainEndGameTime >= 0L && deltaTicks > 0L) {
            transientPainEndGameTime += deltaTicks;
        }
        if (nextBleedingGameTime >= 0L && deltaTicks > 0L) {
            nextBleedingGameTime += deltaTicks;
        }
        if (infectionOnsetGameTime >= 0L && deltaTicks > 0L) {
            infectionOnsetGameTime += deltaTicks;
        }
        if (nextInfectionSpreadGameTime >= 0L && deltaTicks > 0L) {
            nextInfectionSpreadGameTime += deltaTicks;
        }
        if (disinfectionEndGameTime >= 0L && deltaTicks > 0L) {
            disinfectionEndGameTime += deltaTicks;
        }
        if (alcoholPainEndGameTime >= 0L && deltaTicks > 0L) {
            alcoholPainEndGameTime += deltaTicks;
        }
        if (healingPausedUntilGameTime >= 0L && deltaTicks > 0L) {
            healingPausedUntilGameTime += deltaTicks;
        }
        if (tourniquetLastUpdateGameTime >= 0L && deltaTicks > 0L) {
            tourniquetLastUpdateGameTime += deltaTicks;
        }
        if (tourniquetRemovedGameTime >= 0L && deltaTicks > 0L) {
            tourniquetRemovedGameTime += deltaTicks;
        }
    }

    public float baseHealingPerSecond() {
        return baseHealingPerSecond(false);
    }

    public float baseHealingPerSecond(boolean moving) {
        float naturalRate = switch (type) {
            case BLUNT -> switch (severity) {
                case 1 -> 1.0F;
                case 2 -> 0.5F;
                default -> 0.2F;
            };
            case SHARP -> switch (severity) {
                case 1 -> 1.0F;
                case 2 -> 0.1F;
                default -> 0.0F;
            };
            case PUNCTURE -> switch (severity) {
                case 1 -> 0.5F;
                case 2 -> 0.2F;
                default -> 0.1F;
            };
            case CRUSH -> {
                float baseRate = switch (severity) {
                    case 1 -> 0.8F;
                    case 2 -> 0.3F;
                    default -> 0.1F;
                };
                if (icePackApplied && !moving && severity <= 2) {
                    yield severity == 1 ? 3.0F : 1.0F;
                }
                yield baseRate;
            }
            case FROSTBITE -> switch (severity) {
                case 1 -> 0.5F;
                case 2 -> 0.2F;
                default -> 0.08F;
            };
            case BURN -> switch (severity) {
                case 1 -> 0.8F;
                case 2 -> 0.5F;
                default -> 0.0F;
            };
            case EXPLOSION -> switch (severity) {
                case 1 -> 0.3F;
                case 2 -> 0.2F;
                default -> 0.0F;
            };
            case GUNSHOT_LOW_VELOCITY -> severity == 1 ? 0.4F : 0.0F;
            case GUNSHOT_HIGH_VELOCITY -> switch (severity) {
                case 1 -> 0.3F;
                case 2 -> 0.2F;
                default -> 0.0F;
            };
            case GUNSHOT_SHOTGUN -> severity == 1 ? 0.3F : 0.0F;
        };
        if (skinGrafted && naturalRate <= 0.0F && (type == WoundType.BURN || type == WoundType.EXPLOSION)) {
            naturalRate = 1.0F;
        }
        return covering.isApplied() ? Math.max(covering.healingPerSecond(), naturalRate) : naturalRate;
    }

    public float minimumHealingProgressWithoutSkinGraft() {
        return !skinGrafted && (type == WoundType.EXPLOSION || type == WoundType.FROSTBITE) && severity == 3
                ? 10.0F
                : 0.0F;
    }

    private float minimumHealingProgress() {
        float intrinsicFloor = Math.max(pneumothoraxWound ? 1 : 0, minimumHealingProgressWithoutSkinGraft());
        return woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1) || isInfected()
                ? Math.max(intrinsicFloor, INFECTED_HEALING_PROGRESS_FLOOR)
                : intrinsicFloor;
    }

    public boolean advanceNaturalHealing(float elapsedSeconds) {
        return advanceNaturalHealing(elapsedSeconds, false);
    }

    public boolean advanceNaturalHealing(float elapsedSeconds, boolean moving) {
        return advanceNaturalHealing(elapsedSeconds, moving, Long.MAX_VALUE);
    }

    public boolean advanceNaturalHealing(float elapsedSeconds, boolean moving, long gameTime) {
        if (elapsedSeconds <= 0.0F || healingProgress <= 0.0F) {
            return false;
        }
        if (healingPausedUntilGameTime >= 0L && gameTime < healingPausedUntilGameTime) {
            return false;
        }

        float healingAmount = BalanceConfig.woundRecovery(baseHealingPerSecond(moving)) * elapsedSeconds;
        if (healingAmount <= 0.0F) {
            return false;
        }

        float previousProgress = healingProgress;
        float healingFloor = Math.min(previousProgress, minimumHealingProgress());
        healingProgress = Math.max(
                healingFloor,
                healingProgress - healingAmount
        );
        return healingProgress < previousProgress;
    }

    public boolean isHealed() {
        return healingProgress <= 0.0F;
    }

    public String displayTranslationKey() {
        return "wound.superficialtrauma." + type.serializedName() + ".severity_" + severity;
    }

    public String triageTranslationKey() {
        if (severity >= 3) {
            return "triage.superficialtrauma.immediate";
        }
        if (severity == 2 || woundTags.contains(WoundTag.NEEDS_DEBRIDEMENT_1)) {
            return "triage.superficialtrauma.soon";
        }
        return "triage.superficialtrauma.observe";
    }

    public static int bluntSeverityFor(float accumulatedDamage) {
        return severityFor(WoundType.BLUNT, accumulatedDamage);
    }

    public static int sharpSeverityFor(float accumulatedDamage) {
        return severityFor(WoundType.SHARP, accumulatedDamage);
    }

    public static int burnSeverityFor(float accumulatedDamage) {
        return severityFor(WoundType.BURN, accumulatedDamage);
    }

    public static int explosionSeverityFor(float accumulatedDamage) {
        return severityFor(WoundType.EXPLOSION, accumulatedDamage);
    }

    public static int severityFor(WoundType type, float accumulatedDamage) {
        return severityFor(type, accumulatedDamage, false, false);
    }

    public static int gunshotSeverityFor(
            WoundType type,
            float accumulatedDamage,
            boolean fragmentationEligible,
            boolean closeRangeShot
    ) {
        if (!type.isGunshot()) {
            throw new IllegalArgumentException("Not a gunshot wound type: " + type);
        }
        return severityFor(type, accumulatedDamage, fragmentationEligible, closeRangeShot);
    }

    private static int severityFor(
            WoundType type,
            float accumulatedDamage,
            boolean fragmentationEligible,
            boolean closeRangeShot
    ) {
        // Keep raw accumulated damage in saves/history; apply tuning exactly once at classification.
        accumulatedDamage = BalanceConfig.traumaDamage(accumulatedDamage);
        return switch (type) {
            case BLUNT -> thresholdSeverity(accumulatedDamage, 1.5F, 4.0F, 13.0F);
            case SHARP -> thresholdSeverity(accumulatedDamage, 0.5F, 5.0F, 15.0F);
            case PUNCTURE -> thresholdSeverity(accumulatedDamage, 4.0F, 10.0F, 15.0F);
            case CRUSH -> thresholdSeverity(accumulatedDamage, 2.0F, 6.0F, 12.0F);
            case FROSTBITE -> thresholdSeverity(accumulatedDamage, 6.0F, 12.0F, 16.0F);
            case BURN -> thresholdSeverity(accumulatedDamage, 0.0F, 5.0F, 16.0F);
            case EXPLOSION -> thresholdSeverity(accumulatedDamage, 4.0F, 8.0F, 16.0F);
            case GUNSHOT_LOW_VELOCITY -> cappedGunshotSeverity(
                    accumulatedDamage,
                    6.0F,
                    15.0F,
                    fragmentationEligible
            );
            case GUNSHOT_HIGH_VELOCITY -> cappedGunshotSeverity(
                    accumulatedDamage,
                    10.0F,
                    12.0F,
                    fragmentationEligible
            );
            case GUNSHOT_SHOTGUN -> cappedGunshotSeverity(
                    accumulatedDamage,
                    8.0F,
                    8.0F,
                    closeRangeShot
            );
        };
    }

    private static int cappedGunshotSeverity(float damage, float levelTwo, float levelThree, boolean levelThreeEligible) {
        if (!Float.isFinite(damage) || damage <= 0.0F) {
            return 0;
        }
        if (damage < levelTwo) {
            return 1;
        }
        if (damage < levelThree || !levelThreeEligible) {
            return 2;
        }
        return 3;
    }

    private static int thresholdSeverity(float damage, float levelOne, float levelTwo, float levelThree) {
        if (damage <= 0.0F || damage < levelOne) {
            return 0;
        }
        if (damage < levelTwo) {
            return 1;
        }
        if (damage < levelThree) {
            return 2;
        }
        return 3;
    }

    private static EnumSet<WoundTag> tagsFor(WoundType type, int severity) {
        return switch (type) {
            case BLUNT -> switch (severity) {
                case 2 -> EnumSet.of(WoundTag.FATIGUE_1, WoundTag.PAIN_1);
                case 3 -> EnumSet.of(WoundTag.FATIGUE_1, WoundTag.PAIN_1, WoundTag.MOVEMENT_BLEEDING_1);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case SHARP -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.PAIN_1);
                case 2 -> EnumSet.of(WoundTag.BLEEDING_2, WoundTag.PAIN_1);
                case 3 -> EnumSet.of(WoundTag.BLEEDING_3, WoundTag.PAIN_3);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case PUNCTURE -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.BLEEDING_1, WoundTag.PAIN_1);
                case 2 -> EnumSet.of(WoundTag.BLEEDING_2, WoundTag.PAIN_2);
                case 3 -> EnumSet.of(WoundTag.BLEEDING_3, WoundTag.PAIN_3);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case CRUSH -> switch (severity) {
                case 2 -> EnumSet.of(WoundTag.PAIN_2);
                case 3 -> EnumSet.of(WoundTag.PAIN_3, WoundTag.BLEEDING_1, WoundTag.NECROSIS_2);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case FROSTBITE -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.PAIN_1);
                case 2 -> EnumSet.of(WoundTag.PAIN_3);
                case 3 -> EnumSet.of(WoundTag.PAIN_1, WoundTag.NECROSIS_3, WoundTag.NEEDS_DEBRIDEMENT_1);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case BURN -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.PAIN_2);
                case 2 -> EnumSet.of(WoundTag.PAIN_3, WoundTag.NEEDS_DEBRIDEMENT_1);
                case 3 -> EnumSet.of(WoundTag.NECROSIS_3, WoundTag.NEEDS_DEBRIDEMENT_1);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case EXPLOSION -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.NEEDS_DEBRIDEMENT_1, WoundTag.PAIN_1);
                case 2 -> EnumSet.of(WoundTag.NEEDS_DEBRIDEMENT_1, WoundTag.PAIN_1, WoundTag.BLEEDING_1);
                case 3 -> EnumSet.of(
                        WoundTag.NECROSIS_3,
                        WoundTag.NEEDS_DEBRIDEMENT_1,
                        WoundTag.BLEEDING_2,
                        WoundTag.PAIN_2
                );
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case GUNSHOT_LOW_VELOCITY -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.BLEEDING_1, WoundTag.PAIN_1);
                case 2 -> EnumSet.of(WoundTag.BLEEDING_3, WoundTag.PAIN_2);
                case 3 -> EnumSet.of(WoundTag.BLEEDING_3, WoundTag.PAIN_3);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case GUNSHOT_HIGH_VELOCITY -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.BLEEDING_2, WoundTag.PAIN_1);
                case 2 -> EnumSet.of(WoundTag.BLEEDING_3, WoundTag.PAIN_1);
                case 3 -> EnumSet.of(WoundTag.BLEEDING_4, WoundTag.PAIN_2);
                default -> EnumSet.noneOf(WoundTag.class);
            };
            case GUNSHOT_SHOTGUN -> switch (severity) {
                case 1 -> EnumSet.of(WoundTag.BLEEDING_2, WoundTag.PAIN_2);
                case 2 -> EnumSet.of(WoundTag.BLEEDING_2, WoundTag.PAIN_2);
                case 3 -> EnumSet.of(WoundTag.BLEEDING_4, WoundTag.PAIN_3);
                default -> EnumSet.noneOf(WoundTag.class);
            };
        };
    }

    private static long transientPainEndFor(WoundType type, int severity, long createdGameTime) {
        return type == WoundType.SHARP && severity == 1
                ? createdGameTime + SHARP_LEVEL_ONE_PAIN_TICKS
                : -1L;
    }

    private static long infectionOnsetFor(WoundType type, int severity, long createdGameTime) {
        return severity > 0
                ? createdGameTime + INFECTION_ONSET_DELAY_TICKS
                : -1L;
    }

    private static long debridementInfectionFor(
            WoundType type,
            int severity,
            Set<WoundTag> tags,
            long createdGameTime
    ) {
        return severity > 0 && tags.contains(WoundTag.NEEDS_DEBRIDEMENT_1)
                ? createdGameTime + INFECTION_SPREAD_INTERVAL_TICKS
                : -1L;
    }

    private static boolean isNaturallyInfectable(WoundType type, int severity) {
        return severity > 0;
    }

    private static int bleedingLevel(Set<WoundTag> tags, boolean movementBleedingActive) {
        int level = 0;
        for (WoundTag tag : tags) {
            if (tag == WoundTag.MOVEMENT_BLEEDING_1 && !movementBleedingActive) {
                continue;
            }
            level = Math.max(level, tag.bleedingLevel());
        }
        return level;
    }

    private static long bleedingIntervalTicksFor(int bleedingLevel) {
        return switch (bleedingLevel) {
            case 1 -> 10L * 20L;
            case 2 -> 7L * 20L;
            case 3 -> 5L * 20L;
            case 4 -> 6L * 20L;
            default -> throw new IllegalArgumentException("Unsupported bleeding level: " + bleedingLevel);
        };
    }

    private static float bleedingDamagePerPulseFor(int bleedingLevel) {
        return bleedingLevel == 4 ? 2.0F : 1.0F;
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        if (type.isGunshot()) tag.putString("GunshotAmmoId", gunshotAmmoId);
        for (GunshotRegion region : gunshotRegions) {
            tag.putBoolean("GunshotRegion_" + region.serializedName(), true);
        }
        tag.putUUID(TAG_ID, id);
        tag.putString(TAG_TYPE, type.serializedName());
        tag.putInt(TAG_SEVERITY, severity);
        tag.putFloat(TAG_ACCUMULATED_DAMAGE, accumulatedDamage);
        tag.putFloat(TAG_HEALING_PROGRESS, healingProgress);
        tag.putLong(TAG_CREATED_GAME_TIME, createdGameTime);
        tag.putLong(TAG_WINDOW_END_GAME_TIME, windowEndGameTime);
        tag.putLong(TAG_TRANSIENT_PAIN_END_GAME_TIME, transientPainEndGameTime);
        tag.putLong(TAG_NEXT_BLEEDING_GAME_TIME, nextBleedingGameTime);
        tag.putInt(TAG_BLEEDING_TIMER_LEVEL, bleedingTimerLevel);
        tag.putBoolean(TAG_FRAGMENTATION_ELIGIBLE, fragmentationEligible);
        tag.putBoolean(TAG_CLOSE_RANGE_SHOT, closeRangeShot);
        tag.putBoolean(TAG_ICE_PACK_APPLIED, icePackApplied);
        tag.putBoolean(TAG_SKIN_GRAFTED, skinGrafted);
        tag.putString(TAG_COVERING, covering.serializedName());
        tag.putBoolean(TAG_TEMPORARY_DRESSING, covering == WoundCovering.TEMPORARY_DRESSING);
        tag.putBoolean(TAG_WOUND_PACKING, woundPackingApplied);
        tag.putBoolean("PneumothoraxWound", pneumothoraxWound);
        tag.putBoolean("ChestSealApplied", chestSealApplied);
        tag.putBoolean(TAG_TOURNIQUET, tourniquetApplied);
        tag.putLong(TAG_TOURNIQUET_ACCUMULATED_TICKS, tourniquetAccumulatedTicks);
        tag.putLong(TAG_TOURNIQUET_LAST_UPDATE_GAME_TIME, tourniquetLastUpdateGameTime);
        tag.putLong(TAG_TOURNIQUET_REMOVED_GAME_TIME, tourniquetRemovedGameTime);
        tag.putInt(TAG_TOURNIQUET_NECROSIS_LEVEL, tourniquetNecrosisLevel);
        tag.putLong(TAG_INFECTION_ONSET_GAME_TIME, infectionOnsetGameTime);
        tag.putLong(TAG_NEXT_INFECTION_SPREAD_GAME_TIME, nextInfectionSpreadGameTime);
        tag.putFloat(TAG_INFECTION_CONTRIBUTION, infectionContribution);
        tag.putLong(TAG_DISINFECTION_END_GAME_TIME, disinfectionEndGameTime);
        tag.putLong(TAG_ALCOHOL_PAIN_END_GAME_TIME, alcoholPainEndGameTime);
        tag.putLong(TAG_HEALING_PAUSED_UNTIL_GAME_TIME, healingPausedUntilGameTime);

        ListTag woundTagList = new ListTag();
        for (WoundTag woundTag : woundTags) {
            woundTagList.add(StringTag.valueOf(woundTag.serializedName()));
        }
        tag.put(TAG_WOUND_TAGS, woundTagList);
        return tag;
    }

    public static WoundInstance deserializeNBT(CompoundTag tag) {
        WoundType type = WoundType.fromSerializedName(tag.getString(TAG_TYPE));
        int severity = tag.getInt(TAG_SEVERITY);
        EnumSet<WoundTag> woundTags = EnumSet.noneOf(WoundTag.class);
        ListTag woundTagList = tag.getList(TAG_WOUND_TAGS, Tag.TAG_STRING);
        for (int i = 0; i < woundTagList.size(); i++) {
            try {
                woundTags.add(WoundTag.fromSerializedName(woundTagList.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // Unknown future tags are ignored by this schema version.
            }
        }
        boolean hasTransientPainMetadata = tag.contains(TAG_TRANSIENT_PAIN_END_GAME_TIME, Tag.TAG_ANY_NUMERIC);
        if (woundTags.isEmpty() && !hasTransientPainMetadata) {
            woundTags.addAll(tagsFor(type, severity));
        }

        UUID id = tag.hasUUID(TAG_ID) ? tag.getUUID(TAG_ID) : UUID.randomUUID();
        WoundCovering covering = tag.contains(TAG_COVERING, Tag.TAG_STRING)
                ? WoundCovering.fromSerializedName(tag.getString(TAG_COVERING))
                : tag.getBoolean(TAG_TEMPORARY_DRESSING)
                        ? WoundCovering.TEMPORARY_DRESSING
                        : WoundCovering.NONE;
        long createdGameTime = tag.getLong(TAG_CREATED_GAME_TIME);
        long infectionOnsetGameTime = tag.contains(TAG_INFECTION_ONSET_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_INFECTION_ONSET_GAME_TIME)
                : infectionOnsetFor(type, severity, createdGameTime);
        long nextInfectionSpreadGameTime = tag.contains(TAG_NEXT_INFECTION_SPREAD_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_NEXT_INFECTION_SPREAD_GAME_TIME)
                : debridementInfectionFor(type, severity, woundTags, createdGameTime);
        float infectionContribution = tag.contains(TAG_INFECTION_CONTRIBUTION, Tag.TAG_ANY_NUMERIC)
                ? Math.max(0.0F, tag.getFloat(TAG_INFECTION_CONTRIBUTION))
                : woundTags.contains(WoundTag.INFECTED_1) ? 1.5F : 0.0F;
        WoundInstance restored = new WoundInstance(
                id,
                type,
                severity,
                tag.getFloat(TAG_ACCUMULATED_DAMAGE),
                tag.contains(TAG_HEALING_PROGRESS, Tag.TAG_FLOAT) ? tag.getFloat(TAG_HEALING_PROGRESS) : 100.0F,
                createdGameTime,
                tag.getLong(TAG_WINDOW_END_GAME_TIME),
                woundTags,
                hasTransientPainMetadata
                        ? tag.getLong(TAG_TRANSIENT_PAIN_END_GAME_TIME)
                        : transientPainEndFor(type, severity, tag.getLong(TAG_CREATED_GAME_TIME)),
                tag.contains(TAG_NEXT_BLEEDING_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                        ? tag.getLong(TAG_NEXT_BLEEDING_GAME_TIME)
                        : -1L,
                tag.contains(TAG_BLEEDING_TIMER_LEVEL, Tag.TAG_ANY_NUMERIC)
                        ? tag.getInt(TAG_BLEEDING_TIMER_LEVEL)
                        : 0,
                tag.getBoolean(TAG_FRAGMENTATION_ELIGIBLE),
                tag.getBoolean(TAG_CLOSE_RANGE_SHOT),
                tag.getBoolean(TAG_ICE_PACK_APPLIED),
                covering,
                tag.getBoolean(TAG_WOUND_PACKING),
                tag.getBoolean(TAG_TOURNIQUET),
                tag.contains(TAG_TOURNIQUET_ACCUMULATED_TICKS, Tag.TAG_ANY_NUMERIC)
                        ? Math.max(0L, tag.getLong(TAG_TOURNIQUET_ACCUMULATED_TICKS))
                        : 0L,
                tag.contains(TAG_TOURNIQUET_LAST_UPDATE_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                        ? tag.getLong(TAG_TOURNIQUET_LAST_UPDATE_GAME_TIME)
                        : -1L,
                tag.contains(TAG_TOURNIQUET_REMOVED_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                        ? tag.getLong(TAG_TOURNIQUET_REMOVED_GAME_TIME)
                        : -1L,
                tag.contains(TAG_TOURNIQUET_NECROSIS_LEVEL, Tag.TAG_ANY_NUMERIC)
                        ? tag.getInt(TAG_TOURNIQUET_NECROSIS_LEVEL)
                        : woundTags.contains(WoundTag.NECROSIS_2) ? 2
                        : woundTags.contains(WoundTag.NECROSIS_1) ? 1 : 0,
                infectionOnsetGameTime,
                nextInfectionSpreadGameTime,
                infectionContribution,
                tag.contains(TAG_DISINFECTION_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                        ? tag.getLong(TAG_DISINFECTION_END_GAME_TIME)
                        : -1L,
                tag.contains(TAG_ALCOHOL_PAIN_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                        ? tag.getLong(TAG_ALCOHOL_PAIN_END_GAME_TIME)
                        : -1L,
                tag.contains(TAG_HEALING_PAUSED_UNTIL_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                        ? tag.getLong(TAG_HEALING_PAUSED_UNTIL_GAME_TIME)
                        : -1L,
                tag.getBoolean(TAG_SKIN_GRAFTED)
        );
        if (type.isGunshot()) {
            restored.setGunshotAmmoId(tag.getString("GunshotAmmoId"));
            if (tag.getBoolean("PneumothoraxWound")) restored.markPneumothoraxWound();
            restored.chestSealApplied = restored.pneumothoraxWound && tag.getBoolean("ChestSealApplied");
            for (GunshotRegion region : GunshotRegion.values()) {
                if (tag.getBoolean("GunshotRegion_" + region.serializedName())) restored.addGunshotRegion(region);
            }
        }
        return restored;
    }

    public Set<GunshotRegion> gunshotRegions() {
        return Collections.unmodifiableSet(gunshotRegions);
    }

    public String gunshotAmmoId() { return gunshotAmmoId; }

    public void setGunshotAmmoId(String ammoId) {
        gunshotAmmoId = ammoId == null || ammoId.isBlank() ? "none" : ammoId;
    }

    public void addGunshotRegion(GunshotRegion region) {
        if (type.isGunshot() && region != null) gunshotRegions.add(region);
    }

    public void clearGunshotRegions() { gunshotRegions.clear(); }

    private static long saturatingAdd(long value, long increment) {
        if (increment <= 0L) {
            return value;
        }
        return value > Long.MAX_VALUE - increment ? Long.MAX_VALUE : value + increment;
    }
}
