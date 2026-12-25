package com.swampd.superficialtrauma.common.treatment;

import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.medication.MedicationCancelReason;
import com.swampd.superficialtrauma.common.medication.MedicationService;
import com.swampd.superficialtrauma.network.ModNetworking;
import com.swampd.superficialtrauma.network.packet.TreatmentAccessS2CPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class InspectionService {
    private static final double MAX_OPEN_DISTANCE_SQUARED = 4.5D * 4.5D;
    private static final double MAX_CONTINUE_DISTANCE_SQUARED = 6.0D * 6.0D;
    private static final long PERIODIC_SYNC_TICKS = 10L;
    private static final Map<UUID, InspectionSession> SESSIONS_BY_INSPECTOR = new HashMap<>();

    private InspectionService() {
    }

    public static boolean open(ServerPlayer inspector, int targetEntityId) {
        stopOperator(inspector);
        if (!(inspector.serverLevel().getEntity(targetEntityId) instanceof ServerPlayer patient)
                || !canInspect(inspector, patient, MAX_OPEN_DISTANCE_SQUARED, true)) {
            return false;
        }

        InspectionSession session = new InspectionSession(patient.getUUID(), patient.position());
        SESSIONS_BY_INSPECTOR.put(inspector.getUUID(), session);
        sendSnapshot(inspector, patient, session, true);
        ModNetworking.sendMedicalInspectionNotice(patient, inspector, null);
        return true;
    }

    public static void close(ServerPlayer inspector, int targetEntityId) {
        InspectionSession session = SESSIONS_BY_INSPECTOR.get(inspector.getUUID());
        if (session != null && session.patientEntityId == targetEntityId) {
            SESSIONS_BY_INSPECTOR.remove(inspector.getUUID());
            stopOperator(inspector);
        }
    }

    private static void stopOperator(ServerPlayer inspector) {
        TreatmentService.cancelActor(inspector.getUUID(), TreatmentCancelReason.ACTION);
        MedicationService.cancelActorOnly(inspector, MedicationCancelReason.ACTION);
        AirwayService.cancelOperator(inspector);
        CprService.cancelOperator(inspector);
        DefibrillationService.cancelOperator(inspector);
    }

    public static void tick(ServerPlayer inspector) {
        InspectionSession session = SESSIONS_BY_INSPECTOR.get(inspector.getUUID());
        if (session == null) {
            return;
        }

        ServerPlayer patient = playerById(inspector, session.patientId);
        if (patient == null
                || patient.position().distanceToSqr(session.patientStartPosition)
                > TreatmentMovementRules.MOVEMENT_TOLERANCE_SQUARED
                || !canInspect(inspector, patient, MAX_CONTINUE_DISTANCE_SQUARED, false)) {
            close(inspector, session.patientEntityId);
            ModNetworking.closeInspection(inspector, session.patientEntityId);
            return;
        }

        long gameTime = inspector.serverLevel().getGameTime();
        long revision = BodyStateCapability.get(patient).map(bodyState -> bodyState.revision()).orElse(-1L);
        if (revision != session.lastRevision || gameTime - session.lastSyncGameTime >= PERIODIC_SYNC_TICKS) {
            sendSnapshot(inspector, patient, session, false);
        }
        if (gameTime % PERIODIC_SYNC_TICKS == 0L) {
            ModNetworking.sendMedicalInspectionNotice(patient, inspector, null);
        }
    }

    public static void sendAccess(ServerPlayer viewer, ServerPlayer patient) {
        UUID viewerId = viewer.getUUID();
        UUID patientId = patient.getUUID();
        var selection = TreatmentService.selection(viewerId);
        UUID selected = selection != null && selection.patientId().equals(patientId) ? selection.woundId() : null;
        UUID airway = AirwayService.operatorFor(patientId);
        UUID cpr = CprService.operatorFor(patientId);
        ModNetworking.sendTreatmentAccess(viewer, new TreatmentAccessS2CPacket(patient.getId(), selected,
                TreatmentService.otherOwners(patientId, viewerId),
                airway != null && !airway.equals(viewerId), cpr != null && !cpr.equals(viewerId)));
    }

    public static void syncAccess(ServerPlayer patient) {
        syncViewers(patient, false);
    }

    public static void syncPatient(ServerPlayer patient) {
        syncViewers(patient, true);
    }

    private static void syncViewers(ServerPlayer patient, boolean includeBody) {
        sendAccess(patient, patient);
        for (Map.Entry<UUID, InspectionSession> entry : SESSIONS_BY_INSPECTOR.entrySet()) {
            InspectionSession session = entry.getValue();
            if (!session.patientId.equals(patient.getUUID())) {
                continue;
            }
            ServerPlayer inspector = patient.getServer() == null
                    ? null
                    : patient.getServer().getPlayerList().getPlayer(entry.getKey());
            if (inspector != null && canInspect(inspector, patient, MAX_CONTINUE_DISTANCE_SQUARED, false)) {
                if (includeBody) sendSnapshot(inspector, patient, session, false);
                sendAccess(inspector, patient);
            }
        }
    }

    public static boolean isInspecting(ServerPlayer inspector, int patientEntityId) {
        InspectionSession session = SESSIONS_BY_INSPECTOR.get(inspector.getUUID());
        if (session == null || session.patientEntityId != patientEntityId) {
            return false;
        }
        ServerPlayer patient = playerById(inspector, session.patientId);
        if (patient == null
                || patient.getId() != patientEntityId
                || patient.position().distanceToSqr(session.patientStartPosition)
                > TreatmentMovementRules.MOVEMENT_TOLERANCE_SQUARED
                || !canInspect(inspector, patient, MAX_CONTINUE_DISTANCE_SQUARED, false)) {
            close(inspector, session.patientEntityId);
            ModNetworking.closeInspection(inspector, session.patientEntityId);
            return false;
        }
        return true;
    }

    public static void forgetPlayer(ServerPlayer player) {
        SESSIONS_BY_INSPECTOR.remove(player.getUUID());
        Iterator<Map.Entry<UUID, InspectionSession>> iterator = SESSIONS_BY_INSPECTOR.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, InspectionSession> entry = iterator.next();
            if (!entry.getValue().patientId.equals(player.getUUID())) {
                continue;
            }
            if (player.getServer() != null) {
                ServerPlayer inspector = player.getServer().getPlayerList().getPlayer(entry.getKey());
                if (inspector != null) {
                    ModNetworking.closeInspection(inspector, entry.getValue().patientEntityId);
                }
            }
            iterator.remove();
        }
    }

    public static void clearAll() {
        SESSIONS_BY_INSPECTOR.clear();
    }

    private static boolean canInspect(
            ServerPlayer inspector,
            ServerPlayer patient,
            double maximumDistanceSquared,
            boolean requireLineOfSight
    ) {
        if (inspector == patient
                || !inspector.isAlive()
                || inspector.isRemoved()
                || inspector.isSpectator()
                || !patient.isAlive()
                || patient.isRemoved()
                || inspector.serverLevel() != patient.serverLevel()
                || inspector.distanceToSqr(patient) > maximumDistanceSquared
                || (requireLineOfSight && !inspector.hasLineOfSight(patient))) {
            return false;
        }
        return BodyStateCapability.get(inspector).map(bodyState -> bodyState.canAct()).orElse(false);
    }

    private static ServerPlayer playerById(ServerPlayer reference, UUID playerId) {
        return reference.getServer() == null
                ? null
                : reference.getServer().getPlayerList().getPlayer(playerId);
    }

    private static void sendSnapshot(
            ServerPlayer inspector,
            ServerPlayer patient,
            InspectionSession session,
            boolean openScreen
    ) {
        BodyStateCapability.get(patient).ifPresent(bodyState -> {
            session.patientEntityId = patient.getId();
            session.lastRevision = bodyState.revision();
            session.lastSyncGameTime = inspector.serverLevel().getGameTime();
            ModNetworking.sendInspectionSnapshot(inspector, patient, bodyState, openScreen);
            if (openScreen) sendAccess(inspector, patient);
        });
    }

    private static final class InspectionSession {
        private final UUID patientId;
        private final Vec3 patientStartPosition;
        private int patientEntityId = -1;
        private long lastRevision = -1L;
        private long lastSyncGameTime = Long.MIN_VALUE;

        private InspectionSession(UUID patientId, Vec3 patientStartPosition) {
            this.patientId = patientId;
            this.patientStartPosition = patientStartPosition;
        }
    }
}
