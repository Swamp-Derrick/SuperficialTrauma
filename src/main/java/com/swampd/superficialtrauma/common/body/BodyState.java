package com.swampd.superficialtrauma.common.body;

import com.swampd.superficialtrauma.common.config.BalanceConfig;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.common.damage.DamageClassification;
import com.swampd.superficialtrauma.common.damage.BulletHitLocation;
import com.swampd.superficialtrauma.common.damage.DamageKind;
import com.swampd.superficialtrauma.common.damage.DamageWindow;
import com.swampd.superficialtrauma.common.damage.GunshotRegion;
import com.swampd.superficialtrauma.common.medication.DrugDose;
import com.swampd.superficialtrauma.common.medication.MedicationType;
import com.swampd.superficialtrauma.common.wound.WoundDisinfectant;
import com.swampd.superficialtrauma.common.wound.WoundInstance;
import com.swampd.superficialtrauma.common.wound.WoundCovering;
import com.swampd.superficialtrauma.common.wound.WoundTag;
import com.swampd.superficialtrauma.common.wound.WoundType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.util.INBTSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

public final class BodyState implements INBTSerializable<CompoundTag> {
    public static final int CURRENT_DATA_VERSION = 37;
    public static final int MAX_WOUNDS = 8;
    public static final int MAX_WOUND_HISTORY = 6;
    public static final long DAMAGE_WINDOW_TICKS = 20L * 20L;
    public static final long WOUND_PROGRESSION_INTERVAL_TICKS = 20L;
    public static final long STRESS_DURATION_TICKS = 20L * 20L;
    public static final long PARACETAMOL_ONE_SHOCK_PROTECTION_TICKS = 40L * 20L;
    public static final long PARACETAMOL_TWO_SHOCK_PROTECTION_TICKS = 50L * 20L;
    public static final long PARACETAMOL_THREE_SHOCK_PROTECTION_TICKS = 55L * 20L;
    public static final long OPIOID_SHOCK_PROTECTION_TICKS = 60L * 20L;
    public static final int OPIOID_SHOCK_PROTECTION_PAUSE_LAYERS = 2;
    public static final long PAIN_RECOVERY_INTERVAL_TICKS = 4L * 20L;
    public static final int MAX_PAIN_RECOVERY_WOUND_LAYERS = 8;
    public static final int MAX_OPIOID_PAIN_RECOVERY_WOUND_LAYERS = 2;
    public static final long MOVEMENT_BLEEDING_LINGER_TICKS = 2L * 20L;
    public static final float TRAUMATIC_SHOCK_PAIN_THRESHOLD = 20.0F;
    public static final float TRAUMATIC_SHOCK_AWAKENING_PAIN_THRESHOLD = 15.0F;
    public static final long SHOCK_WARNING_DURATION_TICKS = 10L * 20L;
    public static final float INITIAL_INCAPACITATED_BLOOD_OXYGEN = 20.0F;
    public static final float MAX_BLOOD_OXYGEN = 30.0F;
    public static final long BLOOD_OXYGEN_POINT_DURATION_TICKS = 9L * 20L;
    public static final long CARDIAC_ARREST_DURATION_TICKS = 180L * 20L;
    public static final long VENTRICULAR_FIBRILLATION_DURATION_TICKS = 60L * 20L;
    public static final double CPR_SUCCESS_CHANCE_PER_SECOND = 0.001708D;
    public static final double CPR_VENTRICULAR_FIBRILLATION_CHANCE = 0.70D;
    public static final float POST_RESUSCITATION_BLOOD_OXYGEN = 10.0F;
    public static final long DOWNED_DAMAGE_TICKS_PER_POINT = 10L * 20L;
    public static final long INFECTION_SETTLEMENT_INTERVAL_TICKS = 60L * 20L;
    public static final long CEFTRIAXONE_INFECTION_REDUCTION_INTERVAL_TICKS = 40L * 20L;
    public static final long AWAKENING_DURATION_TICKS = 20L * 20L;
    public static final long AWAKENING_RECOVERY_VISUAL_DURATION_TICKS = 5L * 20L;
    public static final long AWAKENING_RECOVERY_SLOWDOWN_GRACE_TICKS = 1L * 20L;
    public static final long AWAKENING_RECOVERY_DURATION_TICKS =
            AWAKENING_RECOVERY_VISUAL_DURATION_TICKS + AWAKENING_RECOVERY_SLOWDOWN_GRACE_TICKS;
    public static final long INFUSION_DURATION_TICKS = 30L * 20L;
    public static final long INFUSION_PULSE_INTERVAL_TICKS = 20L;
    public static final float DRUG_NAUSEA_THRESHOLD = 14.0F;
    public static final float OVERDOSE_THRESHOLD = 20.0F;
    public static final float OVERDOSE_AWAKENING_THRESHOLD = 8.0F;
    public static final int MAX_ACTIVE_DRUG_DOSES = 64;
    public static final int MIN_HEART_RATE_LEVEL = -3;
    public static final int MAX_HEART_RATE_LEVEL = 3;
    public static final long HEART_RATE_RECOVERY_DELAY_TICKS = 30L * 20L;
    public static final long HEART_RATE_RECOVERY_INTERVAL_TICKS = 30L * 20L;
    public static final int EPINEPHRINE_COUNTDOWN_SLOWDOWN_DENOMINATOR = 6;
    public static final int MAX_EFFECTIVE_EPINEPHRINE_COUNTDOWN_LAYERS = 2;
    public static final double EPINEPHRINE_DEFIBRILLATION_BONUS_PER_LAYER = 0.10D;
    public static final float MIN_RESPIRATORY_DISTRESS = -10.0F;
    public static final float MIN_BASE_RESPIRATORY_DISTRESS = 0.0F;
    public static final float MAX_RESPIRATORY_DISTRESS = 20.0F;
    public static final float RESPIRATORY_DISTRESS_DISPLAY_THRESHOLD = 5.0F;
    public static final float RESPIRATORY_DISTRESS_BRADYCARDIA_THRESHOLD = 10.0F;
    public static final float RESPIRATORY_DISTRESS_COLLAPSE_THRESHOLD = 20.0F;
    public static final float RESPIRATORY_DISTRESS_AWAKENING_THRESHOLD = 3.0F;
    public static final float RESPIRATORY_DISTRESS_NATURAL_RECOVERY_PER_SECOND = 0.08F;
    public static final float RESPIRATORY_DISTRESS_EPINEPHRINE_RECOVERY_PER_LAYER_PER_SECOND = 0.4F;
    public static final float RESPIRATORY_DISTRESS_ASSISTED_RECOVERY_PER_SECOND = 1.0F;
    public static final int MAX_ORGANOPHOSPHATE_POISONING_STAGE = 3;
    public static final long ORGANOPHOSPHATE_STAGE_ONE_MIN_TICKS = 30L * 20L;
    public static final long ORGANOPHOSPHATE_STAGE_ONE_MAX_TICKS = 60L * 20L;
    public static final long ORGANOPHOSPHATE_STAGE_TWO_MIN_TICKS = 60L * 20L;
    public static final long ORGANOPHOSPHATE_STAGE_TWO_MAX_TICKS = 120L * 20L;
    public static final long ORGANOPHOSPHATE_REPEAT_EXPOSURE_MIN_REDUCTION_TICKS = 20L * 20L;
    public static final long ORGANOPHOSPHATE_REPEAT_EXPOSURE_MAX_REDUCTION_TICKS = 30L * 20L;

    private static final String TAG_DATA_VERSION = "DataVersion";
    private static final String TAG_REVISION = "Revision";
    private static final String TAG_LIFE_STATE = "LifeState";
    private static final String TAG_COLLAPSE_REASON = "CollapseReason";
    private static final String TAG_BASE_PAIN = "BasePain";
    private static final String LEGACY_TAG_PAIN = "Pain";
    private static final String TAG_INFECTION = "Infection";
    private static final String TAG_NEXT_INFECTION_SETTLEMENT_GAME_TIME = "NextInfectionSettlementGameTime";
    private static final String TAG_NEXT_CEFTRIAXONE_INFECTION_REDUCTION_GAME_TIME =
            "NextCeftriaxoneInfectionReductionGameTime";
    private static final String TAG_FIRST_AID_SKILL = "FirstAidSkill";
    private static final String TAG_SURGERY_SKILL = "SurgerySkill";
    private static final String TAG_FORENSIC_SKILL = "ForensicSkill";
    private static final String TAG_BLOOD_DRUG_CONCENTRATION = "BloodDrugConcentration";
    private static final String TAG_ACTIVE_DRUG_DOSES = "ActiveDrugDoses";
    private static final String TAG_HEART_RATE_LEVEL = "HeartRateLevel";
    private static final String TAG_NEXT_HEART_RATE_RECOVERY_GAME_TIME = "NextHeartRateRecoveryGameTime";
    private static final String TAG_HEART_RATE_RECOVERY_PAUSED_AT_GAME_TIME =
            "HeartRateRecoveryPausedAtGameTime";
    private static final String TAG_BASE_RESPIRATORY_DISTRESS = "BaseRespiratoryDistress";
    private static final String TAG_LAST_RESPIRATORY_DISTRESS_PROGRESSION_GAME_TIME =
            "LastRespiratoryDistressProgressionGameTime";
    private static final String TAG_ORGANOPHOSPHATE_POISONING_STAGE = "OrganophosphatePoisoningStage";
    private static final String TAG_ORGANOPHOSPHATE_NEXT_PROGRESSION_GAME_TIME =
            "OrganophosphateNextProgressionGameTime";
    private static final String TAG_ORGANOPHOSPHATE_PENDING_REDUCTION_TICKS =
            "OrganophosphatePendingReductionTicks";
    private static final String TAG_ADRENALINE_LEVEL = "AdrenalineLevel";
    private static final String TAG_BLOOD_OXYGEN = "BloodOxygen";
    private static final String TAG_BLOOD_OXYGEN_DEADLINE = "BloodOxygenDeadlineGameTime";
    private static final String TAG_BRAIN_DEATH_DEADLINE = "BrainDeathDeadlineGameTime";
    private static final String TAG_CARDIAC_ARREST_EVENT_ID = "CardiacArrestEventId";
    private static final String TAG_ACCUMULATED_CPR_SECONDS = "AccumulatedCprSeconds";
    private static final String TAG_VENTRICULAR_FIBRILLATION_END_GAME_TIME =
            "VentricularFibrillationEndGameTime";
    private static final String TAG_DEFIBRILLATION_ATTEMPT_MASK = "DefibrillationAttemptMask";
    private static final String TAG_AWAKENING_END_GAME_TIME = "AwakeningEndGameTime";
    private static final String TAG_AWAKENING_RETRY_GAME_TIME = "AwakeningRetryGameTime";
    private static final String TAG_AWAKENING_RECOVERY_END_GAME_TIME = "AwakeningRecoveryEndGameTime";
    private static final String TAG_RESUSCITATION_CONTRIBUTORS = "ResuscitationContributors";
    private static final String TAG_CONTRIBUTOR_PLAYER_ID = "PlayerId";
    private static final String TAG_CONTRIBUTOR_PLAYER_NAME = "PlayerName";
    private static final String TAG_INFUSION_TYPE = "InfusionType";
    private static final String TAG_INFUSION_END_GAME_TIME = "InfusionEndGameTime";
    private static final String TAG_NEXT_INFUSION_PULSE_GAME_TIME = "NextInfusionPulseGameTime";
    private static final String TAG_DOWNED_GAME_TIME = "DownedGameTime";
    private static final String TAG_DOWNED_BODY_YAW = "DownedBodyYaw";
    private static final String TAG_DOWNED_POSTURE = "DownedPosture";
    private static final String TAG_DOWNED_FALL_DIRECTION = "DownedFallDirection";
    private static final String TAG_WOUNDS = "Wounds";
    private static final String TAG_WOUND_HISTORY = "WoundHistory";
    private static final String TAG_DOWNING_HIT = "DowningHit";
    private static final String TAG_VOLUNTARY_DEATH = "VoluntaryDeath";
    private static final String TAG_ADMINISTRATIVE_DEATH = "AdministrativeDeath";
    private static final String TAG_DAMAGE_WINDOWS = "DamageWindows";
    private static final String TAG_LAST_WOUND_PROGRESSION_GAME_TIME = "LastWoundProgressionGameTime";
    private static final String TAG_STRESS_END_GAME_TIME = "StressEndGameTime";
    private static final String TAG_LAST_TRAUMATIC_DAMAGE_GAME_TIME = "LastTraumaticDamageGameTime";
    private static final String TAG_TRAUMATIC_SHOCK_PROTECTION_END_GAME_TIME = "TraumaticShockProtectionEndGameTime";
    private static final String TAG_TRAUMATIC_SHOCK_PROTECTION_PAUSED_AT_GAME_TIME = "TraumaticShockProtectionPausedAtGameTime";
    private static final String TAG_NEXT_PAIN_RECOVERY_GAME_TIME = "NextPainRecoveryGameTime";
    private static final String TAG_PROGRESSION_PAUSED_AT_GAME_TIME = "ProgressionPausedAtGameTime";
    private static final String TAG_MOVEMENT_BLEEDING_END_GAME_TIME = "MovementBleedingEndGameTime";
    private static final String TAG_MOVEMENT_BLEEDING_ACTIVE = "MovementBleedingActive";
    private static final String TAG_SHOCK_WARNING_END_GAME_TIME = "ShockWarningEndGameTime";
    private static final String TAG_LAST_FINAL_DAMAGE = "LastFinalDamage";
    private static final String TAG_LAST_DAMAGE_TYPE = "LastDamageType";
    private static final String TAG_LAST_DAMAGE_KIND = "LastDamageKind";
    private static final String TAG_LAST_DAMAGE_REASON = "LastDamageReason";
    private static final String TAG_LAST_PROJECTILE_ENTITY_ID = "LastProjectileEntityId";
    private static final String TAG_LAST_AMMO_ID = "LastAmmoId";
    private static final String TAG_LAST_WEAPON_ID = "LastWeaponId";
    private static final String TAG_LAST_ATTACKER_DISTANCE = "LastAttackerDistance";
    private static final String TAG_LAST_DAMAGE_GAME_TIME = "LastDamageGameTime";

    private long revision;
    private BodyLifeState lifeState;
    private CollapseReason collapseReason;
    private float basePain;
    private float infection;
    private long nextInfectionSettlementGameTime;
    private long nextCeftriaxoneInfectionReductionGameTime;
    private boolean firstAidSkill;
    private boolean surgerySkill;
    private boolean forensicSkill;
    private float bloodDrugConcentration;
    private final List<DrugDose> activeDrugDoses = new ArrayList<>();
    private int heartRateLevel;
    private long nextHeartRateRecoveryGameTime;
    private long heartRateRecoveryPausedAtGameTime;
    private float baseRespiratoryDistress;
    private long lastRespiratoryDistressProgressionGameTime;
    private int organophosphatePoisoningStage;
    private long organophosphateNextProgressionGameTime;
    private long organophosphatePendingReductionTicks;
    private int adrenalineLevel;
    private float bloodOxygen;
    private long bloodOxygenDeadlineGameTime;
    private long brainDeathDeadlineGameTime;
    private long lastEpinephrineCountdownGameTime;
    private int epinephrineCountdownRemainder;
    private UUID cardiacArrestEventId;
    private int accumulatedCprSeconds;
    private long ventricularFibrillationEndGameTime;
    private int defibrillationAttemptMask;
    private long awakeningEndGameTime;
    private long awakeningRetryGameTime;
    private long awakeningRecoveryEndGameTime;
    private final LinkedHashMap<UUID, String> resuscitationContributors = new LinkedHashMap<>();
    private InfusionType infusionType;
    private long infusionEndGameTime;
    private long nextInfusionPulseGameTime;
    private long downedGameTime;
    private float downedBodyYaw;
    private DownedPosture downedPosture;
    private DownedFallDirection downedFallDirection;
    private final List<WoundInstance> wounds = new ArrayList<>();
    private final SeriousTraumaState seriousTrauma = new SeriousTraumaState();
    private final PackingInstability packingInstability = new PackingInstability();
    private boolean packingDropNotice;
    public PackingInstability packingInstability() { return packingInstability; }

    public boolean consumePackingDropNotice() {
        boolean notice = packingDropNotice;
        packingDropNotice = false;
        return notice;
    }

    public boolean advanceInstability(long now, boolean strenuous) {
        if (lifeState == BodyLifeState.BRAIN_DEAD) return false;
        if (packingInstability.tick(now, strenuous)) return dropUnsecuredPacking(now);
        return false;
    }

    public void recordExternalInjury(float damage, long now, boolean penetratingChestHit) {
        if (!Float.isFinite(damage) || damage <= 0) return;
        seriousTrauma.externalInjury(now);
        if (packingInstability.externalDamage(damage, now)) dropUnsecuredPacking(now);
        // Downed players intentionally do not create new wound instances, but their
        // existing chest seal can still be damaged by a confirmed penetrating chest hit.
        if (!canAct() && penetratingChestHit) {
            wounds.stream().filter(WoundInstance::pneumothoraxWound).forEach(w -> w.reopenChest(now));
            refreshPneumothoraxSeal();
        }
        markChanged();
    }

    private boolean dropUnsecuredPacking(long now) {
        boolean dropped = false;
        for (var wound : wounds) {
            if (wound.woundPackingApplied() && !wound.packingSecured()) dropped |= wound.removeWoundPacking(now);
        }
        if (dropped) {
            packingDropNotice = true;
            refreshPneumothoraxSeal();
            markChanged();
        }
        return dropped;
    }

    public boolean hasOpenPneumothorax() { return seriousTrauma.openPneumothorax(); }

    private void preserveRespiratoryBurden() {
        baseRespiratoryDistress = clamp(Math.max(baseRespiratoryDistress,
                respiratoryDistress() - dynamicRespiratoryDistressContribution()), 0, MAX_RESPIRATORY_DISTRESS);
    }

    private boolean refreshPneumothoraxSeal() {
        boolean closed = wounds.stream().anyMatch(WoundInstance::chestClosed);
        if (seriousTrauma.sealed() && !closed) preserveRespiratoryBurden();
        boolean changed = seriousTrauma.updateSeal(closed, respiratoryDistress());
        if (changed) markChanged();
        return changed;
    }

    public boolean applyChestSeal(UUID woundId, long now) {
        var wound = wound(woundId).orElse(null);
        if (!seriousTrauma.hasPneumothorax() || wound == null || !wound.applyChestSeal()) return false;
        refreshPneumothoraxSeal();
        markChanged();
        return true;
    }

    public boolean repairPneumothorax(UUID woundId, long now) {
        var wound = wound(woundId).orElse(null);
        if (!seriousTrauma.hasPneumothorax() || wound == null || !wound.pneumothoraxWound()) return false;
        preserveRespiratoryBurden();
        seriousTrauma.curePneumothorax();
        wounds.forEach(WoundInstance::clearPneumothoraxWound);
        markChanged();
        return true;
    }
    private final List<WoundHistoryEntry> woundHistory = new ArrayList<>();
    private DowningHitRecord downingHitRecord;
    private boolean voluntaryDeath;
    private boolean administrativeDeath;
    private final EnumMap<WoundType, DamageWindow> damageWindows = new EnumMap<>(WoundType.class);
    private long lastWoundProgressionGameTime;
    private long stressEndGameTime;
    private long lastTraumaticDamageGameTime;
    private long traumaticShockProtectionEndGameTime;
    private long traumaticShockProtectionPausedAtGameTime;
    private long nextPainRecoveryGameTime;
    private long progressionPausedAtGameTime;
    private long movementBleedingEndGameTime;
    private boolean movementBleedingActive;
    private long shockWarningEndGameTime;
    private float lastFinalDamage;
    private String lastDamageType;
    private DamageKind lastDamageKind;
    private String lastDamageReason;
    private String lastProjectileEntityId;
    private String lastAmmoId;
    private String lastWeaponId;
    private String lastWeaponDisplayNameJson;
    private double lastAttackerDistance;
    private long lastDamageGameTime;

    public BodyState() {
        resetToDefaults();
    }

    public int dataVersion() {
        return CURRENT_DATA_VERSION;
    }

    public long revision() {
        return revision;
    }

    public BodyLifeState lifeState() {
        return lifeState;
    }

    public CollapseReason collapseReason() {
        return collapseReason;
    }

    public boolean canAct() {
        return lifeState == BodyLifeState.ACTIVE;
    }

    public boolean voluntaryDeath() {
        return voluntaryDeath;
    }

    public boolean administrativeDeath() {
        return administrativeDeath;
    }

    public boolean giveUp() {
        if (lifeState == BodyLifeState.ACTIVE
                || lifeState == BodyLifeState.AWAKENING
                || lifeState == BodyLifeState.BRAIN_DEAD) {
            return false;
        }
        voluntaryDeath = true;
        administrativeDeath = false;
        enterBrainDeath();
        markChanged();
        return true;
    }

    /** Applies the unconditional death semantics used by vanilla's /kill command. */
    public boolean forceAdministrativeBrainDeath() {
        if (lifeState == BodyLifeState.BRAIN_DEAD) {
            return false;
        }
        voluntaryDeath = false;
        administrativeDeath = true;
        downingHitRecord = null;
        enterBrainDeath();
        markChanged();
        return true;
    }

    public boolean incapacitate(CollapseReason reason, long gameTime) {
        if (lifeState != BodyLifeState.ACTIVE) {
            return false;
        }

        enterIncapacitated(reason, gameTime);
        markChanged();
        return true;
    }

    /**
     * Enters the downed state and freezes the most recently recorded external damage as forensic evidence.
     * Later damage may update diagnostics, but it cannot replace this record during the same downed episode.
     */
    public boolean incapacitateFromLastDamage(CollapseReason reason, long gameTime) {
        if (lifeState != BodyLifeState.ACTIVE) {
            return false;
        }

        DowningHitRecord capturedHit = null;
        if (lastFinalDamage > 0.0F && lastDamageGameTime == gameTime) {
            capturedHit = new DowningHitRecord(
                    lastFinalDamage,
                    lastDamageType,
                    lastDamageKind,
                    lastDamageReason,
                    lastProjectileEntityId,
                    lastAmmoId,
                    lastWeaponId,
                    lastAttackerDistance,
                    lastDamageGameTime
            ).withWeaponDisplayName(lastWeaponDisplayNameJson);
        }
        enterIncapacitated(reason, gameTime);
        downingHitRecord = capturedHit;
        markChanged();
        return true;
    }

    public float pain() {
        return clamp(basePain + woundPainContribution() + (seriousTrauma.hasConcussion() ? 2 : 0)
                - medicationPainReduction(), 0.0F, 30.0F);
    }

    /** Finalizes only the original downing bullet/volley, once. Never re-roll on later hits or reload. */
    public boolean completeDowningBulletHit(DowningHitRecord expected,
            BulletHitLocation location, float headDamage, DoubleSupplier random) {
        return completeDowningBulletHit(expected, location, headDamage, headDamage, random);
    }

    public boolean completeDowningBulletHit(DowningHitRecord expected,
            BulletHitLocation location, float headDamage, float penetratingHeadDamage, DoubleSupplier random) {
        if (expected == null || downingHitRecord != expected || canAct() || administrativeDeath
                || expected.bulletLocation() != BulletHitLocation.UNKNOWN
                || !expected.isBullet() || location == null
                || location == BulletHitLocation.UNKNOWN) return false;
        boolean eligible = seriousTrauma.enabled()
                && location == BulletHitLocation.HEAD
                && Float.isFinite(penetratingHeadDamage)
                && penetratingHeadDamage > BalanceConfig.number(BalanceConfig.HEAD_DEATH_DAMAGE);
        boolean fatal = eligible && !voluntaryDeath && lifeState != BodyLifeState.BRAIN_DEAD
                && random.getAsDouble() < BalanceConfig.number(BalanceConfig.HEAD_DEATH_CHANCE);
        if (eligible) seriousTrauma.addDowningConcussion(expected.gameTime());
        downingHitRecord = expected.withBulletEvidence(location, headDamage, fatal);
        if (fatal) {
            voluntaryDeath = false;
            enterBrainDeath();
        }
        markChanged();
        return true;
    }

    public float basePain() {
        return basePain;
    }

    public float woundPainContribution() {
        float contribution = 0.0F;
        for (WoundInstance wound : wounds) {
            for (var woundTag : wound.woundTags()) {
                contribution += woundTag.painContribution();
            }
        }
        return contribution;
    }

    public int woundPainRecoveryLayers() {
        int layers = 0;
        for (WoundInstance wound : wounds) {
            for (var woundTag : wound.woundTags()) {
                layers += woundTag.painRecoveryLayers();
                if (layers >= MAX_PAIN_RECOVERY_WOUND_LAYERS) {
                    return MAX_PAIN_RECOVERY_WOUND_LAYERS;
                }
            }
        }
        return layers;
    }

    public int effectivePainRecoveryLayers() {
        int layers = woundPainRecoveryLayers();
        return activeOpioidEquivalentLayerCount() > 0
                ? Math.min(layers, MAX_OPIOID_PAIN_RECOVERY_WOUND_LAYERS)
                : layers;
    }

    public float basePainRecoveryPerInterval() {
        int layers = effectivePainRecoveryLayers();
        return layers <= 0 ? 1.0F : 1.0F / (2.0F * layers);
    }

    public long stressEndGameTime() {
        return stressEndGameTime;
    }

    public long lastTraumaticDamageGameTime() {
        return lastTraumaticDamageGameTime;
    }

    public long traumaticShockProtectionEndGameTime() {
        return traumaticShockProtectionEndGameTime;
    }

    public long traumaticShockProtectionPausedAtGameTime() {
        return traumaticShockProtectionPausedAtGameTime;
    }

    public long traumaticShockProtectionRemainingTicks(long gameTime) {
        if (traumaticShockProtectionEndGameTime < 0L) {
            return 0L;
        }
        long effectiveGameTime = traumaticShockProtectionPausedAtGameTime >= 0L
                ? traumaticShockProtectionPausedAtGameTime
                : gameTime;
        return Math.max(0L, traumaticShockProtectionEndGameTime - effectiveGameTime);
    }

    public boolean isTraumaticShockProtectionPaused() {
        return traumaticShockProtectionPausedAtGameTime >= 0L;
    }

    public boolean isTraumaticShockProtectionActive(long gameTime) {
        return lifeState == BodyLifeState.ACTIVE
                && (activeOpioidEquivalentLayerCount() >= OPIOID_SHOCK_PROTECTION_PAUSE_LAYERS
                || traumaticShockProtectionRemainingTicks(gameTime) > 0L);
    }

    public long nextPainRecoveryGameTime() {
        return nextPainRecoveryGameTime;
    }

    public long progressionPausedAtGameTime() {
        return progressionPausedAtGameTime;
    }

    public boolean movementBleedingActive() {
        return movementBleedingActive;
    }

    public long shockWarningEndGameTime() {
        return shockWarningEndGameTime;
    }

    public long shockWarningRemainingTicks(long gameTime) {
        return shockWarningEndGameTime < 0L
                ? 0L
                : Math.max(0L, shockWarningEndGameTime - gameTime);
    }

    public boolean isShockWarningActive(long gameTime) {
        return lifeState == BodyLifeState.ACTIVE && shockWarningRemainingTicks(gameTime) > 0L;
    }

    public long stressRemainingTicks(long gameTime) {
        return stressEndGameTime < 0L ? 0L : Math.max(0L, stressEndGameTime - gameTime);
    }

    public boolean isStressActive(long gameTime) {
        return stressRemainingTicks(gameTime) > 0L;
    }

    public float infection() {
        return infection;
    }

    public long nextInfectionSettlementGameTime() {
        return nextInfectionSettlementGameTime;
    }

    public long nextCeftriaxoneInfectionReductionGameTime() {
        return nextCeftriaxoneInfectionReductionGameTime;
    }

    public float setInfectionForDebug(float value, long gameTime) {
        infection = Float.isFinite(value) ? clamp(value, 0.0F, 20.0F) : 0.0F;
        nextInfectionSettlementGameTime = infection > 0.5F && infection < 20.0F
                ? Math.max(0L, gameTime) + INFECTION_SETTLEMENT_INTERVAL_TICKS
                : -1L;
        markChanged();
        return infection;
    }

    public float vanillaHealingMultiplier() {
        return infection > 10.0F ? 0.5F : 1.0F;
    }

    public boolean hasInfectionNausea() {
        return infection > 17.0F;
    }

    public boolean hasSurgerySkill() {
        return surgerySkill;
    }

    public boolean hasFirstAidSkill() {
        return firstAidSkill;
    }

    public boolean hasForensicSkill() {
        return forensicSkill;
    }

    public boolean unlockFirstAidSkill() {
        if (firstAidSkill) {
            return false;
        }
        firstAidSkill = true;
        markChanged();
        return true;
    }

    public boolean unlockSurgerySkill() {
        if (surgerySkill) {
            return false;
        }
        surgerySkill = true;
        markChanged();
        return true;
    }

    public boolean unlockForensicSkill() {
        if (forensicSkill) {
            return false;
        }
        forensicSkill = true;
        markChanged();
        return true;
    }

    public float bloodDrugConcentration() {
        return bloodDrugConcentration;
    }

    public List<DrugDose> activeDrugDoses() {
        return List.copyOf(activeDrugDoses);
    }

    public int activeDoseCount(MedicationType type) {
        if (type == null) {
            return 0;
        }
        int count = 0;
        for (DrugDose dose : activeDrugDoses) {
            if (dose.type() == type) {
                count++;
            }
        }
        return count;
    }

    public int activeEpinephrineDoseCount() {
        return activeDoseCount(MedicationType.EPINEPHRINE);
    }

    public int activeAtropineDoseCount() {
        return activeDoseCount(MedicationType.ATROPINE_SULFATE);
    }

    public int activePralidoximeDoseCount() {
        return activeDoseCount(MedicationType.PRALIDOXIME_CHLORIDE);
    }

    public int activeAmoxicillinDoseCount() {
        return activeDoseCount(MedicationType.AMOXICILLIN);
    }

    public int activeCeftriaxoneDoseCount() {
        return activeDoseCount(MedicationType.CEFTRIAXONE);
    }

    public boolean hasSystemicInfectionGrowthSuppression() {
        return activeAmoxicillinDoseCount() > 0 || activeCeftriaxoneDoseCount() > 0;
    }

    public int activeEpinephrineSpeedDoseCount() {
        int count = 0;
        for (DrugDose dose : activeDrugDoses) {
            if (dose.type() == MedicationType.EPINEPHRINE && dose.grantsMovementSpeed()) {
                count++;
            }
        }
        return count;
    }

    public int activeOpioidDoseCount() {
        int count = 0;
        for (DrugDose dose : activeDrugDoses) {
            if (dose.type().isOpioid()) {
                count++;
            }
        }
        return count;
    }

    public int activeOpioidEquivalentLayerCount() {
        int layers = 0;
        for (DrugDose dose : activeDrugDoses) {
            layers += dose.type().opioidEquivalentLayers();
        }
        return layers;
    }

    /**
     * Returns the whole-body respiratory-distress value. Opioid layers are dynamic so that dose expiry and
     * naloxone remove their contribution without leaving a second persistent counter behind.
     */
    public float respiratoryDistress() {
        return clamp(
                baseRespiratoryDistress + dynamicRespiratoryDistressContribution(),
                seriousTrauma.respiratoryFloor(),
                MAX_RESPIRATORY_DISTRESS
        );
    }

    public float baseRespiratoryDistress() {
        return baseRespiratoryDistress;
    }

    public float opioidRespiratoryDistressContribution() {
        int opioidLayers = activeOpioidEquivalentLayerCount();
        float contribution = 0.0F;
        float nextLayerContribution = 2.0F;
        for (int layer = 0; layer < opioidLayers && contribution < 30.0F; layer++) {
            contribution = Math.min(30.0F, contribution + nextLayerContribution);
            nextLayerContribution = Math.min(30.0F, nextLayerContribution * 2.0F);
        }
        return contribution;
    }

    public float toxicologyRespiratoryDistressContribution() {
        float organophosphate = organophosphatePoisoningStage >= 3 && activeAtropineDoseCount() == 0
                ? 1.0F
                : 0.0F;
        float atropine = -Math.max(0, activeAtropineDoseCount() - 1);
        float pralidoxime = Math.max(0, activePralidoximeDoseCount() - 2);
        return organophosphate + atropine + pralidoxime;
    }

    public float respiratoryDistressModifier() {
        return dynamicRespiratoryDistressContribution();
    }

    private float dynamicRespiratoryDistressContribution() {
        return opioidRespiratoryDistressContribution() + toxicologyRespiratoryDistressContribution();
    }

    public int respiratoryHeartRateShift() {
        return respiratoryDistress() >= RESPIRATORY_DISTRESS_BRADYCARDIA_THRESHOLD ? -1 : 0;
    }

    public boolean hasVisibleRespiratoryDistress() {
        return respiratoryDistress() > RESPIRATORY_DISTRESS_DISPLAY_THRESHOLD;
    }

    public boolean addRespiratoryDistress(float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F || lifeState == BodyLifeState.BRAIN_DEAD) {
            return false;
        }
        float previous = baseRespiratoryDistress;
        baseRespiratoryDistress = clamp(
                baseRespiratoryDistress + amount,
                MIN_BASE_RESPIRATORY_DISTRESS,
                MAX_RESPIRATORY_DISTRESS
        );
        if (Float.compare(previous, baseRespiratoryDistress) == 0) {
            return false;
        }
        markChanged();
        return true;
    }

    public float setRespiratoryDistressForDebug(float value, long gameTime) {
        float requested = Float.isFinite(value)
                ? clamp(value, MIN_RESPIRATORY_DISTRESS, MAX_RESPIRATORY_DISTRESS)
                : 0.0F;
        baseRespiratoryDistress = clamp(
                requested - dynamicRespiratoryDistressContribution(),
                MIN_BASE_RESPIRATORY_DISTRESS,
                MAX_RESPIRATORY_DISTRESS
        );
        lastRespiratoryDistressProgressionGameTime = Math.max(0L, gameTime);
        if (lifeState == BodyLifeState.ACTIVE
                && respiratoryDistress() >= RESPIRATORY_DISTRESS_COLLAPSE_THRESHOLD) {
            enterIncapacitated(CollapseReason.HYPOXIA, gameTime);
        }
        markChanged();
        return respiratoryDistress();
    }

    public float medicationPainReduction() {
        float reduction = 0.0F;
        for (DrugDose dose : activeDrugDoses) {
            reduction += dose.type().painReduction();
        }
        return reduction;
    }

    public int heartRateLevel() {
        return heartRateLevel;
    }

    public int medicationHeartRateShift() {
        int shift = 0;
        for (DrugDose dose : activeDrugDoses) {
            shift += dose.type().heartRateShift();
        }
        shift += Math.max(0, activePralidoximeDoseCount() - 2);
        return shift;
    }

    public int effectiveHeartRateLevel() {
        return clamp(
                heartRateLevel + medicationHeartRateShift() + respiratoryHeartRateShift(),
                MIN_HEART_RATE_LEVEL,
                MAX_HEART_RATE_LEVEL
        );
    }

    public long heartRateRecoveryRemainingTicks(long gameTime) {
        if (heartRateLevel == 0 || nextHeartRateRecoveryGameTime < 0L) {
            return 0L;
        }
        return Math.max(0L, nextHeartRateRecoveryGameTime - Math.max(0L, gameTime));
    }

    public int setHeartRateLevelForDebug(int level, long gameTime) {
        heartRateLevel = clamp(level, MIN_HEART_RATE_LEVEL, MAX_HEART_RATE_LEVEL);
        scheduleHeartRateRecovery(gameTime);
        markChanged();
        return heartRateLevel;
    }

    public int addHeartRateLevelForDebug(int delta, long gameTime) {
        applyHeartRateImpulse(delta, gameTime);
        markChanged();
        return heartRateLevel;
    }

    public boolean hasActiveOpioidDose() {
        return activeDrugDoses.stream().anyMatch(dose -> dose.type().isOpioid());
    }

    public int organophosphatePoisoningStage() {
        return organophosphatePoisoningStage;
    }

    public long organophosphateNextProgressionGameTime() {
        return organophosphateNextProgressionGameTime;
    }

    public boolean hasOrganophosphatePoisoning() {
        return organophosphatePoisoningStage > 0;
    }

    public boolean hasActiveOrganophosphateSymptoms() {
        return organophosphatePoisoningStage >= 2 && activeAtropineDoseCount() == 0;
    }

    public boolean exposeToOrganophosphate(long gameTime) {
        if (gameTime < 0L || lifeState == BodyLifeState.BRAIN_DEAD) {
            return false;
        }
        if (organophosphatePoisoningStage == 1 || organophosphatePoisoningStage == 2) {
            long reductionTicks = ThreadLocalRandom.current().nextLong(
                    ORGANOPHOSPHATE_REPEAT_EXPOSURE_MIN_REDUCTION_TICKS,
                    ORGANOPHOSPHATE_REPEAT_EXPOSURE_MAX_REDUCTION_TICKS + 1L
            );
            if (organophosphateNextProgressionGameTime >= 0L) {
                organophosphateNextProgressionGameTime = Math.max(
                        gameTime,
                        organophosphateNextProgressionGameTime - reductionTicks
                );
            } else {
                organophosphatePendingReductionTicks = saturatingAdd(
                        organophosphatePendingReductionTicks,
                        reductionTicks
                );
            }
            markChanged();
            return true;
        }
        if (organophosphatePoisoningStage > 0) {
            return false;
        }
        organophosphatePoisoningStage = 1;
        organophosphateNextProgressionGameTime = randomDeadline(
                gameTime,
                ORGANOPHOSPHATE_STAGE_ONE_MIN_TICKS,
                ORGANOPHOSPHATE_STAGE_ONE_MAX_TICKS
        );
        resolveOrganophosphateAntidotes();
        markChanged();
        return true;
    }

    public boolean hasDrugNausea() {
        return bloodDrugConcentration > DRUG_NAUSEA_THRESHOLD;
    }

    public boolean applyMedication(MedicationType type, long gameTime) {
        return applyMedication(type, gameTime, !canAct());
    }

    public boolean applyMedication(MedicationType type, long gameTime, boolean appliedWhileDowned) {
        if (type == null || gameTime < 0L) {
            return false;
        }
        if (type == MedicationType.NALOXONE) {
            return clearOpioidMedicationDoses(gameTime);
        }
        if (!type.createsActiveDose() || activeDrugDoses.size() >= MAX_ACTIVE_DRUG_DOSES) {
            return false;
        }
        boolean sequentialAntibiotic = type == MedicationType.AMOXICILLIN
                || type == MedicationType.CEFTRIAXONE;
        boolean firstDoseOfType = activeDoseCount(type) == 0;
        long doseStartsGameTime = gameTime;
        if (sequentialAntibiotic) {
            for (DrugDose dose : activeDrugDoses) {
                if (dose.type() == type) {
                    doseStartsGameTime = Math.max(doseStartsGameTime, dose.expiresGameTime());
                }
            }
        }
        boolean grantsMovementSpeed = type != MedicationType.EPINEPHRINE || !appliedWhileDowned;
        activeDrugDoses.add(new DrugDose(
                type,
                saturatingAdd(doseStartsGameTime, type.effectDurationTicks()),
                grantsMovementSpeed
        ));
        if (type == MedicationType.EPINEPHRINE && !canAct()) {
            lastEpinephrineCountdownGameTime = gameTime;
        }
        if (type == MedicationType.ATROPINE_SULFATE && organophosphatePoisoningStage > 0) {
            organophosphatePoisoningStage = 1;
            organophosphateNextProgressionGameTime = -1L;
        }
        if (type == MedicationType.CEFTRIAXONE && firstDoseOfType) {
            nextCeftriaxoneInfectionReductionGameTime = saturatingAdd(
                    gameTime,
                    CEFTRIAXONE_INFECTION_REDUCTION_INTERVAL_TICKS
            );
        }
        if (type == MedicationType.AMOXICILLIN || type == MedicationType.CEFTRIAXONE) {
            nextInfectionSettlementGameTime = saturatingAdd(gameTime, INFECTION_SETTLEMENT_INTERVAL_TICKS);
        }
        resolveOrganophosphateAntidotes();
        recalculateBloodDrugConcentration();
        refreshTraumaticShockProtectionForMedicationChange(gameTime);
        if (respiratoryDistress() >= RESPIRATORY_DISTRESS_COLLAPSE_THRESHOLD
                && lifeState == BodyLifeState.ACTIVE) {
            enterIncapacitated(CollapseReason.HYPOXIA, gameTime);
        } else if (bloodDrugConcentration >= OVERDOSE_THRESHOLD && lifeState == BodyLifeState.ACTIVE) {
            enterIncapacitated(CollapseReason.OVERDOSE, gameTime);
        }
        markChanged();
        return true;
    }

    public boolean clearOpioidMedicationDoses(long gameTime) {
        boolean removed = activeDrugDoses.removeIf(dose -> dose.type().isOpioid());
        if (!removed) {
            return false;
        }
        recalculateBloodDrugConcentration();
        refreshTraumaticShockProtectionForMedicationChange(Math.max(0L, gameTime));
        markChanged();
        return true;
    }

    public int adrenalineLevel() {
        return adrenalineLevel;
    }

    public float bloodOxygen() {
        return bloodOxygen;
    }

    public long brainDeathDeadlineGameTime() {
        return brainDeathDeadlineGameTime;
    }

    public long bloodOxygenDeadlineGameTime() {
        return bloodOxygenDeadlineGameTime;
    }

    public long awakeningEndGameTime() {
        return awakeningEndGameTime;
    }

    public long awakeningRemainingTicks(long gameTime) {
        return lifeState != BodyLifeState.AWAKENING || awakeningEndGameTime < 0L
                ? 0L
                : Math.max(0L, awakeningEndGameTime - gameTime);
    }

    public long awakeningRetryRemainingTicks(long gameTime) {
        return awakeningRetryGameTime < 0L ? 0L : Math.max(0L, awakeningRetryGameTime - gameTime);
    }

    public long awakeningRecoveryEndGameTime() {
        return awakeningRecoveryEndGameTime;
    }

    public long awakeningRecoveryRemainingTicks(long gameTime) {
        return lifeState != BodyLifeState.ACTIVE || awakeningRecoveryEndGameTime < 0L
                ? 0L
                : Math.max(0L, awakeningRecoveryEndGameTime - gameTime);
    }

    public boolean isAwakeningRecoveryActive(long gameTime) {
        return awakeningRecoveryRemainingTicks(gameTime) > 0L;
    }

    public List<String> resuscitationContributorNames() {
        return List.copyOf(resuscitationContributors.values());
    }

    public boolean recordResuscitationContributor(UUID playerId, String playerName) {
        if (lifeState == BodyLifeState.ACTIVE
                || playerId == null
                || playerName == null
                || playerName.isBlank()
                || resuscitationContributors.containsKey(playerId)) {
            return false;
        }
        resuscitationContributors.put(playerId, playerName.strip());
        markChanged();
        return true;
    }

    public InfusionType infusionType() {
        return infusionType;
    }

    public long infusionEndGameTime() {
        return infusionEndGameTime;
    }

    public long infusionRemainingTicks(long gameTime) {
        return infusionType == InfusionType.NONE || infusionEndGameTime < 0L
                ? 0L
                : Math.max(0L, infusionEndGameTime - gameTime);
    }

    public boolean hasActiveInfusion() {
        return infusionType != InfusionType.NONE;
    }

    public boolean cancelInfusion() {
        if (!hasActiveInfusion()) {
            return false;
        }
        clearInfusion();
        markChanged();
        return true;
    }

    public long downedDangerRemainingTicks(long gameTime) {
        long deadline = switch (lifeState) {
            case INCAPACITATED, AWAKENING -> bloodOxygenDeadlineGameTime;
            case CARDIAC_ARREST, VENTRICULAR_FIBRILLATION -> brainDeathDeadlineGameTime;
            default -> -1L;
        };
        return deadline < 0L ? 0L : Math.max(0L, deadline - gameTime);
    }

    public long totalDownedDangerRemainingTicks(long gameTime) {
        long currentPhaseTicks = downedDangerRemainingTicks(gameTime);
        return switch (lifeState) {
            case INCAPACITATED, AWAKENING -> saturatingAdd(
                    currentPhaseTicks,
                    BalanceConfig.downedTicks(CARDIAC_ARREST_DURATION_TICKS)
            );
            case CARDIAC_ARREST, VENTRICULAR_FIBRILLATION -> currentPhaseTicks;
            default -> 0L;
        };
    }

    public DownedDamageResult applyDownedDamage(float finalDamage, long gameTime) {
        BodyLifeState previousState = lifeState;
        if (!Float.isFinite(finalDamage) || finalDamage <= 0.0F
                || gameTime < 0L
                || lifeState == BodyLifeState.ACTIVE
                || lifeState == BodyLifeState.BRAIN_DEAD) {
            return DownedDamageResult.ignored(previousState);
        }

        if (lifeState == BodyLifeState.AWAKENING) {
            lifeState = BodyLifeState.INCAPACITATED;
            awakeningEndGameTime = -1L;
            awakeningRetryGameTime = saturatingAdd(gameTime, BalanceConfig.downedTicks(AWAKENING_DURATION_TICKS));
        }

        long shortenedTicks = BalanceConfig.downedDamageTicks(finalDamage, DOWNED_DAMAGE_TICKS_PER_POINT);
        if (lifeState == BodyLifeState.INCAPACITATED) {
            ensureBloodOxygenDeadline(gameTime);
            bloodOxygenDeadlineGameTime = Math.max(
                    gameTime,
                    saturatingSubtract(bloodOxygenDeadlineGameTime, shortenedTicks)
            );
        } else if (lifeState == BodyLifeState.CARDIAC_ARREST
                || lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION) {
            ensureBrainDeathDeadline(gameTime);
            brainDeathDeadlineGameTime = Math.max(
                    gameTime,
                    saturatingSubtract(brainDeathDeadlineGameTime, shortenedTicks)
            );
        } else {
            return DownedDamageResult.ignored(previousState);
        }

        advanceDownedProgression(gameTime);
        markChanged();
        return new DownedDamageResult(
                true,
                shortenedTicks,
                downedDangerRemainingTicks(gameTime),
                previousState,
                lifeState
        );
    }

    public boolean advanceAssistedBreathing(
            long elapsedTicks,
            int completedOxygenPulses,
            long gameTime,
            boolean publish
    ) {
        if (hasOpenPneumothorax()) return false;
        boolean circulationStopped = lifeState == BodyLifeState.CARDIAC_ARREST
                || lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION;
        if ((lifeState != BodyLifeState.INCAPACITATED
                && lifeState != BodyLifeState.AWAKENING
                && !circulationStopped)
                || elapsedTicks < 0L
                || completedOxygenPulses < 0
                || gameTime < 0L) {
            return false;
        }

        if (elapsedTicks > 0L) {
            baseRespiratoryDistress = clamp(
                    baseRespiratoryDistress
                            - elapsedTicks / 20.0F * RESPIRATORY_DISTRESS_ASSISTED_RECOVERY_PER_SECOND,
                    MIN_BASE_RESPIRATORY_DISTRESS,
                    MAX_RESPIRATORY_DISTRESS
            );
        }

        if (circulationStopped) {
            if (publish) {
                markChanged();
            }
            return true;
        }

        ensureBloodOxygenDeadline(gameTime);
        long extension = Math.max(0L, elapsedTicks)
                + (long) completedOxygenPulses * BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS);
        long maximumDeadline = saturatingAdd(
                gameTime,
                Math.round((double) MAX_BLOOD_OXYGEN * BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS))
        );
        bloodOxygenDeadlineGameTime = Math.min(
                maximumDeadline,
                saturatingAdd(Math.max(gameTime, bloodOxygenDeadlineGameTime), extension)
        );
        long remainingTicks = Math.max(0L, bloodOxygenDeadlineGameTime - gameTime);
        bloodOxygen = clamp(
                (float) Math.ceil(remainingTicks / (double) BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS)),
                0.0F,
                MAX_BLOOD_OXYGEN
        );
        if (publish) {
            markChanged();
        }
        return true;
    }

    public boolean startInfusion(InfusionType type, long gameTime) {
        if (type == null
                || type == InfusionType.NONE
                || gameTime < 0L
                || canAct()
                || lifeState == BodyLifeState.BRAIN_DEAD
                || hasActiveInfusion()) {
            return false;
        }
        infusionType = type;
        infusionEndGameTime = saturatingAdd(gameTime, INFUSION_DURATION_TICKS);
        nextInfusionPulseGameTime = saturatingAdd(gameTime, INFUSION_PULSE_INTERVAL_TICKS);
        markChanged();
        return true;
    }

    public InfusionProgression advanceInfusion(long gameTime) {
        if (!hasActiveInfusion()) {
            return InfusionProgression.unchanged();
        }
        if (canAct() || lifeState == BodyLifeState.BRAIN_DEAD) {
            clearInfusion();
            markChanged();
            return new InfusionProgression(true, 0.0F, true);
        }
        if (gameTime < 0L || infusionEndGameTime < 0L || nextInfusionPulseGameTime < 0L) {
            return InfusionProgression.unchanged();
        }

        float healingAmount = 0.0F;
        long lastEligiblePulse = Math.min(gameTime, infusionEndGameTime);
        if (nextInfusionPulseGameTime <= lastEligiblePulse) {
            long completedPulses = 1L
                    + (lastEligiblePulse - nextInfusionPulseGameTime) / INFUSION_PULSE_INTERVAL_TICKS;
            healingAmount = completedPulses * infusionType.healingPerPulse();
            nextInfusionPulseGameTime = saturatingAdd(
                    nextInfusionPulseGameTime,
                    completedPulses * INFUSION_PULSE_INTERVAL_TICKS
            );
        }

        boolean completed = gameTime >= infusionEndGameTime
                && nextInfusionPulseGameTime > infusionEndGameTime;
        if (completed) {
            clearInfusion();
        }
        if (healingAmount > 0.0F || completed) {
            markChanged();
            return new InfusionProgression(true, healingAmount, completed);
        }
        return InfusionProgression.unchanged();
    }

    public AwakeningProgression advanceAwakening(float vanillaHealth, long gameTime) {
        return advanceAwakening(vanillaHealth, 20.0F, gameTime);
    }

    public AwakeningProgression advanceAwakening(float vanillaHealth, float maximumHealth, long gameTime) {
        if (gameTime < 0L) {
            return AwakeningProgression.unchanged();
        }
        if (lifeState == BodyLifeState.AWAKENING) {
            if (!meetsAwakeningRequirements(vanillaHealth, maximumHealth)) {
                lifeState = BodyLifeState.INCAPACITATED;
                awakeningEndGameTime = -1L;
                markChanged();
                return AwakeningProgression.cancelledNow();
            }
            if (awakeningEndGameTime < 0L) {
                awakeningEndGameTime = saturatingAdd(gameTime, awakeningDurationTicks());
                markChanged();
                return AwakeningProgression.startedNow();
            }
            if (gameTime >= awakeningEndGameTime) {
                finishAwakening(gameTime);
                markChanged();
                return AwakeningProgression.completedNow();
            }
            return AwakeningProgression.unchanged();
        }
        if (lifeState != BodyLifeState.INCAPACITATED
                || gameTime < awakeningRetryGameTime
                || !meetsAwakeningRequirements(vanillaHealth, maximumHealth)) {
            return AwakeningProgression.unchanged();
        }

        lifeState = BodyLifeState.AWAKENING;
        awakeningEndGameTime = saturatingAdd(gameTime, awakeningDurationTicks());
        awakeningRetryGameTime = -1L;
        markChanged();
        return AwakeningProgression.startedNow();
    }

    public long awakeningDurationTicks() {
        long base = seriousTrauma.hasConcussion() ? AWAKENING_DURATION_TICKS * 5 / 4 : AWAKENING_DURATION_TICKS;
        return BalanceConfig.downedTicks(base);
    }

    public Optional<UUID> cardiacArrestEventId() {
        return Optional.ofNullable(cardiacArrestEventId);
    }

    public int accumulatedCprSeconds() {
        return accumulatedCprSeconds;
    }

    public double currentCprSuccessChance() {
        return cprSuccessChance(accumulatedCprSeconds, activeEpinephrineDoseCount());
    }

    public static double cprSuccessChance(int accumulatedSeconds) {
        return cprSuccessChance(accumulatedSeconds, 0);
    }

    public static double cprSuccessChance(int accumulatedSeconds, int epinephrineLayers) {
        double multiplier = 1.0D + Math.max(0, epinephrineLayers);
        return Math.min(
                1.0D,
                Math.max(0, accumulatedSeconds) * CPR_SUCCESS_CHANCE_PER_SECOND * multiplier
        );
    }

    public long ventricularFibrillationEndGameTime() {
        return ventricularFibrillationEndGameTime;
    }

    public long ventricularFibrillationRemainingTicks(long gameTime) {
        return lifeState != BodyLifeState.VENTRICULAR_FIBRILLATION
                || ventricularFibrillationEndGameTime < 0L
                ? 0L
                : Math.max(0L, ventricularFibrillationEndGameTime - gameTime);
    }

    public int defibrillationAttemptMask() {
        return defibrillationAttemptMask;
    }

    public boolean hasAttemptedDefibrillation(DefibrillationEnergy energy) {
        return energy != null && (defibrillationAttemptMask & energy.attemptBit()) != 0;
    }

    public double defibrillationSuccessChance(DefibrillationEnergy energy) {
        if (energy == null) {
            return 0.0D;
        }
        return Math.min(
                1.0D,
                energy.successChance()
                        + activeEpinephrineDoseCount() * EPINEPHRINE_DEFIBRILLATION_BONUS_PER_LAYER
        );
    }

    public CprResult applyCprSecond(double successRoll, double rhythmRoll, long gameTime) {
        if (lifeState != BodyLifeState.CARDIAC_ARREST || gameTime < 0L) {
            return CprResult.invalid(accumulatedCprSeconds, currentCprSuccessChance());
        }

        ensureBrainDeathDeadline(gameTime);
        if (gameTime >= brainDeathDeadlineGameTime) {
            enterBrainDeath();
            markChanged();
            return CprResult.invalid(0, 0.0D);
        }

        accumulatedCprSeconds = Math.min(Integer.MAX_VALUE, accumulatedCprSeconds + 1);
        double successChance = currentCprSuccessChance();
        if (clampRoll(successRoll) >= successChance) {
            markChanged();
            return new CprResult(CprResult.Status.CONTINUE, accumulatedCprSeconds, successChance);
        }

        accumulatedCprSeconds = 0;
        if (clampRoll(rhythmRoll) < CPR_VENTRICULAR_FIBRILLATION_CHANCE) {
            lifeState = BodyLifeState.VENTRICULAR_FIBRILLATION;
            ventricularFibrillationEndGameTime = saturatingAdd(
                    gameTime,
                    BalanceConfig.downedTicks(VENTRICULAR_FIBRILLATION_DURATION_TICKS)
            );
            markChanged();
            return new CprResult(CprResult.Status.VENTRICULAR_FIBRILLATION, 0, successChance);
        }

        restoreCirculation(gameTime);
        markChanged();
        return new CprResult(CprResult.Status.RESTORED_CIRCULATION, 0, successChance);
    }

    public DefibrillationResult applyDefibrillation(
            DefibrillationEnergy energy,
            double successRoll,
            long gameTime
    ) {
        if (energy == null
                || lifeState != BodyLifeState.VENTRICULAR_FIBRILLATION
                || gameTime < 0L) {
            return new DefibrillationResult(
                    DefibrillationResult.Status.INVALID,
                    energy,
                    defibrillationAttemptMask
            );
        }

        ensureBrainDeathDeadline(gameTime);
        if (gameTime >= brainDeathDeadlineGameTime
                || (ventricularFibrillationEndGameTime >= 0L
                && gameTime >= ventricularFibrillationEndGameTime)) {
            advanceDownedProgression(gameTime);
            markChanged();
            return new DefibrillationResult(
                    DefibrillationResult.Status.INVALID,
                    energy,
                    defibrillationAttemptMask
            );
        }

        boolean completedLowEnergyEscalation = hasAttemptedDefibrillation(DefibrillationEnergy.J150)
                && hasAttemptedDefibrillation(DefibrillationEnergy.J200);
        defibrillationAttemptMask |= energy.attemptBit();

        if (clampRoll(successRoll) < defibrillationSuccessChance(energy)) {
            restoreCirculation(gameTime);
            markChanged();
            return new DefibrillationResult(
                    DefibrillationResult.Status.RESTORED_CIRCULATION,
                    energy,
                    defibrillationAttemptMask
            );
        }

        if (energy.isUnsafeWithoutEscalation() && !completedLowEnergyEscalation) {
            enterBrainDeath();
            markChanged();
            return new DefibrillationResult(
                    DefibrillationResult.Status.UNSAFE_FAILURE_BRAIN_DEATH,
                    energy,
                    defibrillationAttemptMask
            );
        }

        markChanged();
        return new DefibrillationResult(
                DefibrillationResult.Status.FAILED,
                energy,
                defibrillationAttemptMask
        );
    }

    public Optional<DownedPoseSnapshot> downedPoseSnapshot() {
        if (downedGameTime < 0L || lifeState == BodyLifeState.ACTIVE) {
            return Optional.empty();
        }
        return Optional.of(new DownedPoseSnapshot(
                downedGameTime,
                downedBodyYaw,
                downedPosture,
                downedFallDirection
        ));
    }

    public boolean captureDownedPose(DownedPoseSnapshot snapshot) {
        if (snapshot == null || lifeState == BodyLifeState.ACTIVE || downedGameTime >= 0L) {
            return false;
        }
        downedGameTime = snapshot.downedGameTime();
        downedBodyYaw = snapshot.bodyYaw();
        downedPosture = snapshot.posture();
        downedFallDirection = snapshot.fallDirection();
        markChanged();
        return true;
    }

    public boolean rotateDownedPose(float clockwiseDegrees) {
        if (!Float.isFinite(clockwiseDegrees)
                || clockwiseDegrees == 0.0F
                || lifeState == BodyLifeState.ACTIVE
                || downedGameTime < 0L) {
            return false;
        }
        downedBodyYaw = Mth.wrapDegrees(downedBodyYaw + clockwiseDegrees);
        markChanged();
        return true;
    }

    public List<WoundInstance> wounds() {
        return Collections.unmodifiableList(wounds);
    }

    /**
     * Returns the six most recent wound records in chronological order, oldest first.
     */
    public List<WoundHistoryEntry> woundHistory() {
        return Collections.unmodifiableList(woundHistory);
    }

    public Optional<DowningHitRecord> downingHitRecord() {
        return Optional.ofNullable(downingHitRecord);
    }

    public Optional<WoundInstance> wound(UUID woundId) {
        if (woundId == null) {
            return Optional.empty();
        }
        return wounds.stream().filter(wound -> wound.id().equals(woundId)).findFirst();
    }

    public boolean applyTemporaryDressing(UUID woundId, long gameTime) {
        return applyCovering(woundId, WoundCovering.TEMPORARY_DRESSING, gameTime);
    }

    public boolean applyCovering(UUID woundId, WoundCovering covering, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().applyCovering(covering, gameTime)) {
            return false;
        }
        if (covering == WoundCovering.TEMPORARY_DRESSING) {
            addInfection(wound.get().applyTemporaryDressingContamination(gameTime));
        }
        markChanged();
        return true;
    }

    public boolean removeTemporaryDressing(UUID woundId, long gameTime) {
        return removeCovering(woundId, WoundCovering.TEMPORARY_DRESSING, gameTime);
    }

    public boolean removeCovering(UUID woundId, WoundCovering expectedCovering, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().removeCovering(expectedCovering, gameTime)) {
            return false;
        }
        markChanged();
        return true;
    }

    public boolean applyWoundPacking(UUID woundId, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().applyWoundPacking(gameTime)) {
            return false;
        }
        refreshPneumothoraxSeal();
        markChanged();
        return true;
    }

    public boolean removeWoundPacking(UUID woundId, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().removeWoundPacking(gameTime)) {
            return false;
        }
        refreshPneumothoraxSeal();
        markChanged();
        return true;
    }

    public boolean debrideWound(UUID woundId) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().debride()) {
            return false;
        }
        markChanged();
        return true;
    }

    public boolean skinGraftWound(UUID woundId, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().skinGraft(gameTime)) {
            return false;
        }
        markChanged();
        return true;
    }

    public int fatigueLevel() {
        int layers = activeOpioidEquivalentLayerCount() + (hasActiveOrganophosphateSymptoms() ? 1 : 0);
        for (WoundInstance wound : wounds) {
            if (wound.woundTags().contains(WoundTag.FATIGUE_1)) {
                layers++;
            }
            if (wound.woundTags().contains(WoundTag.NECROSIS_2)) {
                layers++;
            }
        }
        return clamp(layers - activeEpinephrineDoseCount(), 0, 4);
    }

    public boolean disinfectWound(UUID woundId, WoundDisinfectant disinfectant, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().disinfect(disinfectant, gameTime)) {
            return false;
        }
        markChanged();
        return true;
    }

    public boolean applyIcePack(UUID woundId) {
        return applyIcePack(woundId, Math.max(0L, lastWoundProgressionGameTime));
    }

    public boolean applyIcePack(UUID woundId, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().applyIcePack()) {
            return false;
        }
        if (wound.get().isHealed()) {
            upsertWoundHistory(wound.get(), gameTime, true);
            wounds.remove(wound.get());
        }
        markChanged();
        return true;
    }

    public boolean applyTourniquet(UUID woundId, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().applyTourniquet(gameTime)) {
            return false;
        }
        markChanged();
        return true;
    }

    public boolean removeTourniquet(UUID woundId, long gameTime) {
        Optional<WoundInstance> wound = wound(woundId);
        if (wound.isEmpty() || !wound.get().removeTourniquet(gameTime)) {
            return false;
        }
        markChanged();
        return true;
    }

    public int setAppliedTourniquetSecondsForDebug(long accumulatedSeconds, long gameTime) {
        long accumulatedTicks = accumulatedSeconds > Long.MAX_VALUE / 20L
                ? Long.MAX_VALUE
                : Math.max(0L, accumulatedSeconds) * 20L;
        int changedWounds = 0;
        for (WoundInstance wound : wounds) {
            if (wound.setTourniquetAccumulatedTicksForDebug(accumulatedTicks, gameTime)) {
                changedWounds++;
            }
        }
        if (changedWounds > 0) {
            markChanged();
        }
        return changedWounds;
    }

    public double necrosisMaximumHealthReduction() {
        double reduction = 0.0D;
        for (WoundInstance wound : wounds) {
            if (wound.woundTags().contains(WoundTag.NECROSIS_2)
                    || wound.woundTags().contains(WoundTag.NECROSIS_3)) {
                reduction += 4.0D;
            } else if (wound.woundTags().contains(WoundTag.NECROSIS_1)) {
                reduction += 2.0D;
            }
        }
        return reduction;
    }

    public boolean hasNecrosisFatigue() {
        return wounds.stream().anyMatch(wound -> wound.woundTags().contains(WoundTag.NECROSIS_2));
    }

    public Map<WoundType, DamageWindow> damageWindows() {
        return Collections.unmodifiableMap(damageWindows);
    }

    public Optional<DamageWindow> damageWindow(WoundType type) {
        return Optional.ofNullable(damageWindows.get(type));
    }

    public long lastWoundProgressionGameTime() {
        return lastWoundProgressionGameTime;
    }

    public float lastFinalDamage() {
        return lastFinalDamage;
    }

    public String lastDamageType() {
        return lastDamageType;
    }

    public DamageKind lastDamageKind() {
        return lastDamageKind;
    }

    public String lastDamageReason() {
        return lastDamageReason;
    }

    public String lastProjectileEntityId() {
        return lastProjectileEntityId;
    }

    public String lastAmmoId() {
        return lastAmmoId;
    }

    public String lastWeaponId() {
        return lastWeaponId;
    }

    public double lastAttackerDistance() {
        return lastAttackerDistance;
    }

    public long lastDamageGameTime() {
        return lastDamageGameTime;
    }

    public void recordFinalDamage(
            float finalDamage,
            String damageType,
            DamageClassification classification,
            long gameTime
    ) {
        recordFinalDamage(
                finalDamage,
                damageType,
                classification,
                DowningHitRecord.UNKNOWN_DISTANCE,
                gameTime
        );
    }

    public void recordFinalDamage(
            float finalDamage,
            String damageType,
            DamageClassification classification,
            double attackerDistance,
            long gameTime
    ) {
        recordFinalDamage(finalDamage, damageType, classification, attackerDistance, gameTime, "");
    }

    public void recordFinalDamage(float finalDamage, String damageType, DamageClassification classification,
                                  double attackerDistance, long gameTime, String weaponDisplayNameJson) {
        lastFinalDamage = Math.max(0.0F, finalDamage);
        lastDamageType = damageType == null ? "unknown" : damageType;
        lastDamageKind = classification.kind();
        lastDamageReason = classification.reason();
        lastProjectileEntityId = classification.projectileEntityId();
        lastAmmoId = classification.ammoId();
        lastWeaponId = classification.weaponId();
        lastWeaponDisplayNameJson = com.swampd.superficialtrauma.common.forensics.WeaponNameSnapshot.normalize(weaponDisplayNameJson);
        lastAttackerDistance = DowningHitRecord.normalizeDistance(attackerDistance);
        lastDamageGameTime = gameTime;
        markChanged();
    }

    public WoundUpdateResult applyBluntDamage(float finalDamage, long gameTime) {
        return applyDamage(WoundType.BLUNT, finalDamage, gameTime);
    }

    public WoundUpdateResult applyDamage(WoundType type, float finalDamage, long gameTime) {
        return applyDamage(type, finalDamage, -1.0F, gameTime);
    }

    public WoundUpdateResult applyDamage(
            WoundType type,
            float finalDamage,
            float debridementRoll,
            long gameTime
    ) {
        if (finalDamage <= 0.0F) {
            return new WoundUpdateResult(WoundUpdateResult.Status.PENDING, null, 0.0F);
        }

        addTraumaticPain(finalDamage, gameTime);

        Optional<WoundInstance> activeWound = wounds.stream()
                .filter(wound -> wound.type() == type)
                .filter(wound -> wound.isAccumulationWindowOpen(gameTime))
                .max((first, second) -> Long.compare(first.createdGameTime(), second.createdGameTime()));

        if (activeWound.isPresent()) {
            WoundInstance wound = activeWound.get();
            int previousSeverity = wound.severity();
            int previousHeartRateImpact = WoundInstance.heartRateImpactFor(type, wound.severity());
            wound.addAccumulatedDamage(finalDamage, gameTime);
            if (shouldAddDebridementOnSeverityChange(
                    type,
                    previousSeverity,
                    wound.severity(),
                    debridementRoll
            )) {
                wound.markNeedsDebridement(gameTime);
            }
            int newHeartRateImpact = WoundInstance.heartRateImpactFor(type, wound.severity());
            applyHeartRateImpulse(newHeartRateImpact - previousHeartRateImpact, gameTime);
            upsertWoundHistory(wound, gameTime, false);
            markChanged();
            return new WoundUpdateResult(WoundUpdateResult.Status.UPDATED, wound, wound.accumulatedDamage());
        }

        DamageWindow pendingWindow = damageWindows.get(type);
        if (pendingWindow == null || !pendingWindow.isOpen(gameTime)) {
            pendingWindow = new DamageWindow(
                    type,
                    0.0F,
                    gameTime,
                    gameTime + BalanceConfig.damageWindowTicks()
            );
            damageWindows.put(type, pendingWindow);
        }
        pendingWindow.addDamage(finalDamage);

        int severity = WoundInstance.severityFor(type, pendingWindow.accumulatedDamage());
        if (severity == 0) {
            markChanged();
            return new WoundUpdateResult(
                    WoundUpdateResult.Status.PENDING,
                    null,
                    pendingWindow.accumulatedDamage()
            );
        }

        if (wounds.size() >= MAX_WOUNDS) {
            damageWindows.remove(type);
            markChanged();
            return new WoundUpdateResult(
                    WoundUpdateResult.Status.LIMIT_REACHED,
                    null,
                    pendingWindow.accumulatedDamage()
            );
        }

        WoundInstance wound = WoundInstance.create(
                type,
                pendingWindow.accumulatedDamage(),
                shouldAddDebridementOnSeverityChange(type, 0, severity, debridementRoll),
                gameTime,
                pendingWindow.endGameTime()
        );
        wounds.add(wound);
        applyHeartRateImpulse(WoundInstance.heartRateImpactFor(type, wound.severity()), gameTime);
        upsertWoundHistory(wound, gameTime, false);
        damageWindows.remove(type);
        markChanged();
        return new WoundUpdateResult(WoundUpdateResult.Status.CREATED, wound, wound.accumulatedDamage());
    }

    private static boolean shouldAddDebridementOnSeverityChange(
            WoundType type,
            int previousSeverity,
            int newSeverity,
            float roll
    ) {
        if (newSeverity <= previousSeverity || roll < 0.0F) {
            return false;
        }
        return switch (type) {
            case PUNCTURE -> switch (newSeverity) {
                case 1 -> roll < 0.30F;
                case 2 -> roll < 0.80F;
                case 3 -> previousSeverity < 2 && roll < 0.65F;
                default -> false;
            };
            case FROSTBITE -> newSeverity >= 3 || (newSeverity == 2 && roll < 0.80F);
            default -> false;
        };
    }

    public WoundUpdateResult applyDefibrillatorShockBurn(long gameTime) {
        final float shockDamage = 6.0F;
        addTraumaticPain(shockDamage, gameTime);
        if (wounds.size() >= MAX_WOUNDS) {
            markChanged();
            return new WoundUpdateResult(WoundUpdateResult.Status.LIMIT_REACHED, null, shockDamage);
        }
        WoundInstance wound = WoundInstance.create(
                WoundType.BURN,
                shockDamage,
                gameTime,
                gameTime + BalanceConfig.damageWindowTicks()
        );
        wounds.add(wound);
        upsertWoundHistory(wound, gameTime, false);
        markChanged();
        return new WoundUpdateResult(WoundUpdateResult.Status.CREATED, wound, shockDamage);
    }

    public SeriousTraumaState seriousTrauma() { return seriousTrauma; }

    /** Server configuration is carried in the snapshot, never decided by the inspecting client. */
    public boolean configureSeriousTrauma(boolean enabled, long gameTime) {
        boolean changed = seriousTrauma.configure(enabled);
        if (!enabled) wounds.forEach(WoundInstance::clearPneumothoraxWound);
        changed |= seriousTrauma.expire(gameTime);
        // Attach legacy metadata to a surviving chest wound, without changing its ammunition grouping.
        if (seriousTrauma.hasPneumothorax() && wounds.stream().noneMatch(WoundInstance::pneumothoraxWound)) {
            var host = wounds.stream().filter(w -> w.gunshotRegions().contains(GunshotRegion.CHEST)).findFirst();
            if (host.isPresent()) host.get().markPneumothoraxWound();
            else {
                // Old metadata-only pneumothorax could outlive every healed chest wound.
                // It has no recoverable treatment target; do not turn that obsolete flag
                // into an untreatable lethal condition when upgrading to functional effects.
                seriousTrauma.curePneumothorax();
            }
            changed = true;
        }
        changed |= refreshPneumothoraxSeal();
        if (changed) markChanged();
        return changed;
    }

    public void recordGunshotLocations(WoundUpdateResult result, float gunshotDamage,
                                       float headDamage, float chestDamage, long gameTime) {
        if (result == null || !Float.isFinite(gunshotDamage)
                || gunshotDamage <= 0.0F
                || result.status() == WoundUpdateResult.Status.PENDING
                || (result.wound() != null && !result.wound().type().isGunshot())) return;
        boolean changed = recordGunshotLocation(result.wound(), GunshotRegion.HEAD, headDamage, gameTime);
        changed |= recordGunshotLocation(result.wound(), GunshotRegion.CHEST, chestDamage, gameTime);
        if (changed) markChanged();
    }

    private boolean recordGunshotLocation(WoundInstance wound, GunshotRegion region, float damage, long gameTime) {
        if (!Float.isFinite(damage) || damage <= 0) return false;
        // At the wound-instance cap there is no operable chest wound to own a new condition.
        if (region == GunshotRegion.CHEST && wound == null) return false;
        boolean hadPneumothorax = seriousTrauma.hasPneumothorax();
        boolean changed = seriousTrauma.record(region, damage, gameTime);
        if (wound != null && region == GunshotRegion.CHEST && seriousTrauma.hasPneumothorax()) {
            if (!hadPneumothorax) wound.markPneumothoraxWound();
            wound.reopenChest(gameTime);
            changed |= refreshPneumothoraxSeal();
        }
        if (wound != null && !wound.gunshotRegions().contains(region)) {
            wound.addGunshotRegion(region);
            changed = true;
        }
        return changed;
    }

    public WoundUpdateResult applyGunshotDamage(
            WoundType type,
            float finalDamage,
            double armorRating,
            double attackerDistance,
            boolean needsDebridement,
            long gameTime
    ) {
        if (!Float.isFinite(finalDamage) || finalDamage <= 0) {
            return new WoundUpdateResult(WoundUpdateResult.Status.PENDING, null, 0);
        }
        boolean penetrated = com.swampd.superficialtrauma.common.damage.ArmorPenetration.penetrates(
                com.swampd.superficialtrauma.common.damage.ArmorPenetration.bulletPower(type, attackerDistance), armorRating);
        if (!penetrated) return applyDamage(WoundType.BLUNT, finalDamage, gameTime);
        return applyPenetratingGunshotDamage(type, finalDamage,
                armorRating >= com.swampd.superficialtrauma.common.damage.ArmorPenetration.strongArmorRating(),
                attackerDistance >= 0 && attackerDistance <= com.swampd.superficialtrauma.common.damage.ArmorPenetration.closeShotgunDistance(),
                needsDebridement, "none", gameTime);
    }

    /** Receives ONLY damage from penetrating hits; stopped bullets are a separate blunt instance. */
    public WoundUpdateResult applyPenetratingGunshotDamage(WoundType type, float finalDamage,
            boolean penetratedStrongArmor, boolean hitAtCloseRange, boolean needsDebridement,
            String ammoId, long gameTime) {
        if (!type.isGunshot()) {
            throw new IllegalArgumentException("Not a gunshot wound type: " + type);
        }
        if (!Float.isFinite(finalDamage) || finalDamage <= 0.0F) {
            return new WoundUpdateResult(WoundUpdateResult.Status.PENDING, null, 0.0F);
        }
        addTraumaticPain(finalDamage, gameTime);
        boolean fragmentationEligible = type != WoundType.GUNSHOT_SHOTGUN && penetratedStrongArmor;
        boolean closeRangeShot = type == WoundType.GUNSHOT_SHOTGUN && hitAtCloseRange;
        String mergeAmmo = ammoId == null || ammoId.isBlank() ? "none" : ammoId;

        Optional<WoundInstance> activeWound = wounds.stream()
                .filter(wound -> wound.type() == type)
                .filter(wound -> wound.gunshotAmmoId().equals(mergeAmmo))
                .filter(wound -> wound.isAccumulationWindowOpen(gameTime))
                .max((first, second) -> Long.compare(first.createdGameTime(), second.createdGameTime()));

        if (activeWound.isPresent()) {
            WoundInstance wound = activeWound.get();
            int previousHeartRateImpact = WoundInstance.heartRateImpactFor(type, wound.severity());
            wound.addGunshotAccumulatedDamage(
                    finalDamage,
                    fragmentationEligible,
                    closeRangeShot,
                    gameTime
            );
            if (needsDebridement) {
                wound.markNeedsDebridement(gameTime);
            }
            int newHeartRateImpact = WoundInstance.heartRateImpactFor(type, wound.severity());
            applyHeartRateImpulse(newHeartRateImpact - previousHeartRateImpact, gameTime);
            upsertWoundHistory(wound, gameTime, false);
            markChanged();
            return new WoundUpdateResult(WoundUpdateResult.Status.UPDATED, wound, wound.accumulatedDamage());
        }

        if (wounds.size() >= MAX_WOUNDS) {
            markChanged();
            return new WoundUpdateResult(WoundUpdateResult.Status.LIMIT_REACHED, null, finalDamage);
        }

        WoundInstance wound = WoundInstance.createGunshot(
                type,
                finalDamage,
                fragmentationEligible,
                closeRangeShot,
                needsDebridement,
                gameTime,
                gameTime + BalanceConfig.damageWindowTicks()
        );
        wound.setGunshotAmmoId(mergeAmmo);
        wounds.add(wound);
        applyHeartRateImpulse(WoundInstance.heartRateImpactFor(type, wound.severity()), gameTime);
        upsertWoundHistory(wound, gameTime, false);
        markChanged();
        return new WoundUpdateResult(WoundUpdateResult.Status.CREATED, wound, wound.accumulatedDamage());
    }

    private boolean applyHeartRateImpulse(int delta, long gameTime) {
        if (delta == 0) {
            return false;
        }
        int previousLevel = heartRateLevel;
        long previousDeadline = nextHeartRateRecoveryGameTime;
        long previousPause = heartRateRecoveryPausedAtGameTime;
        heartRateLevel = clamp(
                heartRateLevel + delta,
                MIN_HEART_RATE_LEVEL,
                MAX_HEART_RATE_LEVEL
        );
        scheduleHeartRateRecovery(gameTime);
        return previousLevel != heartRateLevel
                || previousDeadline != nextHeartRateRecoveryGameTime
                || previousPause != heartRateRecoveryPausedAtGameTime;
    }

    private void scheduleHeartRateRecovery(long gameTime) {
        if (heartRateLevel == 0) {
            nextHeartRateRecoveryGameTime = -1L;
            heartRateRecoveryPausedAtGameTime = -1L;
            return;
        }
        long normalizedGameTime = Math.max(0L, gameTime);
        nextHeartRateRecoveryGameTime = saturatingAdd(
                normalizedGameTime,
                HEART_RATE_RECOVERY_DELAY_TICKS
        );
        heartRateRecoveryPausedAtGameTime = pausesHeartRateRecovery()
                ? normalizedGameTime
                : -1L;
    }

    private boolean advanceHeartRateRecovery(long gameTime) {
        if (heartRateLevel == 0) {
            boolean changed = nextHeartRateRecoveryGameTime >= 0L
                    || heartRateRecoveryPausedAtGameTime >= 0L;
            nextHeartRateRecoveryGameTime = -1L;
            heartRateRecoveryPausedAtGameTime = -1L;
            return changed;
        }

        if (pausesHeartRateRecovery()) {
            if (heartRateRecoveryPausedAtGameTime < 0L) {
                heartRateRecoveryPausedAtGameTime = gameTime;
                return true;
            }
            return false;
        }

        boolean changed = false;
        if (heartRateRecoveryPausedAtGameTime >= 0L) {
            long pausedTicks = Math.max(0L, gameTime - heartRateRecoveryPausedAtGameTime);
            nextHeartRateRecoveryGameTime = shiftDeadline(nextHeartRateRecoveryGameTime, pausedTicks);
            heartRateRecoveryPausedAtGameTime = -1L;
            changed = true;
        }
        if (nextHeartRateRecoveryGameTime < 0L) {
            nextHeartRateRecoveryGameTime = saturatingAdd(gameTime, HEART_RATE_RECOVERY_DELAY_TICKS);
            return true;
        }
        if (gameTime < nextHeartRateRecoveryGameTime) {
            return changed;
        }

        long elapsedIntervals = 1L
                + (gameTime - nextHeartRateRecoveryGameTime) / HEART_RATE_RECOVERY_INTERVAL_TICKS;
        int recoveredLevels = (int) Math.min(Math.abs(heartRateLevel), elapsedIntervals);
        heartRateLevel -= Integer.signum(heartRateLevel) * recoveredLevels;
        if (heartRateLevel == 0) {
            nextHeartRateRecoveryGameTime = -1L;
        } else {
            nextHeartRateRecoveryGameTime = saturatingAdd(
                    nextHeartRateRecoveryGameTime,
                    elapsedIntervals * HEART_RATE_RECOVERY_INTERVAL_TICKS
            );
        }
        return true;
    }

    private boolean pausesHeartRateRecovery() {
        return lifeState == BodyLifeState.CARDIAC_ARREST
                || lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION
                || lifeState == BodyLifeState.BRAIN_DEAD;
    }

    public void resumeBodyProgression(long gameTime) {
        if (progressionPausedAtGameTime >= 0L && gameTime >= progressionPausedAtGameTime) {
            long pausedTicks = gameTime - progressionPausedAtGameTime;
            seriousTrauma.shiftTimers(pausedTicks);
            packingInstability.resume(gameTime, pausedTicks);
            stressEndGameTime = shiftDeadline(stressEndGameTime, pausedTicks);
            lastTraumaticDamageGameTime = shiftDeadline(lastTraumaticDamageGameTime, pausedTicks);
            traumaticShockProtectionEndGameTime = shiftDeadline(
                    traumaticShockProtectionEndGameTime,
                    pausedTicks
            );
            traumaticShockProtectionPausedAtGameTime = shiftDeadline(
                    traumaticShockProtectionPausedAtGameTime,
                    pausedTicks
            );
            nextPainRecoveryGameTime = shiftDeadline(nextPainRecoveryGameTime, pausedTicks);
            nextHeartRateRecoveryGameTime = shiftDeadline(nextHeartRateRecoveryGameTime, pausedTicks);
            heartRateRecoveryPausedAtGameTime = shiftDeadline(
                    heartRateRecoveryPausedAtGameTime,
                    pausedTicks
            );
            movementBleedingEndGameTime = shiftDeadline(movementBleedingEndGameTime, pausedTicks);
            shockWarningEndGameTime = shiftDeadline(shockWarningEndGameTime, pausedTicks);
            nextInfectionSettlementGameTime = shiftDeadline(nextInfectionSettlementGameTime, pausedTicks);
            nextCeftriaxoneInfectionReductionGameTime = shiftDeadline(
                    nextCeftriaxoneInfectionReductionGameTime,
                    pausedTicks
            );
            organophosphateNextProgressionGameTime = shiftDeadline(
                    organophosphateNextProgressionGameTime,
                    pausedTicks
            );
            activeDrugDoses.replaceAll(dose -> dose.shifted(pausedTicks));
            for (WoundInstance wound : wounds) {
                wound.shiftProgressionDeadlines(pausedTicks);
            }
        }
        progressionPausedAtGameTime = -1L;
        packingInstability.resume(gameTime, 0);
        lastWoundProgressionGameTime = Math.max(0L, gameTime);
        lastRespiratoryDistressProgressionGameTime = Math.max(0L, gameTime);
        lastEpinephrineCountdownGameTime = Math.max(0L, gameTime);
        epinephrineCountdownRemainder = 0;
    }

    public void pauseBodyProgression(long gameTime) {
        progressionPausedAtGameTime = Math.max(0L, gameTime);
        lastWoundProgressionGameTime = -1L;
        lastRespiratoryDistressProgressionGameTime = -1L;
    }

    public BodyProgressionResult advanceBodyProgression(long gameTime) {
        return advanceBodyProgression(gameTime, false, 20);
    }

    public BodyProgressionResult advanceBodyProgression(long gameTime, boolean traumaticMovement) {
        return advanceBodyProgression(gameTime, traumaticMovement, 20);
    }

    public BodyProgressionResult advanceBodyProgression(
            long gameTime,
            boolean traumaticMovement,
            int foodLevel
    ) {
        if (gameTime < 0L) {
            return BodyProgressionResult.unchanged();
        }

        int expiredDamageWindows = 0;
        Iterator<DamageWindow> windowIterator = damageWindows.values().iterator();
        while (windowIterator.hasNext()) {
            if (!windowIterator.next().isOpen(gameTime)) {
                windowIterator.remove();
                expiredDamageWindows++;
            }
        }

        if (lastWoundProgressionGameTime < 0L || gameTime < lastWoundProgressionGameTime) {
            resumeBodyProgression(gameTime);
        }

        boolean movementBleedingStateChanged = updateMovementBleedingState(gameTime, traumaticMovement);
        boolean seriousStateChanged = seriousTrauma.expire(gameTime);
        boolean drugStateChanged = expireDrugDoses(gameTime);
        OrganophosphateProgression organophosphateProgression = advanceOrganophosphatePoisoning(gameTime);
        drugStateChanged |= organophosphateProgression.changed();
        drugStateChanged |= advanceEpinephrineCountdownSlowdown(gameTime);
        boolean respiratoryDistressChanged = advanceRespiratoryDistress(gameTime);
        boolean heartRateStateChanged = advanceHeartRateRecovery(gameTime);

        int expiredTransientWoundTags = 0;
        for (WoundInstance wound : wounds) {
            if (wound.expireTransientTags(gameTime)) {
                expiredTransientWoundTags++;
            }
        }

        int progressedWounds = 0;
        int healedWounds = 0;
        boolean tourniquetStateChanged = false;
        if (wounds.isEmpty()) {
            lastWoundProgressionGameTime = gameTime;
        } else {
            long elapsedTicks = gameTime - lastWoundProgressionGameTime;
            long elapsedWholeSeconds = elapsedTicks / WOUND_PROGRESSION_INTERVAL_TICKS;
            if (elapsedWholeSeconds > 0L) {
                lastWoundProgressionGameTime += elapsedWholeSeconds * WOUND_PROGRESSION_INTERVAL_TICKS;
                Iterator<WoundInstance> iterator = wounds.iterator();
                while (iterator.hasNext()) {
                    WoundInstance wound = iterator.next();
                    tourniquetStateChanged |= wound.advanceTourniquet(lastWoundProgressionGameTime);
                    if (wound.advanceNaturalHealing(
                            (float) elapsedWholeSeconds,
                            traumaticMovement,
                            lastWoundProgressionGameTime
                    )) {
                        progressedWounds++;
                    }
                    if (wound.isHealed()) {
                        upsertWoundHistory(wound, lastWoundProgressionGameTime, true);
                        iterator.remove();
                        healedWounds++;
                    }
                }
            }
        }

        if (healedWounds > 0) {
            movementBleedingStateChanged |= updateMovementBleedingState(gameTime, traumaticMovement);
        }

        float bleedingDamage = 0.0F;
        boolean bleedingTimerChanged = false;
        for (WoundInstance wound : wounds) {
            long previousDeadline = wound.nextBleedingGameTime();
            bleedingDamage += wound.advanceBleeding(gameTime, movementBleedingActive);
            bleedingTimerChanged |= previousDeadline != wound.nextBleedingGameTime();
        }

        float woundInfectionIncrease = 0.0F;
        for (WoundInstance wound : wounds) {
            woundInfectionIncrease += wound.advanceInfection(gameTime);
        }
        float infectionChange = changeInfection(woundInfectionIncrease);
        long previousCeftriaxoneDeadline = nextCeftriaxoneInfectionReductionGameTime;
        float ceftriaxoneInfectionChange = advanceCeftriaxoneInfectionReduction(gameTime);
        infectionChange += ceftriaxoneInfectionChange;
        drugStateChanged |= ceftriaxoneInfectionChange != 0.0F
                || previousCeftriaxoneDeadline != nextCeftriaxoneInfectionReductionGameTime;
        long previousInfectionSettlement = nextInfectionSettlementGameTime;
        infectionChange += advanceSystemicInfection(gameTime, foodLevel);
        boolean infectionTimerChanged = previousInfectionSettlement != nextInfectionSettlementGameTime;

        boolean becameHypoxic = false;
        if (respiratoryDistress() >= RESPIRATORY_DISTRESS_COLLAPSE_THRESHOLD
                && lifeState == BodyLifeState.ACTIVE) {
            enterIncapacitated(CollapseReason.HYPOXIA, gameTime);
            becameHypoxic = true;
        }

        boolean becameSeptic = false;
        if (infection >= 20.0F && lifeState == BodyLifeState.ACTIVE) {
            enterIncapacitated(CollapseReason.SEPSIS, gameTime);
            becameSeptic = true;
        }

        boolean becameOverdosed = false;
        if (bloodDrugConcentration >= OVERDOSE_THRESHOLD && lifeState == BodyLifeState.ACTIVE) {
            enterIncapacitated(CollapseReason.OVERDOSE, gameTime);
            becameOverdosed = true;
        }

        ShockProgression shockProgression = advanceTraumaticShock(gameTime);
        DownedProgression downedProgression = advanceDownedProgression(gameTime);
        float recoveredBasePain = isShockWarningActive(gameTime)
                ? 0.0F
                : recoverBasePain(gameTime);
        return finishBodyProgression(
                progressedWounds,
                healedWounds,
                expiredDamageWindows,
                expiredTransientWoundTags,
                recoveredBasePain,
                bleedingDamage,
                infectionChange,
                becameSeptic,
                infectionTimerChanged,
                drugStateChanged,
                respiratoryDistressChanged,
                heartRateStateChanged || seriousStateChanged,
                becameOverdosed || becameHypoxic || organophosphateProgression.becameIncapacitated(),
                bleedingTimerChanged,
                movementBleedingStateChanged,
                tourniquetStateChanged,
                shockProgression,
                downedProgression
        );
    }

    private BodyProgressionResult finishBodyProgression(
            int progressedWounds,
            int healedWounds,
            int expiredDamageWindows,
            int expiredTransientWoundTags,
            float recoveredBasePain,
            float bleedingDamage,
            float infectionChange,
            boolean becameSeptic,
            boolean infectionTimerChanged,
            boolean drugStateChanged,
            boolean respiratoryDistressChanged,
            boolean heartRateStateChanged,
            boolean becameOverdosed,
            boolean bleedingTimerChanged,
            boolean movementBleedingStateChanged,
            boolean tourniquetStateChanged,
            ShockProgression shockProgression,
            DownedProgression downedProgression
    ) {
        if (progressedWounds == 0
                && healedWounds == 0
                && expiredDamageWindows == 0
                && expiredTransientWoundTags == 0
                && recoveredBasePain <= 0.0F
                && bleedingDamage <= 0.0F
                && Math.abs(infectionChange) <= 0.0001F
                && !becameSeptic
                && !infectionTimerChanged
                && !drugStateChanged
                && !respiratoryDistressChanged
                && !heartRateStateChanged
                && !becameOverdosed
                && !bleedingTimerChanged
                && !movementBleedingStateChanged
                && !tourniquetStateChanged
                && !shockProgression.changed()
                && !downedProgression.changed()) {
            return BodyProgressionResult.unchanged();
        }

        markChanged();
        return new BodyProgressionResult(
                true,
                progressedWounds,
                healedWounds,
                expiredDamageWindows,
                expiredTransientWoundTags,
                recoveredBasePain,
                bleedingDamage,
                infectionChange,
                shockProgression.warningStarted(),
                shockProgression.warningCancelled(),
                becameSeptic || becameOverdosed || shockProgression.becameIncapacitated(),
                downedProgression.bloodOxygenChanged(),
                downedProgression.becameCardiacArrest(),
                downedProgression.becameBrainDead()
        );
    }

    private ShockProgression advanceTraumaticShock(long gameTime) {
        if (lifeState != BodyLifeState.ACTIVE) {
            if (shockWarningEndGameTime >= 0L) {
                shockWarningEndGameTime = -1L;
                return ShockProgression.cancelled();
            }
            return ShockProgression.unchanged();
        }

        if (activeEpinephrineDoseCount() > 0) {
            if (shockWarningEndGameTime >= 0L) {
                shockWarningEndGameTime = -1L;
                nextPainRecoveryGameTime = basePain > 0.0F
                        ? Math.max(gameTime, stressEndGameTime) + PAIN_RECOVERY_INTERVAL_TICKS
                        : -1L;
                return ShockProgression.cancelled();
            }
            return ShockProgression.unchanged();
        }

        if (isTraumaticShockProtectionActive(gameTime)) {
            if (shockWarningEndGameTime >= 0L) {
                shockWarningEndGameTime = -1L;
                nextPainRecoveryGameTime = basePain > 0.0F
                        ? Math.max(gameTime, stressEndGameTime) + PAIN_RECOVERY_INTERVAL_TICKS
                        : -1L;
                return ShockProgression.cancelled();
            }
            return ShockProgression.unchanged();
        }

        if (shockWarningEndGameTime >= 0L) {
            if (pain() < TRAUMATIC_SHOCK_PAIN_THRESHOLD) {
                shockWarningEndGameTime = -1L;
                nextPainRecoveryGameTime = basePain > 0.0F
                        ? gameTime + PAIN_RECOVERY_INTERVAL_TICKS
                        : -1L;
                return ShockProgression.cancelled();
            }
            if (gameTime >= shockWarningEndGameTime) {
                enterIncapacitated(CollapseReason.TRAUMATIC_SHOCK, gameTime);
                nextPainRecoveryGameTime = basePain > 0.0F
                        ? gameTime + PAIN_RECOVERY_INTERVAL_TICKS
                        : -1L;
                return ShockProgression.incapacitated();
            }
            return ShockProgression.unchanged();
        }

        if (pain() >= TRAUMATIC_SHOCK_PAIN_THRESHOLD) {
            shockWarningEndGameTime = gameTime + SHOCK_WARNING_DURATION_TICKS;
            nextPainRecoveryGameTime = basePain > 0.0F
                    ? shockWarningEndGameTime + PAIN_RECOVERY_INTERVAL_TICKS
                    : -1L;
            return ShockProgression.started();
        }
        return ShockProgression.unchanged();
    }

    private void enterIncapacitated(CollapseReason reason, long gameTime) {
        clearDownedPoseSnapshot();
        resuscitationContributors.clear();
        downingHitRecord = null;
        voluntaryDeath = false;
        administrativeDeath = false;
        lifeState = BodyLifeState.INCAPACITATED;
        collapseReason = reason == null || reason == CollapseReason.NONE
                ? CollapseReason.LETHAL_DAMAGE
                : reason;
        bloodOxygen = INITIAL_INCAPACITATED_BLOOD_OXYGEN;
        bloodOxygenDeadlineGameTime = gameTime
                + Math.round(INITIAL_INCAPACITATED_BLOOD_OXYGEN * BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS));
        brainDeathDeadlineGameTime = -1L;
        cardiacArrestEventId = null;
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = -1L;
        defibrillationAttemptMask = 0;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        awakeningRecoveryEndGameTime = -1L;
        shockWarningEndGameTime = -1L;
        lastEpinephrineCountdownGameTime = gameTime;
        epinephrineCountdownRemainder = 0;
    }

    private boolean meetsAwakeningRequirements(float vanillaHealth, float maximumHealth) {
        if (!Float.isFinite(vanillaHealth)
                || infection >= 20.0F
                || organophosphatePoisoningStage > 0
                || bloodDrugConcentration >= OVERDOSE_THRESHOLD
                || respiratoryDistress() >= RESPIRATORY_DISTRESS_COLLAPSE_THRESHOLD) {
            return false;
        }
        double healthThreshold = BalanceConfig.awakeningHealthThreshold(collapseReason, maximumHealth);
        return switch (collapseReason) {
            case TRAUMATIC_SHOCK -> pain() < TRAUMATIC_SHOCK_AWAKENING_PAIN_THRESHOLD
                    && vanillaHealth > healthThreshold;
            case HEMORRHAGIC_SHOCK -> vanillaHealth > healthThreshold && allBleedingWoundsControlled();
            case OVERDOSE -> bloodDrugConcentration <= OVERDOSE_AWAKENING_THRESHOLD;
            case HYPOXIA -> respiratoryDistress() <= RESPIRATORY_DISTRESS_AWAKENING_THRESHOLD
                    && vanillaHealth > healthThreshold;
            case ORGANOPHOSPHATE_POISONING -> vanillaHealth > healthThreshold;
            case SEPSIS -> infection < 4.0F && vanillaHealth > healthThreshold;
            default -> false;
        };
    }

    private boolean allBleedingWoundsControlled() {
        return wounds.stream().allMatch(wound ->
                wound.untreatedBleedingLevel(true) <= 0 || wound.bleedingLevel(true) <= 0
        );
    }

    private void finishAwakening(long gameTime) {
        lifeState = BodyLifeState.ACTIVE;
        collapseReason = CollapseReason.NONE;
        downingHitRecord = null;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        awakeningRecoveryEndGameTime = saturatingAdd(gameTime, AWAKENING_RECOVERY_DURATION_TICKS);
        bloodOxygen = MAX_BLOOD_OXYGEN;
        bloodOxygenDeadlineGameTime = -1L;
        brainDeathDeadlineGameTime = -1L;
        cardiacArrestEventId = null;
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = -1L;
        defibrillationAttemptMask = 0;
        clearDownedPoseSnapshot();
        clearInfusion();
        lastEpinephrineCountdownGameTime = -1L;
        epinephrineCountdownRemainder = 0;
    }

    private void restoreCirculation(long gameTime) {
        lifeState = BodyLifeState.INCAPACITATED;
        bloodOxygen = POST_RESUSCITATION_BLOOD_OXYGEN;
        bloodOxygenDeadlineGameTime = saturatingAdd(
                gameTime,
                Math.round(POST_RESUSCITATION_BLOOD_OXYGEN * BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS))
        );
        brainDeathDeadlineGameTime = -1L;
        cardiacArrestEventId = null;
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = -1L;
        defibrillationAttemptMask = 0;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        lastEpinephrineCountdownGameTime = gameTime;
        epinephrineCountdownRemainder = 0;
    }

    private void enterBrainDeath() {
        lifeState = BodyLifeState.BRAIN_DEAD;
        bloodOxygen = 0.0F;
        bloodOxygenDeadlineGameTime = -1L;
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = -1L;
        defibrillationAttemptMask = 0;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        clearInfusion();
        lastEpinephrineCountdownGameTime = -1L;
        epinephrineCountdownRemainder = 0;
    }

    private void clearInfusion() {
        infusionType = InfusionType.NONE;
        infusionEndGameTime = -1L;
        nextInfusionPulseGameTime = -1L;
    }

    private DownedProgression advanceDownedProgression(long gameTime) {
        boolean bloodOxygenChanged = false;
        boolean becameCardiacArrest = false;
        boolean becameBrainDead = false;

        if (lifeState == BodyLifeState.INCAPACITATED || lifeState == BodyLifeState.AWAKENING) {
            ensureBloodOxygenDeadline(gameTime);
            float previousBloodOxygen = bloodOxygen;
            long remainingTicks = Math.max(0L, bloodOxygenDeadlineGameTime - gameTime);
            bloodOxygen = clamp(
                    (float) Math.ceil(remainingTicks / (double) BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS)),
                    0.0F,
                    MAX_BLOOD_OXYGEN
            );
            bloodOxygenChanged = Float.compare(previousBloodOxygen, bloodOxygen) != 0;

            if (remainingTicks == 0L) {
                long cardiacArrestStart = bloodOxygenDeadlineGameTime;
                lifeState = BodyLifeState.CARDIAC_ARREST;
                awakeningEndGameTime = -1L;
                bloodOxygen = 0.0F;
                bloodOxygenDeadlineGameTime = -1L;
                brainDeathDeadlineGameTime = cardiacArrestStart + BalanceConfig.downedTicks(CARDIAC_ARREST_DURATION_TICKS);
                cardiacArrestEventId = UUID.randomUUID();
                accumulatedCprSeconds = 0;
                ventricularFibrillationEndGameTime = -1L;
                defibrillationAttemptMask = 0;
                becameCardiacArrest = true;
            }
        }

        if (lifeState == BodyLifeState.CARDIAC_ARREST
                || lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION) {
            ensureBrainDeathDeadline(gameTime);
            if (lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION
                    && ventricularFibrillationEndGameTime >= 0L
                    && gameTime >= ventricularFibrillationEndGameTime) {
                lifeState = BodyLifeState.CARDIAC_ARREST;
                accumulatedCprSeconds = 0;
                ventricularFibrillationEndGameTime = -1L;
                becameCardiacArrest = true;
            }
            if (gameTime >= brainDeathDeadlineGameTime) {
                enterBrainDeath();
                becameBrainDead = true;
            }
        }

        return new DownedProgression(bloodOxygenChanged, becameCardiacArrest, becameBrainDead);
    }

    private void ensureBloodOxygenDeadline(long gameTime) {
        if (bloodOxygenDeadlineGameTime >= 0L) {
            return;
        }
        bloodOxygenDeadlineGameTime = gameTime
                + Math.round((double) clamp(bloodOxygen, 0.0F, MAX_BLOOD_OXYGEN)
                * BalanceConfig.downedTicks(BLOOD_OXYGEN_POINT_DURATION_TICKS));
    }

    private void ensureBrainDeathDeadline(long gameTime) {
        if (brainDeathDeadlineGameTime < 0L) {
            brainDeathDeadlineGameTime = gameTime + BalanceConfig.downedTicks(CARDIAC_ARREST_DURATION_TICKS);
        }
        if (cardiacArrestEventId == null) {
            cardiacArrestEventId = UUID.randomUUID();
        }
    }

    public boolean forceRecoverForDebug() {
        boolean changed = lifeState != BodyLifeState.ACTIVE
                || !seriousTrauma.conditions().isEmpty()
                || seriousTrauma.damage(GunshotRegion.HEAD) > 0
                || seriousTrauma.damage(GunshotRegion.CHEST) > 0
                || collapseReason != CollapseReason.NONE
                || shockWarningEndGameTime >= 0L
                || basePain > 0.0F
                || !activeDrugDoses.isEmpty()
                || bloodDrugConcentration > 0.0F
                || Float.compare(baseRespiratoryDistress, 0.0F) != 0
                || organophosphatePoisoningStage > 0
                || organophosphateNextProgressionGameTime >= 0L
                || stressEndGameTime >= 0L
                || lastTraumaticDamageGameTime >= 0L
                || traumaticShockProtectionEndGameTime >= 0L
                || traumaticShockProtectionPausedAtGameTime >= 0L
                || nextPainRecoveryGameTime >= 0L
                || bloodOxygen < MAX_BLOOD_OXYGEN
                || bloodOxygenDeadlineGameTime >= 0L
                || brainDeathDeadlineGameTime >= 0L
                || cardiacArrestEventId != null
                || accumulatedCprSeconds > 0
                || ventricularFibrillationEndGameTime >= 0L
                || defibrillationAttemptMask != 0
                || awakeningEndGameTime >= 0L
                || awakeningRetryGameTime >= 0L
                || awakeningRecoveryEndGameTime >= 0L
                || !resuscitationContributors.isEmpty()
                || infusionType != InfusionType.NONE
                || downedGameTime >= 0L
                || downingHitRecord != null
                || voluntaryDeath
                || administrativeDeath;
        if (!changed) {
            return false;
        }

        seriousTrauma.clear();
        packingInstability.clear();
        packingDropNotice = false;
        wounds.forEach(WoundInstance::clearPneumothoraxWound);
        wounds.forEach(WoundInstance::clearGunshotRegions);
        lifeState = BodyLifeState.ACTIVE;
        collapseReason = CollapseReason.NONE;
        shockWarningEndGameTime = -1L;
        basePain = 0.0F;
        activeDrugDoses.clear();
        bloodDrugConcentration = 0.0F;
        nextCeftriaxoneInfectionReductionGameTime = -1L;
        heartRateLevel = 0;
        nextHeartRateRecoveryGameTime = -1L;
        heartRateRecoveryPausedAtGameTime = -1L;
        baseRespiratoryDistress = 0.0F;
        lastRespiratoryDistressProgressionGameTime = -1L;
        organophosphatePoisoningStage = 0;
        organophosphateNextProgressionGameTime = -1L;
        lastEpinephrineCountdownGameTime = -1L;
        epinephrineCountdownRemainder = 0;
        bloodOxygen = MAX_BLOOD_OXYGEN;
        bloodOxygenDeadlineGameTime = -1L;
        brainDeathDeadlineGameTime = -1L;
        cardiacArrestEventId = null;
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = -1L;
        defibrillationAttemptMask = 0;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        awakeningRecoveryEndGameTime = -1L;
        resuscitationContributors.clear();
        clearInfusion();
        clearDownedPoseSnapshot();
        downingHitRecord = null;
        voluntaryDeath = false;
        administrativeDeath = false;
        stressEndGameTime = -1L;
        lastTraumaticDamageGameTime = -1L;
        traumaticShockProtectionEndGameTime = -1L;
        traumaticShockProtectionPausedAtGameTime = -1L;
        nextPainRecoveryGameTime = -1L;
        markChanged();
        return true;
    }

    public boolean forceCardiacRhythmForDebug(BodyLifeState rhythm, long gameTime) {
        if (rhythm != BodyLifeState.CARDIAC_ARREST
                && rhythm != BodyLifeState.VENTRICULAR_FIBRILLATION) {
            return false;
        }
        clearDownedPoseSnapshot();
        resuscitationContributors.clear();
        downingHitRecord = null;
        voluntaryDeath = false;
        administrativeDeath = false;
        lifeState = rhythm;
        collapseReason = CollapseReason.HEMORRHAGIC_SHOCK;
        bloodOxygen = 0.0F;
        bloodOxygenDeadlineGameTime = -1L;
        brainDeathDeadlineGameTime = saturatingAdd(gameTime, BalanceConfig.downedTicks(CARDIAC_ARREST_DURATION_TICKS));
        cardiacArrestEventId = UUID.randomUUID();
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = rhythm == BodyLifeState.VENTRICULAR_FIBRILLATION
                ? saturatingAdd(gameTime, BalanceConfig.downedTicks(VENTRICULAR_FIBRILLATION_DURATION_TICKS))
                : -1L;
        defibrillationAttemptMask = 0;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        awakeningRecoveryEndGameTime = -1L;
        shockWarningEndGameTime = -1L;
        clearInfusion();
        lastEpinephrineCountdownGameTime = gameTime;
        epinephrineCountdownRemainder = 0;
        markChanged();
        return true;
    }

    public void resetAllForDebug() {
        long nextRevision = revision == Long.MAX_VALUE ? Long.MAX_VALUE : revision + 1L;
        resetToDefaults();
        revision = nextRevision;
    }

    private boolean updateMovementBleedingState(long gameTime, boolean traumaticMovement) {
        boolean previousState = movementBleedingActive;
        boolean hasMovementBleedingWound = wounds.stream()
                .anyMatch(wound -> wound.woundTags().contains(WoundTag.MOVEMENT_BLEEDING_1));
        if (!hasMovementBleedingWound) {
            movementBleedingEndGameTime = -1L;
            movementBleedingActive = false;
            return previousState;
        }

        if (traumaticMovement) {
            movementBleedingEndGameTime = gameTime + MOVEMENT_BLEEDING_LINGER_TICKS;
        }
        movementBleedingActive = movementBleedingEndGameTime >= 0L
                && gameTime < movementBleedingEndGameTime;
        return previousState != movementBleedingActive;
    }

    private void addTraumaticPain(float finalDamage, long gameTime) {
        basePain = clamp(basePain + BalanceConfig.traumaticPain(finalDamage), 0.0F, 30.0F);
        stressEndGameTime = Math.max(stressEndGameTime, gameTime + STRESS_DURATION_TICKS);
        nextPainRecoveryGameTime = stressEndGameTime + PAIN_RECOVERY_INTERVAL_TICKS;
        settleTraumaticShockProtectionPause(gameTime);
        lastTraumaticDamageGameTime = gameTime;
        traumaticShockProtectionEndGameTime = Math.max(
                traumaticShockProtectionEndGameTime,
                saturatingAdd(gameTime, currentTraumaticShockProtectionDurationTicks())
        );
        if (activeOpioidEquivalentLayerCount() >= OPIOID_SHOCK_PROTECTION_PAUSE_LAYERS) {
            traumaticShockProtectionPausedAtGameTime = gameTime;
        }
    }

    private long currentTraumaticShockProtectionDurationTicks() {
        if (activeOpioidEquivalentLayerCount() > 0) {
            return OPIOID_SHOCK_PROTECTION_TICKS;
        }
        return switch (Math.min(3, activeDoseCount(MedicationType.PARACETAMOL))) {
            case 1 -> PARACETAMOL_ONE_SHOCK_PROTECTION_TICKS;
            case 2 -> PARACETAMOL_TWO_SHOCK_PROTECTION_TICKS;
            case 3 -> PARACETAMOL_THREE_SHOCK_PROTECTION_TICKS;
            default -> STRESS_DURATION_TICKS;
        };
    }

    private void refreshTraumaticShockProtectionForMedicationChange(long gameTime) {
        settleTraumaticShockProtectionPause(gameTime);
        if (lastTraumaticDamageGameTime >= 0L) {
            traumaticShockProtectionEndGameTime = Math.max(
                    traumaticShockProtectionEndGameTime,
                    saturatingAdd(
                            lastTraumaticDamageGameTime,
                            currentTraumaticShockProtectionDurationTicks()
                    )
            );
            if (activeOpioidEquivalentLayerCount() >= OPIOID_SHOCK_PROTECTION_PAUSE_LAYERS) {
                traumaticShockProtectionPausedAtGameTime = gameTime;
            }
        }
    }

    private void settleTraumaticShockProtectionPause(long gameTime) {
        if (traumaticShockProtectionPausedAtGameTime < 0L) {
            return;
        }
        long pausedTicks = Math.max(0L, gameTime - traumaticShockProtectionPausedAtGameTime);
        traumaticShockProtectionEndGameTime = shiftDeadline(
                traumaticShockProtectionEndGameTime,
                pausedTicks
        );
        traumaticShockProtectionPausedAtGameTime = -1L;
    }

    private float recoverBasePain(long gameTime) {
        if (basePain <= 0.0F || nextPainRecoveryGameTime < 0L || gameTime < nextPainRecoveryGameTime) {
            return 0.0F;
        }

        long recoverySteps = 1L
                + (gameTime - nextPainRecoveryGameTime) / PAIN_RECOVERY_INTERVAL_TICKS;
        float previousPain = basePain;
        float recoveryAmount = recoverySteps * basePainRecoveryPerInterval();
        basePain = Math.max(0.0F, basePain - recoveryAmount);
        if (basePain <= 0.0F) {
            nextPainRecoveryGameTime = -1L;
        } else {
            nextPainRecoveryGameTime += recoverySteps * PAIN_RECOVERY_INTERVAL_TICKS;
        }
        return previousPain - basePain;
    }

    private static long shiftDeadline(long deadline, long deltaTicks) {
        return deadline < 0L ? -1L : deadline + Math.max(0L, deltaTicks);
    }

    private static long saturatingSubtract(long value, long decrement) {
        if (decrement <= 0L) {
            return value;
        }
        return value < Long.MIN_VALUE + decrement ? Long.MIN_VALUE : value - decrement;
    }

    private static long saturatingAdd(long value, long increment) {
        if (increment <= 0L) {
            return value;
        }
        return value > Long.MAX_VALUE - increment ? Long.MAX_VALUE : value + increment;
    }

    public void copyFrom(BodyState other) {
        deserializeNBT(other.serializeNBT());
    }

    public void copyPersistentKnowledgeFrom(BodyState other) {
        if (other == null) {
            return;
        }
        boolean changed = false;
        if (other.firstAidSkill && !firstAidSkill) {
            firstAidSkill = true;
            changed = true;
        }
        if (other.surgerySkill && !surgerySkill) {
            surgerySkill = true;
            changed = true;
        }
        if (other.forensicSkill && !forensicSkill) {
            forensicSkill = true;
            changed = true;
        }
        if (changed) {
            markChanged();
        }
    }

    private void upsertWoundHistory(WoundInstance wound, long gameTime, boolean healed) {
        int existingIndex = -1;
        for (int i = 0; i < woundHistory.size(); i++) {
            if (woundHistory.get(i).woundId().equals(wound.id())) {
                existingIndex = i;
                break;
            }
        }

        WoundHistoryEntry entry;
        if (existingIndex >= 0) {
            WoundHistoryEntry existing = woundHistory.remove(existingIndex);
            entry = healed
                    ? existing.healed(wound, gameTime)
                    : existing.refreshed(wound, gameTime);
        } else {
            entry = WoundHistoryEntry.active(wound, gameTime);
            if (healed) {
                entry = entry.healed(wound, gameTime);
            }
        }
        woundHistory.add(entry);
        woundHistory.sort(Comparator
                .comparingLong(WoundHistoryEntry::lastTraumaGameTime)
                .thenComparingLong(WoundHistoryEntry::createdGameTime)
                .thenComparing(history -> history.woundId().toString()));
        while (woundHistory.size() > MAX_WOUND_HISTORY) {
            woundHistory.remove(0);
        }
    }

    private void markChanged() {
        revision++;
    }

    private void addInfection(float amount) {
        changeInfection(amount);
    }

    private float changeInfection(float amount) {
        if (amount == 0.0F) {
            return 0.0F;
        }
        float previous = infection;
        infection = clamp(infection + amount, 0.0F, 20.0F);
        return infection - previous;
    }

    private float advanceSystemicInfection(long gameTime, int foodLevel) {
        if (infection <= 0.0F) {
            nextInfectionSettlementGameTime = -1L;
            return 0.0F;
        }
        boolean nutritionRecovery = foodLevel > 18;
        if (!nutritionRecovery && hasSystemicInfectionGrowthSuppression()) {
            nextInfectionSettlementGameTime = saturatingAdd(
                    gameTime,
                    INFECTION_SETTLEMENT_INTERVAL_TICKS
            );
            return 0.0F;
        }
        if (!nutritionRecovery && infection >= 20.0F) {
            nextInfectionSettlementGameTime = -1L;
            return 0.0F;
        }
        if (nextInfectionSettlementGameTime < 0L) {
            nextInfectionSettlementGameTime = gameTime + INFECTION_SETTLEMENT_INTERVAL_TICKS;
            return 0.0F;
        }
        if (gameTime < nextInfectionSettlementGameTime) {
            return 0.0F;
        }

        float totalChange = 0.0F;
        while (gameTime >= nextInfectionSettlementGameTime
                && infection > 0.0F
                && (nutritionRecovery || infection < 20.0F)) {
            float step = nutritionRecovery ? -0.25F : systemicInfectionGrowth(infection);
            totalChange += changeInfection(step);
            nextInfectionSettlementGameTime += INFECTION_SETTLEMENT_INTERVAL_TICKS;
        }
        if (infection <= 0.0F || (!nutritionRecovery && infection >= 20.0F)) {
            nextInfectionSettlementGameTime = -1L;
        }
        return totalChange;
    }

    private float advanceCeftriaxoneInfectionReduction(long gameTime) {
        if (activeCeftriaxoneDoseCount() <= 0) {
            nextCeftriaxoneInfectionReductionGameTime = -1L;
            return 0.0F;
        }
        if (nextCeftriaxoneInfectionReductionGameTime < 0L) {
            nextCeftriaxoneInfectionReductionGameTime = saturatingAdd(
                    gameTime,
                    CEFTRIAXONE_INFECTION_REDUCTION_INTERVAL_TICKS
            );
            return 0.0F;
        }

        float totalChange = 0.0F;
        while (gameTime >= nextCeftriaxoneInfectionReductionGameTime) {
            float reduction = ThreadLocalRandom.current().nextInt(15, 21) / 10.0F;
            totalChange += changeInfection(-reduction);
            nextCeftriaxoneInfectionReductionGameTime = saturatingAdd(
                    nextCeftriaxoneInfectionReductionGameTime,
                    CEFTRIAXONE_INFECTION_REDUCTION_INTERVAL_TICKS
            );
        }
        return totalChange;
    }

    private static float systemicInfectionGrowth(float currentInfection) {
        if (currentInfection <= 5.0F) {
            return 0.5F;
        }
        if (currentInfection <= 10.0F) {
            return 1.0F;
        }
        return 1.5F;
    }

    private boolean expireDrugDoses(long gameTime) {
        boolean hadInfectionGrowthSuppression = hasSystemicInfectionGrowthSuppression();
        int previousSize = activeDrugDoses.size();
        activeDrugDoses.removeIf(dose -> dose.isExpired(gameTime));
        if (activeDrugDoses.size() == previousSize) {
            return false;
        }
        if (hadInfectionGrowthSuppression && !hasSystemicInfectionGrowthSuppression()) {
            nextInfectionSettlementGameTime = saturatingAdd(gameTime, INFECTION_SETTLEMENT_INTERVAL_TICKS);
        }
        if (activeCeftriaxoneDoseCount() <= 0) {
            nextCeftriaxoneInfectionReductionGameTime = -1L;
        }
        recalculateBloodDrugConcentration();
        refreshTraumaticShockProtectionForMedicationChange(gameTime);
        return true;
    }

    private OrganophosphateProgression advanceOrganophosphatePoisoning(long gameTime) {
        if (organophosphatePoisoningStage <= 0) {
            boolean changed = organophosphateNextProgressionGameTime >= 0L
                    || organophosphatePendingReductionTicks > 0L;
            organophosphateNextProgressionGameTime = -1L;
            organophosphatePendingReductionTicks = 0L;
            return new OrganophosphateProgression(changed, false);
        }
        if (activeAtropineDoseCount() > 0) {
            boolean changed = organophosphatePoisoningStage != 1
                    || organophosphateNextProgressionGameTime >= 0L;
            organophosphatePoisoningStage = 1;
            organophosphateNextProgressionGameTime = -1L;
            if (resolveOrganophosphateAntidotes()) {
                changed = true;
            }
            return new OrganophosphateProgression(changed, false);
        }
        if (organophosphatePoisoningStage >= MAX_ORGANOPHOSPHATE_POISONING_STAGE) {
            organophosphateNextProgressionGameTime = -1L;
            organophosphatePendingReductionTicks = 0L;
            return OrganophosphateProgression.unchanged();
        }
        if (organophosphateNextProgressionGameTime < 0L) {
            organophosphateNextProgressionGameTime = reducedOrganophosphateDeadline(gameTime);
            return new OrganophosphateProgression(true, false);
        }
        if (gameTime < organophosphateNextProgressionGameTime) {
            return OrganophosphateProgression.unchanged();
        }

        organophosphatePoisoningStage++;
        organophosphatePendingReductionTicks = 0L;
        organophosphateNextProgressionGameTime = nextOrganophosphateDeadline(gameTime);
        boolean becameIncapacitated = false;
        if (organophosphatePoisoningStage >= MAX_ORGANOPHOSPHATE_POISONING_STAGE
                && lifeState == BodyLifeState.ACTIVE) {
            enterIncapacitated(CollapseReason.ORGANOPHOSPHATE_POISONING, gameTime);
            becameIncapacitated = true;
        }
        return new OrganophosphateProgression(true, becameIncapacitated);
    }

    private long nextOrganophosphateDeadline(long gameTime) {
        return switch (organophosphatePoisoningStage) {
            case 1 -> randomDeadline(
                    gameTime,
                    ORGANOPHOSPHATE_STAGE_ONE_MIN_TICKS,
                    ORGANOPHOSPHATE_STAGE_ONE_MAX_TICKS
            );
            case 2 -> randomDeadline(
                    gameTime,
                    ORGANOPHOSPHATE_STAGE_TWO_MIN_TICKS,
                    ORGANOPHOSPHATE_STAGE_TWO_MAX_TICKS
            );
            default -> -1L;
        };
    }

    private long reducedOrganophosphateDeadline(long gameTime) {
        long deadline = nextOrganophosphateDeadline(gameTime);
        if (deadline < 0L || organophosphatePendingReductionTicks <= 0L) {
            organophosphatePendingReductionTicks = 0L;
            return deadline;
        }
        long reducedDeadline = Math.max(gameTime, deadline - organophosphatePendingReductionTicks);
        organophosphatePendingReductionTicks = 0L;
        return reducedDeadline;
    }

    private boolean resolveOrganophosphateAntidotes() {
        if (organophosphatePoisoningStage == 1 && activePralidoximeDoseCount() > 0) {
            organophosphatePoisoningStage = 0;
            organophosphateNextProgressionGameTime = -1L;
            organophosphatePendingReductionTicks = 0L;
            return true;
        }
        return false;
    }

    private static long randomDeadline(long gameTime, long minimumTicks, long maximumTicks) {
        long delay = ThreadLocalRandom.current().nextLong(minimumTicks, maximumTicks + 1L);
        return saturatingAdd(gameTime, delay);
    }

    private boolean advanceRespiratoryDistress(long gameTime) {
        if (lifeState == BodyLifeState.BRAIN_DEAD) {
            lastRespiratoryDistressProgressionGameTime = gameTime;
            return false;
        }
        if (lastRespiratoryDistressProgressionGameTime < 0L
                || gameTime < lastRespiratoryDistressProgressionGameTime) {
            lastRespiratoryDistressProgressionGameTime = gameTime;
            return false;
        }

        long elapsedTicks = gameTime - lastRespiratoryDistressProgressionGameTime;
        long elapsedWholeSeconds = elapsedTicks / WOUND_PROGRESSION_INTERVAL_TICKS;
        if (elapsedWholeSeconds <= 0L) {
            return false;
        }
        lastRespiratoryDistressProgressionGameTime +=
                elapsedWholeSeconds * WOUND_PROGRESSION_INTERVAL_TICKS;

        float previous = baseRespiratoryDistress;
        int epinephrineLayers = activeEpinephrineDoseCount();
        if (hasOpenPneumothorax()) {
            baseRespiratoryDistress = Math.min(MAX_RESPIRATORY_DISTRESS,
                    baseRespiratoryDistress + elapsedWholeSeconds * .20F);
            return Float.compare(previous, baseRespiratoryDistress) != 0;
        }
        float recoveryPerSecond = RESPIRATORY_DISTRESS_NATURAL_RECOVERY_PER_SECOND
                + epinephrineLayers
                * RESPIRATORY_DISTRESS_EPINEPHRINE_RECOVERY_PER_LAYER_PER_SECOND;
        float recovery = elapsedWholeSeconds * recoveryPerSecond;
        baseRespiratoryDistress = Math.max(
                MIN_BASE_RESPIRATORY_DISTRESS,
                baseRespiratoryDistress - recovery
        );
        baseRespiratoryDistress = clamp(
                baseRespiratoryDistress,
                MIN_BASE_RESPIRATORY_DISTRESS,
                MAX_RESPIRATORY_DISTRESS
        );
        return Float.compare(previous, baseRespiratoryDistress) != 0;
    }

    private boolean advanceEpinephrineCountdownSlowdown(long gameTime) {
        int effectiveLayers = Math.min(
                MAX_EFFECTIVE_EPINEPHRINE_COUNTDOWN_LAYERS,
                activeEpinephrineDoseCount()
        );
        if (canAct() || lifeState == BodyLifeState.BRAIN_DEAD || effectiveLayers <= 0) {
            lastEpinephrineCountdownGameTime = gameTime;
            epinephrineCountdownRemainder = 0;
            return false;
        }
        if (lastEpinephrineCountdownGameTime < 0L || gameTime < lastEpinephrineCountdownGameTime) {
            lastEpinephrineCountdownGameTime = gameTime;
            epinephrineCountdownRemainder = 0;
            return false;
        }

        long elapsedTicks = gameTime - lastEpinephrineCountdownGameTime;
        lastEpinephrineCountdownGameTime = gameTime;
        if (elapsedTicks <= 0L) {
            return false;
        }
        int slowdownWeight = effectiveLayers == 1 ? 2 : 3;
        long slowedNumerator = elapsedTicks * slowdownWeight + epinephrineCountdownRemainder;
        long extensionTicks = slowedNumerator / EPINEPHRINE_COUNTDOWN_SLOWDOWN_DENOMINATOR;
        epinephrineCountdownRemainder = (int) (
                slowedNumerator % EPINEPHRINE_COUNTDOWN_SLOWDOWN_DENOMINATOR
        );
        if (extensionTicks <= 0L) {
            return false;
        }

        if (lifeState == BodyLifeState.INCAPACITATED || lifeState == BodyLifeState.AWAKENING) {
            bloodOxygenDeadlineGameTime = shiftDeadline(bloodOxygenDeadlineGameTime, extensionTicks);
        } else if (lifeState == BodyLifeState.CARDIAC_ARREST
                || lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION) {
            brainDeathDeadlineGameTime = shiftDeadline(brainDeathDeadlineGameTime, extensionTicks);
            if (lifeState == BodyLifeState.VENTRICULAR_FIBRILLATION) {
                ventricularFibrillationEndGameTime = shiftDeadline(
                        ventricularFibrillationEndGameTime,
                        extensionTicks
                );
            }
        }
        return true;
    }

    private void recalculateBloodDrugConcentration() {
        float concentration = 0.0F;
        for (DrugDose dose : activeDrugDoses) {
            concentration += dose.type().concentration();
        }
        bloodDrugConcentration = Math.max(0.0F, concentration);
    }

    private void resetToDefaults() {
        revision = 0L;
        seriousTrauma.configure(false);
        packingInstability.clear();
        packingDropNotice = false;
        seriousTrauma.clear();
        lifeState = BodyLifeState.ACTIVE;
        collapseReason = CollapseReason.NONE;
        basePain = 0.0F;
        infection = 0.0F;
        nextInfectionSettlementGameTime = -1L;
        nextCeftriaxoneInfectionReductionGameTime = -1L;
        firstAidSkill = false;
        surgerySkill = false;
        forensicSkill = false;
        activeDrugDoses.clear();
        bloodDrugConcentration = 0.0F;
        heartRateLevel = 0;
        nextHeartRateRecoveryGameTime = -1L;
        heartRateRecoveryPausedAtGameTime = -1L;
        baseRespiratoryDistress = 0.0F;
        lastRespiratoryDistressProgressionGameTime = -1L;
        organophosphatePoisoningStage = 0;
        organophosphateNextProgressionGameTime = -1L;
        organophosphatePendingReductionTicks = 0L;
        adrenalineLevel = 0;
        bloodOxygen = MAX_BLOOD_OXYGEN;
        bloodOxygenDeadlineGameTime = -1L;
        brainDeathDeadlineGameTime = -1L;
        lastEpinephrineCountdownGameTime = -1L;
        epinephrineCountdownRemainder = 0;
        cardiacArrestEventId = null;
        accumulatedCprSeconds = 0;
        ventricularFibrillationEndGameTime = -1L;
        defibrillationAttemptMask = 0;
        awakeningEndGameTime = -1L;
        awakeningRetryGameTime = -1L;
        awakeningRecoveryEndGameTime = -1L;
        resuscitationContributors.clear();
        clearInfusion();
        clearDownedPoseSnapshot();
        wounds.clear();
        woundHistory.clear();
        downingHitRecord = null;
        voluntaryDeath = false;
        administrativeDeath = false;
        damageWindows.clear();
        lastWoundProgressionGameTime = -1L;
        stressEndGameTime = -1L;
        lastTraumaticDamageGameTime = -1L;
        traumaticShockProtectionEndGameTime = -1L;
        traumaticShockProtectionPausedAtGameTime = -1L;
        nextPainRecoveryGameTime = -1L;
        progressionPausedAtGameTime = -1L;
        movementBleedingEndGameTime = -1L;
        movementBleedingActive = false;
        shockWarningEndGameTime = -1L;
        lastFinalDamage = 0.0F;
        lastDamageType = "none";
        lastDamageKind = DamageKind.UNKNOWN;
        lastDamageReason = "none";
        lastProjectileEntityId = "none";
        lastAmmoId = "none";
        lastWeaponId = "none";
        lastWeaponDisplayNameJson = "";
        lastAttackerDistance = DowningHitRecord.UNKNOWN_DISTANCE;
        lastDamageGameTime = -1L;
    }

    private void clearDownedPoseSnapshot() {
        downedGameTime = -1L;
        downedBodyYaw = 0.0F;
        downedPosture = DownedPosture.UNSAFE;
        downedFallDirection = DownedFallDirection.FADE_ONLY;
    }

    @Override
    public CompoundTag serializeNBT(net.minecraft.core.HolderLookup.Provider registries) {
        return serializeNBT();
    }

    @Override
    public void deserializeNBT(net.minecraft.core.HolderLookup.Provider registries, CompoundTag tag) {
        deserializeNBT(tag);
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.put("SeriousTrauma", seriousTrauma.save());
        tag.put("PackingInstability", packingInstability.save());
        tag.putInt(TAG_DATA_VERSION, CURRENT_DATA_VERSION);
        tag.putLong(TAG_REVISION, revision);
        tag.putString(TAG_LIFE_STATE, lifeState.serializedName());
        tag.putString(TAG_COLLAPSE_REASON, collapseReason.serializedName());
        tag.putFloat(TAG_BASE_PAIN, basePain);
        tag.putFloat(TAG_INFECTION, infection);
        tag.putLong(TAG_NEXT_INFECTION_SETTLEMENT_GAME_TIME, nextInfectionSettlementGameTime);
        tag.putLong(
                TAG_NEXT_CEFTRIAXONE_INFECTION_REDUCTION_GAME_TIME,
                nextCeftriaxoneInfectionReductionGameTime
        );
        tag.putBoolean(TAG_FIRST_AID_SKILL, firstAidSkill);
        tag.putBoolean(TAG_SURGERY_SKILL, surgerySkill);
        tag.putBoolean(TAG_FORENSIC_SKILL, forensicSkill);
        tag.putFloat(TAG_BLOOD_DRUG_CONCENTRATION, bloodDrugConcentration);
        ListTag drugDoseList = new ListTag();
        for (DrugDose dose : activeDrugDoses) {
            drugDoseList.add(dose.save());
        }
        tag.put(TAG_ACTIVE_DRUG_DOSES, drugDoseList);
        tag.putInt(TAG_HEART_RATE_LEVEL, heartRateLevel);
        tag.putLong(TAG_NEXT_HEART_RATE_RECOVERY_GAME_TIME, nextHeartRateRecoveryGameTime);
        tag.putLong(TAG_HEART_RATE_RECOVERY_PAUSED_AT_GAME_TIME, heartRateRecoveryPausedAtGameTime);
        tag.putFloat(TAG_BASE_RESPIRATORY_DISTRESS, baseRespiratoryDistress);
        tag.putLong(
                TAG_LAST_RESPIRATORY_DISTRESS_PROGRESSION_GAME_TIME,
                lastRespiratoryDistressProgressionGameTime
        );
        tag.putInt(TAG_ORGANOPHOSPHATE_POISONING_STAGE, organophosphatePoisoningStage);
        tag.putLong(
                TAG_ORGANOPHOSPHATE_NEXT_PROGRESSION_GAME_TIME,
                organophosphateNextProgressionGameTime
        );
        tag.putLong(
                TAG_ORGANOPHOSPHATE_PENDING_REDUCTION_TICKS,
                organophosphatePendingReductionTicks
        );
        tag.putInt(TAG_ADRENALINE_LEVEL, adrenalineLevel);
        tag.putFloat(TAG_BLOOD_OXYGEN, bloodOxygen);
        tag.putLong(TAG_BLOOD_OXYGEN_DEADLINE, bloodOxygenDeadlineGameTime);
        tag.putLong(TAG_BRAIN_DEATH_DEADLINE, brainDeathDeadlineGameTime);
        if (cardiacArrestEventId != null) {
            tag.putUUID(TAG_CARDIAC_ARREST_EVENT_ID, cardiacArrestEventId);
        }
        tag.putInt(TAG_ACCUMULATED_CPR_SECONDS, accumulatedCprSeconds);
        tag.putLong(TAG_VENTRICULAR_FIBRILLATION_END_GAME_TIME, ventricularFibrillationEndGameTime);
        tag.putInt(TAG_DEFIBRILLATION_ATTEMPT_MASK, defibrillationAttemptMask);
        tag.putLong(TAG_AWAKENING_END_GAME_TIME, awakeningEndGameTime);
        tag.putLong(TAG_AWAKENING_RETRY_GAME_TIME, awakeningRetryGameTime);
        tag.putLong(TAG_AWAKENING_RECOVERY_END_GAME_TIME, awakeningRecoveryEndGameTime);
        ListTag contributorList = new ListTag();
        for (Map.Entry<UUID, String> contributor : resuscitationContributors.entrySet()) {
            CompoundTag contributorTag = new CompoundTag();
            contributorTag.putUUID(TAG_CONTRIBUTOR_PLAYER_ID, contributor.getKey());
            contributorTag.putString(TAG_CONTRIBUTOR_PLAYER_NAME, contributor.getValue());
            contributorList.add(contributorTag);
        }
        tag.put(TAG_RESUSCITATION_CONTRIBUTORS, contributorList);
        tag.putString(TAG_INFUSION_TYPE, infusionType.serializedName());
        tag.putLong(TAG_INFUSION_END_GAME_TIME, infusionEndGameTime);
        tag.putLong(TAG_NEXT_INFUSION_PULSE_GAME_TIME, nextInfusionPulseGameTime);
        if (downedGameTime >= 0L && lifeState != BodyLifeState.ACTIVE) {
            tag.putLong(TAG_DOWNED_GAME_TIME, downedGameTime);
            tag.putFloat(TAG_DOWNED_BODY_YAW, downedBodyYaw);
            tag.putString(TAG_DOWNED_POSTURE, downedPosture.serializedName());
            tag.putString(TAG_DOWNED_FALL_DIRECTION, downedFallDirection.serializedName());
        }

        ListTag woundList = new ListTag();
        for (WoundInstance wound : wounds) {
            woundList.add(wound.serializeNBT());
        }
        tag.put(TAG_WOUNDS, woundList);

        ListTag woundHistoryList = new ListTag();
        for (WoundHistoryEntry historyEntry : woundHistory) {
            woundHistoryList.add(historyEntry.serializeNBT());
        }
        tag.put(TAG_WOUND_HISTORY, woundHistoryList);
        if (downingHitRecord != null) {
            tag.put(TAG_DOWNING_HIT, downingHitRecord.serializeNBT());
        }
        tag.putBoolean(TAG_VOLUNTARY_DEATH, voluntaryDeath);
        tag.putBoolean(TAG_ADMINISTRATIVE_DEATH, administrativeDeath);

        ListTag damageWindowList = new ListTag();
        for (DamageWindow damageWindow : damageWindows.values()) {
            damageWindowList.add(damageWindow.serializeNBT());
        }
        tag.put(TAG_DAMAGE_WINDOWS, damageWindowList);
        tag.putLong(TAG_LAST_WOUND_PROGRESSION_GAME_TIME, lastWoundProgressionGameTime);
        tag.putLong(TAG_STRESS_END_GAME_TIME, stressEndGameTime);
        tag.putLong(TAG_LAST_TRAUMATIC_DAMAGE_GAME_TIME, lastTraumaticDamageGameTime);
        tag.putLong(TAG_TRAUMATIC_SHOCK_PROTECTION_END_GAME_TIME, traumaticShockProtectionEndGameTime);
        tag.putLong(TAG_TRAUMATIC_SHOCK_PROTECTION_PAUSED_AT_GAME_TIME, traumaticShockProtectionPausedAtGameTime);
        tag.putLong(TAG_NEXT_PAIN_RECOVERY_GAME_TIME, nextPainRecoveryGameTime);
        tag.putLong(TAG_PROGRESSION_PAUSED_AT_GAME_TIME, progressionPausedAtGameTime);
        tag.putLong(TAG_MOVEMENT_BLEEDING_END_GAME_TIME, movementBleedingEndGameTime);
        tag.putBoolean(TAG_MOVEMENT_BLEEDING_ACTIVE, movementBleedingActive);
        tag.putLong(TAG_SHOCK_WARNING_END_GAME_TIME, shockWarningEndGameTime);

        tag.putFloat(TAG_LAST_FINAL_DAMAGE, lastFinalDamage);
        tag.putString(TAG_LAST_DAMAGE_TYPE, lastDamageType);
        tag.putString(TAG_LAST_DAMAGE_KIND, lastDamageKind.serializedName());
        tag.putString(TAG_LAST_DAMAGE_REASON, lastDamageReason);
        tag.putString(TAG_LAST_PROJECTILE_ENTITY_ID, lastProjectileEntityId);
        tag.putString(TAG_LAST_AMMO_ID, lastAmmoId);
        tag.putString(TAG_LAST_WEAPON_ID, lastWeaponId);
        if (!lastWeaponDisplayNameJson.isEmpty()) tag.putString("LastWeaponDisplayNameJson", lastWeaponDisplayNameJson);
        tag.putDouble(TAG_LAST_ATTACKER_DISTANCE, lastAttackerDistance);
        tag.putLong(TAG_LAST_DAMAGE_GAME_TIME, lastDamageGameTime);
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        resetToDefaults();
        seriousTrauma.load(tag.getCompound("SeriousTrauma"));
        packingInstability.load(tag.getCompound("PackingInstability"));
        int storedVersion = tag.contains(TAG_DATA_VERSION, Tag.TAG_INT) ? tag.getInt(TAG_DATA_VERSION) : 0;
        if (storedVersion > CURRENT_DATA_VERSION) {
            SuperficialTrauma.LOGGER.warn(
                    "Loading BodyState data version {} with older supported version {}; using known fields only",
                    storedVersion,
                    CURRENT_DATA_VERSION
            );
        }

        revision = Math.max(0L, tag.getLong(TAG_REVISION));
        lifeState = BodyLifeState.fromSerializedName(tag.getString(TAG_LIFE_STATE));
        collapseReason = tag.contains(TAG_COLLAPSE_REASON, Tag.TAG_STRING)
                ? CollapseReason.fromSerializedName(tag.getString(TAG_COLLAPSE_REASON))
                : CollapseReason.NONE;
        if (storedVersion < 15 && collapseReason == CollapseReason.LETHAL_DAMAGE) {
            collapseReason = CollapseReason.HEMORRHAGIC_SHOCK;
        }
        basePain = tag.contains(TAG_BASE_PAIN, Tag.TAG_ANY_NUMERIC)
                ? clamp(tag.getFloat(TAG_BASE_PAIN), 0.0F, 30.0F)
                : clamp(tag.getFloat(LEGACY_TAG_PAIN), 0.0F, 30.0F);
        infection = clamp(tag.getFloat(TAG_INFECTION), 0.0F, 20.0F);
        nextInfectionSettlementGameTime = tag.contains(TAG_NEXT_INFECTION_SETTLEMENT_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_NEXT_INFECTION_SETTLEMENT_GAME_TIME)
                : -1L;
        nextCeftriaxoneInfectionReductionGameTime = tag.contains(
                TAG_NEXT_CEFTRIAXONE_INFECTION_REDUCTION_GAME_TIME,
                Tag.TAG_ANY_NUMERIC
        ) ? tag.getLong(TAG_NEXT_CEFTRIAXONE_INFECTION_REDUCTION_GAME_TIME) : -1L;
        firstAidSkill = tag.getBoolean(TAG_FIRST_AID_SKILL);
        surgerySkill = tag.getBoolean(TAG_SURGERY_SKILL);
        forensicSkill = tag.getBoolean(TAG_FORENSIC_SKILL);
        activeDrugDoses.clear();
        ListTag drugDoseList = tag.getList(TAG_ACTIVE_DRUG_DOSES, Tag.TAG_COMPOUND);
        for (int index = 0; index < drugDoseList.size() && activeDrugDoses.size() < MAX_ACTIVE_DRUG_DOSES; index++) {
            activeDrugDoses.add(DrugDose.load(drugDoseList.getCompound(index)));
        }
        recalculateBloodDrugConcentration();
        if (storedVersion >= 23) {
            heartRateLevel = clamp(
                    tag.getInt(TAG_HEART_RATE_LEVEL),
                    MIN_HEART_RATE_LEVEL,
                    MAX_HEART_RATE_LEVEL
            );
            nextHeartRateRecoveryGameTime = tag.contains(
                    TAG_NEXT_HEART_RATE_RECOVERY_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_NEXT_HEART_RATE_RECOVERY_GAME_TIME) : -1L;
            heartRateRecoveryPausedAtGameTime = tag.contains(
                    TAG_HEART_RATE_RECOVERY_PAUSED_AT_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_HEART_RATE_RECOVERY_PAUSED_AT_GAME_TIME) : -1L;
        }
        if (storedVersion >= 26) {
            baseRespiratoryDistress = tag.contains(TAG_BASE_RESPIRATORY_DISTRESS, Tag.TAG_ANY_NUMERIC)
                    ? clamp(
                            tag.getFloat(TAG_BASE_RESPIRATORY_DISTRESS),
                            MIN_BASE_RESPIRATORY_DISTRESS,
                            MAX_RESPIRATORY_DISTRESS
                    )
                    : 0.0F;
            lastRespiratoryDistressProgressionGameTime = tag.contains(
                    TAG_LAST_RESPIRATORY_DISTRESS_PROGRESSION_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_LAST_RESPIRATORY_DISTRESS_PROGRESSION_GAME_TIME) : -1L;
        }
        if (storedVersion >= 27) {
            organophosphatePoisoningStage = clamp(
                    tag.getInt(TAG_ORGANOPHOSPHATE_POISONING_STAGE),
                    0,
                    MAX_ORGANOPHOSPHATE_POISONING_STAGE
            );
            organophosphateNextProgressionGameTime = tag.contains(
                    TAG_ORGANOPHOSPHATE_NEXT_PROGRESSION_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_ORGANOPHOSPHATE_NEXT_PROGRESSION_GAME_TIME) : -1L;
            organophosphatePendingReductionTicks = tag.contains(
                    TAG_ORGANOPHOSPHATE_PENDING_REDUCTION_TICKS,
                    Tag.TAG_ANY_NUMERIC
            ) ? Math.max(0L, tag.getLong(TAG_ORGANOPHOSPHATE_PENDING_REDUCTION_TICKS)) : 0L;
            if (organophosphatePoisoningStage <= 0
                    || organophosphatePoisoningStage >= MAX_ORGANOPHOSPHATE_POISONING_STAGE) {
                organophosphateNextProgressionGameTime = -1L;
                organophosphatePendingReductionTicks = 0L;
            }
        }
        adrenalineLevel = Math.max(0, tag.getInt(TAG_ADRENALINE_LEVEL));
        bloodOxygen = tag.contains(TAG_BLOOD_OXYGEN, Tag.TAG_ANY_NUMERIC)
                ? clamp(tag.getFloat(TAG_BLOOD_OXYGEN), 0.0F, MAX_BLOOD_OXYGEN)
                : MAX_BLOOD_OXYGEN;
        bloodOxygenDeadlineGameTime = tag.contains(TAG_BLOOD_OXYGEN_DEADLINE, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_BLOOD_OXYGEN_DEADLINE)
                : -1L;
        brainDeathDeadlineGameTime = tag.contains(TAG_BRAIN_DEATH_DEADLINE, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_BRAIN_DEATH_DEADLINE)
                : -1L;
        cardiacArrestEventId = tag.hasUUID(TAG_CARDIAC_ARREST_EVENT_ID)
                ? tag.getUUID(TAG_CARDIAC_ARREST_EVENT_ID)
                : null;
        accumulatedCprSeconds = Math.max(0, tag.getInt(TAG_ACCUMULATED_CPR_SECONDS));
        ventricularFibrillationEndGameTime = tag.contains(
                TAG_VENTRICULAR_FIBRILLATION_END_GAME_TIME,
                Tag.TAG_ANY_NUMERIC
        ) ? tag.getLong(TAG_VENTRICULAR_FIBRILLATION_END_GAME_TIME) : -1L;
        defibrillationAttemptMask = Math.max(0, tag.getInt(TAG_DEFIBRILLATION_ATTEMPT_MASK)) & 0xF;
        if (lifeState != BodyLifeState.VENTRICULAR_FIBRILLATION) {
            ventricularFibrillationEndGameTime = -1L;
        }
        awakeningEndGameTime = tag.contains(TAG_AWAKENING_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_AWAKENING_END_GAME_TIME)
                : -1L;
        awakeningRetryGameTime = tag.contains(TAG_AWAKENING_RETRY_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_AWAKENING_RETRY_GAME_TIME)
                : -1L;
        awakeningRecoveryEndGameTime = tag.contains(TAG_AWAKENING_RECOVERY_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_AWAKENING_RECOVERY_END_GAME_TIME)
                : -1L;
        ListTag contributorList = tag.getList(TAG_RESUSCITATION_CONTRIBUTORS, Tag.TAG_COMPOUND);
        for (int i = 0; i < contributorList.size(); i++) {
            CompoundTag contributorTag = contributorList.getCompound(i);
            if (!contributorTag.hasUUID(TAG_CONTRIBUTOR_PLAYER_ID)
                    || !contributorTag.contains(TAG_CONTRIBUTOR_PLAYER_NAME, Tag.TAG_STRING)) {
                continue;
            }
            String playerName = contributorTag.getString(TAG_CONTRIBUTOR_PLAYER_NAME).strip();
            if (!playerName.isEmpty()) {
                resuscitationContributors.putIfAbsent(
                        contributorTag.getUUID(TAG_CONTRIBUTOR_PLAYER_ID),
                        playerName
                );
            }
        }
        infusionType = tag.contains(TAG_INFUSION_TYPE, Tag.TAG_STRING)
                ? InfusionType.fromSerializedName(tag.getString(TAG_INFUSION_TYPE))
                : InfusionType.NONE;
        infusionEndGameTime = tag.contains(TAG_INFUSION_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_INFUSION_END_GAME_TIME)
                : -1L;
        nextInfusionPulseGameTime = tag.contains(TAG_NEXT_INFUSION_PULSE_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_NEXT_INFUSION_PULSE_GAME_TIME)
                : -1L;
        if (infusionType == InfusionType.NONE) {
            clearInfusion();
        }
        if (lifeState != BodyLifeState.ACTIVE && tag.contains(TAG_DOWNED_GAME_TIME, Tag.TAG_ANY_NUMERIC)) {
            DownedPoseSnapshot snapshot = new DownedPoseSnapshot(
                    Math.max(0L, tag.getLong(TAG_DOWNED_GAME_TIME)),
                    tag.getFloat(TAG_DOWNED_BODY_YAW),
                    DownedPosture.fromSerializedName(tag.getString(TAG_DOWNED_POSTURE)),
                    DownedFallDirection.fromSerializedName(tag.getString(TAG_DOWNED_FALL_DIRECTION))
            );
            downedGameTime = snapshot.downedGameTime();
            downedBodyYaw = snapshot.bodyYaw();
            downedPosture = snapshot.posture();
            downedFallDirection = snapshot.fallDirection();
        }

        ListTag woundList = tag.getList(TAG_WOUNDS, Tag.TAG_COMPOUND);
        int migratedLegacyHeartRateLevel = 0;
        for (int i = 0; i < woundList.size() && wounds.size() < MAX_WOUNDS; i++) {
            WoundInstance wound = WoundInstance.deserializeNBT(woundList.getCompound(i));
            migratedLegacyHeartRateLevel = Math.max(
                    migratedLegacyHeartRateLevel,
                    wound.removeLegacyDisorientationTags()
            );
            if (storedVersion < 23) {
                migratedLegacyHeartRateLevel = Math.max(
                        migratedLegacyHeartRateLevel,
                        WoundInstance.heartRateImpactFor(wound.type(), wound.severity())
                );
            }
            wounds.add(wound);
        }
        if (storedVersion < 23) {
            heartRateLevel = clamp(
                    migratedLegacyHeartRateLevel,
                    MIN_HEART_RATE_LEVEL,
                    MAX_HEART_RATE_LEVEL
            );
            nextHeartRateRecoveryGameTime = -1L;
            heartRateRecoveryPausedAtGameTime = -1L;
        }

        ListTag woundHistoryList = tag.getList(TAG_WOUND_HISTORY, Tag.TAG_COMPOUND);
        for (int i = 0; i < woundHistoryList.size(); i++) {
            try {
                WoundHistoryEntry historyEntry = WoundHistoryEntry.deserializeNBT(woundHistoryList.getCompound(i));
                int existingIndex = -1;
                for (int historyIndex = 0; historyIndex < woundHistory.size(); historyIndex++) {
                    if (woundHistory.get(historyIndex).woundId().equals(historyEntry.woundId())) {
                        existingIndex = historyIndex;
                        break;
                    }
                }
                if (existingIndex >= 0) {
                    woundHistory.remove(existingIndex);
                }
                woundHistory.add(historyEntry);
            } catch (IllegalArgumentException exception) {
                SuperficialTrauma.LOGGER.warn("Skipping invalid wound history entry at index {}", i, exception);
            }
        }
        woundHistory.sort(Comparator
                .comparingLong(WoundHistoryEntry::lastTraumaGameTime)
                .thenComparingLong(WoundHistoryEntry::createdGameTime)
                .thenComparing(history -> history.woundId().toString()));
        while (woundHistory.size() > MAX_WOUND_HISTORY) {
            woundHistory.remove(0);
        }
        if (woundHistory.isEmpty()) {
            for (WoundInstance wound : wounds) {
                upsertWoundHistory(wound, wound.createdGameTime(), false);
            }
        }
        if (tag.contains(TAG_DOWNING_HIT, Tag.TAG_COMPOUND)) {
            downingHitRecord = DowningHitRecord.deserializeNBT(tag.getCompound(TAG_DOWNING_HIT));
        }
        voluntaryDeath = tag.getBoolean(TAG_VOLUNTARY_DEATH);
        administrativeDeath = tag.getBoolean(TAG_ADMINISTRATIVE_DEATH);
        if (administrativeDeath) {
            voluntaryDeath = false;
            downingHitRecord = null;
        }

        ListTag damageWindowList = tag.getList(TAG_DAMAGE_WINDOWS, Tag.TAG_COMPOUND);
        for (int i = 0; i < damageWindowList.size(); i++) {
            DamageWindow damageWindow = DamageWindow.deserializeNBT(damageWindowList.getCompound(i));
            damageWindows.put(damageWindow.type(), damageWindow);
        }
        lastWoundProgressionGameTime = tag.contains(TAG_LAST_WOUND_PROGRESSION_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_LAST_WOUND_PROGRESSION_GAME_TIME)
                : -1L;
        stressEndGameTime = tag.contains(TAG_STRESS_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_STRESS_END_GAME_TIME)
                : -1L;
        if (storedVersion >= 31) {
            lastTraumaticDamageGameTime = tag.contains(
                    TAG_LAST_TRAUMATIC_DAMAGE_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_LAST_TRAUMATIC_DAMAGE_GAME_TIME) : -1L;
            traumaticShockProtectionEndGameTime = tag.contains(
                    TAG_TRAUMATIC_SHOCK_PROTECTION_END_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_TRAUMATIC_SHOCK_PROTECTION_END_GAME_TIME) : -1L;
            traumaticShockProtectionPausedAtGameTime = tag.contains(
                    TAG_TRAUMATIC_SHOCK_PROTECTION_PAUSED_AT_GAME_TIME,
                    Tag.TAG_ANY_NUMERIC
            ) ? tag.getLong(TAG_TRAUMATIC_SHOCK_PROTECTION_PAUSED_AT_GAME_TIME) : -1L;
        } else if (stressEndGameTime >= 0L) {
            lastTraumaticDamageGameTime = Math.max(0L, stressEndGameTime - STRESS_DURATION_TICKS);
            traumaticShockProtectionEndGameTime = Math.max(
                    stressEndGameTime,
                    saturatingAdd(
                            lastTraumaticDamageGameTime,
                            currentTraumaticShockProtectionDurationTicks()
                    )
            );
            if (activeOpioidEquivalentLayerCount() >= OPIOID_SHOCK_PROTECTION_PAUSE_LAYERS) {
                traumaticShockProtectionPausedAtGameTime = Math.max(
                        lastTraumaticDamageGameTime,
                        lastWoundProgressionGameTime
                );
            }
        }
        if (traumaticShockProtectionEndGameTime < 0L
                || lastTraumaticDamageGameTime < 0L
                || activeOpioidEquivalentLayerCount() < OPIOID_SHOCK_PROTECTION_PAUSE_LAYERS) {
            traumaticShockProtectionPausedAtGameTime = -1L;
        }
        nextPainRecoveryGameTime = tag.contains(TAG_NEXT_PAIN_RECOVERY_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_NEXT_PAIN_RECOVERY_GAME_TIME)
                : -1L;
        progressionPausedAtGameTime = tag.contains(TAG_PROGRESSION_PAUSED_AT_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_PROGRESSION_PAUSED_AT_GAME_TIME)
                : -1L;
        movementBleedingEndGameTime = tag.contains(TAG_MOVEMENT_BLEEDING_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_MOVEMENT_BLEEDING_END_GAME_TIME)
                : -1L;
        movementBleedingActive = tag.getBoolean(TAG_MOVEMENT_BLEEDING_ACTIVE);
        shockWarningEndGameTime = tag.contains(TAG_SHOCK_WARNING_END_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_SHOCK_WARNING_END_GAME_TIME)
                : -1L;

        lastFinalDamage = Math.max(0.0F, tag.getFloat(TAG_LAST_FINAL_DAMAGE));
        lastDamageType = tag.contains(TAG_LAST_DAMAGE_TYPE, Tag.TAG_STRING)
                ? tag.getString(TAG_LAST_DAMAGE_TYPE)
                : "none";
        lastDamageKind = tag.contains(TAG_LAST_DAMAGE_KIND, Tag.TAG_STRING)
                ? DamageKind.fromSerializedName(tag.getString(TAG_LAST_DAMAGE_KIND))
                : DamageKind.UNKNOWN;
        lastDamageReason = getStringOrDefault(tag, TAG_LAST_DAMAGE_REASON, "none");
        lastProjectileEntityId = getStringOrDefault(tag, TAG_LAST_PROJECTILE_ENTITY_ID, "none");
        lastAmmoId = getStringOrDefault(tag, TAG_LAST_AMMO_ID, "none");
        lastWeaponId = getStringOrDefault(tag, TAG_LAST_WEAPON_ID, "none");
        lastWeaponDisplayNameJson = com.swampd.superficialtrauma.common.forensics.WeaponNameSnapshot.normalize(
                tag.getString("LastWeaponDisplayNameJson"));
        lastAttackerDistance = tag.contains(TAG_LAST_ATTACKER_DISTANCE, Tag.TAG_ANY_NUMERIC)
                ? DowningHitRecord.normalizeDistance(tag.getDouble(TAG_LAST_ATTACKER_DISTANCE))
                : DowningHitRecord.UNKNOWN_DISTANCE;
        lastDamageGameTime = tag.contains(TAG_LAST_DAMAGE_GAME_TIME, Tag.TAG_ANY_NUMERIC)
                ? tag.getLong(TAG_LAST_DAMAGE_GAME_TIME)
                : -1L;
    }

    private static String getStringOrDefault(CompoundTag tag, String key, String defaultValue) {
        return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : defaultValue;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double clampRoll(double value) {
        if (!Double.isFinite(value)) {
            return 1.0D;
        }
        return Math.max(0.0D, Math.min(Math.nextDown(1.0D), value));
    }

    private record ShockProgression(
            boolean warningStarted,
            boolean warningCancelled,
            boolean becameIncapacitated
    ) {
        private static final ShockProgression UNCHANGED = new ShockProgression(false, false, false);

        private static ShockProgression unchanged() {
            return UNCHANGED;
        }

        private static ShockProgression started() {
            return new ShockProgression(true, false, false);
        }

        private static ShockProgression cancelled() {
            return new ShockProgression(false, true, false);
        }

        private static ShockProgression incapacitated() {
            return new ShockProgression(false, false, true);
        }

        private boolean changed() {
            return warningStarted || warningCancelled || becameIncapacitated;
        }
    }

    private record OrganophosphateProgression(boolean changed, boolean becameIncapacitated) {
        private static final OrganophosphateProgression UNCHANGED =
                new OrganophosphateProgression(false, false);

        private static OrganophosphateProgression unchanged() {
            return UNCHANGED;
        }
    }

    private record DownedProgression(
            boolean bloodOxygenChanged,
            boolean becameCardiacArrest,
            boolean becameBrainDead
    ) {
        private boolean changed() {
            return bloodOxygenChanged || becameCardiacArrest || becameBrainDead;
        }
    }
}
