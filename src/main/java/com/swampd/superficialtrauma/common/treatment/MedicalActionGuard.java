package com.swampd.superficialtrauma.common.treatment;

import com.swampd.superficialtrauma.common.medication.MedicationService;

import java.util.UUID;

/** An operator has one pair of hands, independent of which other operators share their patient. */
public final class MedicalActionGuard {
    private MedicalActionGuard() {}

    public static boolean isRescuing(UUID actorId) {
        return AirwayService.isVentilating(actorId) || CprService.isCompressing(actorId)
                || DefibrillationService.isCharging(actorId);
    }

    public static boolean isBusy(UUID actorId) {
        return isRescuing(actorId) || TreatmentService.isActorTreating(actorId)
                || MedicationService.isActorAdministering(actorId);
    }
}
