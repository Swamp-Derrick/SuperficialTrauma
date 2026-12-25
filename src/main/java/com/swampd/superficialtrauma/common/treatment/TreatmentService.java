package com.swampd.superficialtrauma.common.treatment;

import com.swampd.superficialtrauma.common.body.BodyState;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.qte.MedicalTimingQte;
import com.swampd.superficialtrauma.common.qte.TimingQteResult;
import com.swampd.superficialtrauma.common.qte.TimingQteService;
import com.swampd.superficialtrauma.common.sound.MedicalActionSound;
import com.swampd.superficialtrauma.common.sound.MedicalActionSoundChannel;
import com.swampd.superficialtrauma.common.sound.MedicalActionSoundService;
import com.swampd.superficialtrauma.common.wound.WoundInstance;
import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class TreatmentService {
    private static final double MAX_TREATMENT_DISTANCE_SQUARED = 4.5D * 4.5D;
    private static final Map<UUID, TreatmentSession> SESSION_BY_ACTOR = new HashMap<>();
    private static final WoundSelections SELECTIONS = new WoundSelections();
    private static final Map<UUID, Long> SURGERY_RETRY_AT = new HashMap<>();

    private TreatmentService() {
    }

    public static boolean hasSelection(UUID actorId) {
        return SELECTIONS.get(actorId) != null;
    }

    public static boolean ownsSelection(UUID actorId, UUID patientId, UUID woundId) {
        return SELECTIONS.owns(actorId, patientId, woundId);
    }

    static WoundSelections.Selection selection(UUID actorId) {
        return SELECTIONS.get(actorId);
    }

    static Map<UUID, String> otherOwners(UUID patientId, UUID viewerId) {
        return SELECTIONS.otherOwners(patientId, viewerId);
    }

    public static boolean select(ServerPlayer actor, int patientEntityId, UUID woundId) {
        UUID actorId = actor.getUUID();
        var previous = SELECTIONS.get(actorId);
        if (woundId == null) {
            if (previous != null && previous.patientEntityId() == patientEntityId) {
                cancelActor(actorId, TreatmentCancelReason.ACTION);
            }
            return true;
        }
        if (!(actor.serverLevel().getEntity(patientEntityId) instanceof ServerPlayer patient)
                || !isEligibleActor(actor) || !isEligiblePatient(actor, patient)) {
            if (previous != null && previous.patientEntityId() == patientEntityId) {
                cancelActor(actorId, TreatmentCancelReason.INVALID_TARGET);
            }
            return false;
        }
        if (previous != null && previous.matches(patient.getUUID(), woundId)
                && previous.patientEntityId() == patientEntityId) {
            if (selectionInterrupted(actor, patient, previous)
                    || BodyStateCapability.get(patient).flatMap(state -> state.wound(woundId)).isEmpty()) {
                cancelActor(actorId, TreatmentCancelReason.WOUND_CHANGED);
                return false;
            }
            InspectionService.sendAccess(actor, patient);
            return true;
        }
        // Release the old procedure (including any QTE) even if another medic wins the next wound.
        if (previous != null) cancelActor(actorId, TreatmentCancelReason.ACTION);
        if (MedicalActionGuard.isBusy(actorId) || actor.isUsingItem() || (actor == patient && actor.isSprinting())
                || BodyStateCapability.get(patient).flatMap(state -> state.wound(woundId)).isEmpty()
                || !SELECTIONS.claim(new WoundSelections.Selection(actorId, actor.getGameProfile().getName(),
                        patient.getUUID(), patientEntityId, woundId, actor.position(), patient.position()))) {
            InspectionService.sendAccess(actor, patient);
            return false;
        }
        InspectionService.syncAccess(patient);
        return true;
    }

    public static boolean start(
            ServerPlayer actor,
            int patientEntityId,
            UUID woundId,
            TreatmentProcedure procedure,
            TreatmentAction action
    ) {
        Entity entity = actor.serverLevel().getEntity(patientEntityId);
        if (!(entity instanceof ServerPlayer patient)
                || !isEligibleActor(actor)
                || !isEligiblePatient(actor, patient)) {
            actor.displayClientMessage(
                    Component.translatable("message.superficialtrauma.treatment.invalid_target"),
                    true
            );
            return false;
        }

        if (MedicalActionGuard.isBusy(actor.getUUID()) || TimingQteService.hasActive(actor)) {
            actor.displayClientMessage(
                    Component.translatable("message.superficialtrauma.treatment.actor_busy"),
                    true
            );
            return false;
        }

        if (!ownsSelection(actor.getUUID(), patient.getUUID(), woundId)) {
            InspectionService.sendAccess(actor, patient);
            actor.displayClientMessage(
                    Component.translatable("message.superficialtrauma.treatment.patient_busy"),
                    true
            );
            return false;
        }

        // A start may arrive between the movement packet and the next player tick.
        var selection = SELECTIONS.get(actor.getUUID());
        if (selection.patientEntityId() != patientEntityId || selectionInterrupted(actor, patient, selection)) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.ACTION);
            return false;
        }
        Optional<BodyState> bodyState = BodyStateCapability.get(patient);
        Optional<WoundInstance> wound = bodyState.flatMap(state -> state.wound(woundId));
        if (wound.isEmpty() || !procedure.isApplicable(wound.get(), action)) {
            actor.displayClientMessage(
                    Component.translatable("message.superficialtrauma.treatment.wound_changed"),
                    true
            );
            return false;
        }
        if (!hasRequiredSkill(actor, procedure, action)) {
            actor.displayClientMessage(
                    Component.translatable("message.superficialtrauma.treatment.skill_missing"),
                    true
            );
            return false;
        }
        if (action.consumesItem() && !hasRequiredItems(actor, procedure)) {
            actor.displayClientMessage(
                    Component.translatable("message.superficialtrauma.treatment.item_missing"),
                    true
            );
            return false;
        }

        long gameTime = actor.serverLevel().getGameTime();
        TreatmentSession session = new TreatmentSession(
                actor.getUUID(),
                patient.getUUID(),
                woundId,
                procedure,
                action,
                gameTime,
                gameTime + procedure.durationTicks(),
                selection.actorStart(),
                selection.patientStart()
        );
        TreatmentPreparationSoundService.stop(actor);
        SESSION_BY_ACTOR.put(actor.getUUID(), session);
        ModNetworking.sendTreatmentStarted(actor, patient.getId(), session);
        if (procedure.usesQte()) startSurgerySequence(actor, session, false);
        sendPatientActionNotice(actor, patient, procedure);
        MedicalActionSound sound = medicalSoundFor(procedure);
        if (sound != null) {
            MedicalActionSoundService.start(
                    actor,
                    patient,
                    MedicalActionSoundChannel.TREATMENT,
                    sound
            );
        }
        return true;
    }

    private static boolean selectionInterrupted(ServerPlayer actor, ServerPlayer patient,
                                                WoundSelections.Selection selection) {
        return actor.isUsingItem() || TreatmentMovementRules.interrupts(actor == patient, actor.isSprinting(),
                selection.actorStart(), actor.position(), selection.patientStart(), patient.position());
    }

    public static void tick(ServerPlayer actor) {
        var selection = SELECTIONS.get(actor.getUUID());
        if (selection == null) return;
        if (!isActorTreating(actor.getUUID())) {
            ServerPlayer patient = player(actor, selection.patientId());
            if (patient == null || patient.getId() != selection.patientEntityId()
                    || !isEligibleActor(actor) || !isEligiblePatient(actor, patient)
                    || selectionInterrupted(actor, patient, selection)
                    || BodyStateCapability.get(patient).flatMap(state -> state.wound(selection.woundId())).isEmpty()) {
                cancelActor(actor.getUUID(), TreatmentCancelReason.INVALID_TARGET);
            }
            return;
        }
        tick(actor, true);
    }

    private static void tick(ServerPlayer actor, boolean allowCompletion) {
        TreatmentSession session = SESSION_BY_ACTOR.get(actor.getUUID());
        if (session == null) {
            return;
        }

        ServerPlayer patient = player(actor, session.patientId());
        if (patient == null || !isEligibleActor(actor) || !isEligiblePatient(actor, patient)) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.INVALID_TARGET);
            return;
        }
        if (TreatmentMovementRules.interrupts(
                session.isSelfTreatment(),
                actor.isSprinting(),
                session.actorStartPosition(),
                actor.position(),
                session.patientStartPosition(),
                patient.position()
        )) {
            cancelActor(
                    actor.getUUID(),
                    session.isSelfTreatment()
                            ? TreatmentCancelReason.SPRINTING
                            : TreatmentCancelReason.MOVEMENT
            );
            return;
        }
        if (actor.isUsingItem()) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.ACTION);
            return;
        }

        Optional<WoundInstance> wound = BodyStateCapability.get(patient)
                .flatMap(state -> state.wound(session.woundId()));
        if (wound.isEmpty() || !session.procedure().isApplicable(wound.get(), session.action())) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.WOUND_CHANGED);
            return;
        }
        if (!hasRequiredSkill(actor, session.procedure(), session.action())) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.SKILL_MISSING);
            return;
        }
        if (session.action().consumesItem() && !hasRequiredItems(actor, session.procedure())) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.ITEM_MISSING);
            return;
        }
        if (actor.serverLevel().getGameTime() % 10L == 0L) {
            sendPatientActionNotice(actor, patient, session.procedure());
        }
        if (!allowCompletion || TimingQteService.hasActive(actor)) return;
        long now = actor.serverLevel().getGameTime();
        if (now >= session.endsGameTime()) {
            complete(actor, patient, session);
        } else {
            Long retryAt = SURGERY_RETRY_AT.get(actor.getUUID());
            if (retryAt != null && now >= retryAt) {
                SURGERY_RETRY_AT.remove(actor.getUUID());
                startSurgerySequence(actor, session, true);
            }
        }
    }

    private static void startSurgerySequence(ServerPlayer actor, TreatmentSession session, boolean retry) {
        if (!MedicalTimingQte.enabled()) return;
        TimingQteService.startSequence(actor, MedicalTimingQte.definition(), session.endsGameTime(),
                (player, result) -> onSurgeryResult(player, session, retry, result));
    }

    private static long onSurgeryResult(ServerPlayer actor, TreatmentSession expected,
                                        boolean retry, TimingQteResult result) {
        UUID id = actor.getUUID();
        if (SESSION_BY_ACTOR.get(id) != expected || result == TimingQteResult.CANCELLED) return 0;
        // Revalidate movement, materials, skill and wound without completing or issuing another QTE.
        tick(actor, false);
        if (SESSION_BY_ACTOR.get(id) != expected) return 0;
        if (!result.failed()) return expected.endsGameTime();
        if (retry) {
            cancelActor(id, TreatmentCancelReason.SURGERY_FAILED);
            return 0;
        }
        long now = actor.serverLevel().getGameTime();
        TreatmentSession extended = expected.withDeadline(
                expected.endsGameTime() + MedicalTimingQte.SURGERY_FAILURE_PENALTY_TICKS);
        SESSION_BY_ACTOR.put(id, extended);
        SURGERY_RETRY_AT.put(id, now + MedicalTimingQte.SURGERY_RETRY_TICKS);
        ModNetworking.sendTreatmentStarted(actor, SELECTIONS.get(id).patientEntityId(), extended);
        return 0;
    }

    public static void cancelSkinGraft(ServerPlayer actor) {
        TreatmentSession session = SESSION_BY_ACTOR.get(actor.getUUID());
        if (session != null && session.procedure().usesQte()) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.ACTION);
        }
    }

    public static boolean isActorTreating(UUID actorId) {
        return SESSION_BY_ACTOR.containsKey(actorId);
    }

    public static boolean isSelfTreating(UUID actorId) {
        TreatmentSession session = SESSION_BY_ACTOR.get(actorId);
        return session != null && session.isSelfTreatment();
    }

    public static void cancelInvolving(ServerPlayer player, TreatmentCancelReason reason) {
        for (UUID actorId : SELECTIONS.involving(player.getUUID())) cancelActor(actorId, reason);
    }

    public static void clearAll() {
        for (TreatmentSession session : SESSION_BY_ACTOR.values()) {
            if (session.procedure().usesQte()) {
                TimingQteService.forgetPlayer(session.actorId());
            }
        }
        SURGERY_RETRY_AT.clear();
        SESSION_BY_ACTOR.clear();
        SELECTIONS.clear();
    }

    private static void complete(ServerPlayer actor, ServerPlayer patient, TreatmentSession session) {
        Optional<BodyState> state = BodyStateCapability.get(patient);
        Optional<WoundInstance> wound = state.flatMap(bodyState -> bodyState.wound(session.woundId()));
        if (state.isEmpty()
                || wound.isEmpty()
                || !session.procedure().isApplicable(wound.get(), session.action())
                || !hasRequiredSkill(actor, session.procedure(), session.action())
                || (session.action().consumesItem() && !hasRequiredItems(actor, session.procedure()))) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.WOUND_CHANGED);
            return;
        }

        long gameTime = actor.serverLevel().getGameTime();
        boolean changed;
        if (session.procedure() == TreatmentProcedure.CHEST_SEAL) {
            changed = state.get().applyChestSeal(session.woundId(), gameTime);
        } else if (session.procedure() == TreatmentProcedure.PNEUMOTHORAX_REPAIR) {
            changed = state.get().repairPneumothorax(session.woundId(), gameTime);
        } else if (session.procedure().isDebridement()) {
            changed = session.action() == TreatmentAction.APPLY
                    && state.get().debrideWound(session.woundId());
        } else if (session.procedure().isSkinGraft()) {
            changed = state.get().skinGraftWound(session.woundId(), gameTime);
        } else if (session.procedure().isDisinfection()) {
            changed = session.action() == TreatmentAction.APPLY
                    && state.get().disinfectWound(
                    session.woundId(),
                    session.procedure().disinfectant(),
                    gameTime
            );
        } else if (session.procedure().isIcePack()) {
            changed = session.action() == TreatmentAction.APPLY
                    && state.get().applyIcePack(session.woundId(), gameTime);
        } else if (session.procedure().isTourniquet()) {
            changed = session.action() == TreatmentAction.APPLY
                    ? state.get().applyTourniquet(session.woundId(), gameTime)
                    : state.get().removeTourniquet(session.woundId(), gameTime);
        } else if (session.procedure().isWoundPacking()) {
            changed = session.action() == TreatmentAction.APPLY
                    ? state.get().applyWoundPacking(session.woundId(), gameTime)
                    : state.get().removeWoundPacking(session.woundId(), gameTime);
        } else {
            changed = session.action() == TreatmentAction.APPLY
                    ? state.get().applyCovering(session.woundId(), session.procedure().covering(), gameTime)
                    : state.get().removeCovering(session.woundId(), session.procedure().covering(), gameTime);
        }
        if (!changed) {
            cancelActor(actor.getUUID(), TreatmentCancelReason.WOUND_CHANGED);
            return;
        }
        if (session.action() == TreatmentAction.APPLY && actor != patient && !state.get().canAct()) {
            state.get().recordResuscitationContributor(
                    actor.getUUID(),
                    actor.getGameProfile().getName()
            );
        }
        if (session.action().consumesItem()) {
            consumeRequiredItems(actor, session.procedure());
        }
        stopTreatmentSound(actor, patient, session);
        release(session);
        ModNetworking.sendTreatmentCompleted(actor, patient.getId(), session);
        ModNetworking.syncBodyState(patient);
        InspectionService.syncPatient(patient);
    }

    static void cancelActor(UUID actorId, TreatmentCancelReason reason) {
        var selection = SELECTIONS.release(actorId);
        if (selection == null) return;
        TreatmentSession session = SESSION_BY_ACTOR.get(actorId);
        ServerPlayer actor = findOnlinePlayer(actorId);
        ServerPlayer patient = findOnlinePlayer(selection.patientId());
        if (actor != null) TreatmentPreparationSoundService.stop(actor);
        if (session != null) {
            if (actor != null) stopTreatmentSound(actor, patient, session);
            release(session);
            if (actor != null) ModNetworking.sendTreatmentCancelled(actor, session, reason);
        }
        if (patient != null) InspectionService.syncAccess(patient);
    }

    private static void release(TreatmentSession session) {
        SURGERY_RETRY_AT.remove(session.actorId());
        if (session.procedure().usesQte()) {
            ServerPlayer actor = findOnlinePlayer(session.actorId());
            if (actor != null) {
                TimingQteService.cancel(actor);
            } else {
                TimingQteService.forgetPlayer(session.actorId());
            }
        }
        SESSION_BY_ACTOR.remove(session.actorId());
    }

    private static void stopTreatmentSound(
            ServerPlayer actor,
            ServerPlayer patient,
            TreatmentSession session
    ) {
        if (medicalSoundFor(session.procedure()) != null) {
            MedicalActionSoundService.stop(
                    actor,
                    patient,
                    MedicalActionSoundChannel.TREATMENT
            );
        }
    }

    private static MedicalActionSound medicalSoundFor(TreatmentProcedure procedure) {
        if (procedure == null) {
            return null;
        }
        if (procedure == TreatmentProcedure.CHEST_SEAL) return MedicalActionSound.CHEST_SEAL;
        if (procedure == TreatmentProcedure.PNEUMOTHORAX_REPAIR) return MedicalActionSound.PACKING;
        if (procedure.isDebridement()) {
            return MedicalActionSound.LIQUID_POUCH;
        }
        if (procedure.isSkinGraft()) {
            return MedicalActionSound.CLOTH_WRAPPING;
        }
        if (procedure.isDisinfection()) {
            return MedicalActionSound.PLASTIC_CONTAINER;
        }
        if (procedure.isWoundPacking()) {
            return MedicalActionSound.PACKING;
        }
        if (procedure.isTourniquet()) {
            return MedicalActionSound.TOURNIQUET;
        }
        if (procedure.isIcePack()) {
            return MedicalActionSound.ICE_BAG;
        }
        return procedure.covering() == null ? null : MedicalActionSound.CLOTH_WRAPPING;
    }

    private static void sendPatientActionNotice(
            ServerPlayer actor,
            ServerPlayer patient,
            TreatmentProcedure procedure
    ) {
        if (actor == patient || procedure == null) {
            return;
        }
        ModNetworking.sendMedicalInspectionNotice(
                patient,
                actor,
                procedure.removalAnchor().requiredItem().getDescription()
        );
    }

    private static boolean isEligibleActor(ServerPlayer actor) {
        return actor.isAlive()
                && !actor.isRemoved()
                && !actor.isSpectator()
                && BodyStateCapability.get(actor).map(BodyState::canAct).orElse(false);
    }

    private static boolean isEligiblePatient(ServerPlayer actor, ServerPlayer patient) {
        if (!patient.isAlive() || patient.isRemoved() || actor.serverLevel() != patient.serverLevel()) {
            return false;
        }
        return actor == patient
                || (actor.distanceToSqr(patient) <= MAX_TREATMENT_DISTANCE_SQUARED
                && actor.hasLineOfSight(patient)
                && InspectionService.isInspecting(actor, patient.getId()));
    }

    private static boolean hasRequiredItems(ServerPlayer actor, TreatmentProcedure procedure) {
        for (TreatmentIngredient ingredient : procedure.ingredients()) {
            if (countItem(actor, ingredient.type()) < ingredient.count()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasRequiredSkill(
            ServerPlayer actor,
            TreatmentProcedure procedure,
            TreatmentAction action
    ) {
        if (action == TreatmentAction.REMOVE) {
            return true;
        }
        Optional<BodyState> bodyState = BodyStateCapability.get(actor);
        if (bodyState.isEmpty()) {
            return false;
        }
        return (!procedure.requiresSurgerySkill() || bodyState.get().hasSurgerySkill())
                && (!procedure.requiresFirstAidSkill() || bodyState.get().hasFirstAidSkill());
    }

    private static int countItem(ServerPlayer actor, TreatmentType treatmentType) {
        int count = 0;
        Inventory inventory = actor.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(treatmentType.requiredItem())) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static void consumeRequiredItems(ServerPlayer actor, TreatmentProcedure procedure) {
        for (TreatmentIngredient ingredient : procedure.ingredients()) {
            consumeItem(actor, ingredient.type(), ingredient.count());
        }
        actor.getInventory().setChanged();
        actor.inventoryMenu.broadcastChanges();
    }

    private static void consumeItem(ServerPlayer actor, TreatmentType treatmentType, int requiredCount) {
        int remaining = requiredCount;
        Inventory inventory = actor.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(treatmentType.requiredItem())) {
                continue;
            }
            int consumed = Math.min(remaining, stack.getCount());
            stack.shrink(consumed);
            remaining -= consumed;
        }
    }

    private static ServerPlayer player(ServerPlayer reference, UUID playerId) {
        return reference.getServer() == null
                ? null
                : reference.getServer().getPlayerList().getPlayer(playerId);
    }

    private static ServerPlayer findOnlinePlayer(UUID actorId) {
        net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return null;
        }
        return server.getPlayerList().getPlayer(actorId);
    }
}
