package com.swampd.superficialtrauma;

import com.mojang.authlib.GameProfile;
import com.swampd.superficialtrauma.common.body.BodyLifeState;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.body.DefibrillationEnergy;
import com.swampd.superficialtrauma.common.body.InfusionType;
import com.swampd.superficialtrauma.common.init.ModItems;
import com.swampd.superficialtrauma.common.item.DefibrillatorItem;
import com.swampd.superficialtrauma.common.medication.MedicationCancelReason;
import com.swampd.superficialtrauma.common.medication.MedicationService;
import com.swampd.superficialtrauma.common.medication.MedicationType;
import com.swampd.superficialtrauma.common.qte.TimingQteService;
import com.swampd.superficialtrauma.common.qte.TimingQteSnapshot;
import com.swampd.superficialtrauma.common.treatment.*;
import com.swampd.superficialtrauma.common.wound.WoundType;
import com.swampd.superficialtrauma.network.packet.MedicalActionSoundS2CPacket;
import com.swampd.superficialtrauma.network.packet.TimingQteStartS2CPacket;
import com.swampd.superficialtrauma.network.packet.TreatmentAccessS2CPacket;
import com.swampd.superficialtrauma.network.packet.TreatmentSessionS2CPacket;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.swampd.superficialtrauma.network.packet.MedicalActionSoundS2CPacket.Operation.*;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CooperativeRescueGameTests {
    @GameTest(template = "migration_empty", batch = "cooperative_rescue")
    public static void oneVentilatorOneCompressorAndAnIndependentInfusion(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            var patient = f.player("Patient");
            var airway = f.player("Airway");
            var cpr = f.player("CPR");
            var medic = f.player("Medic");
            var dresser = f.player("Dresser");
            var injector = f.player("Injector");
            int id = patient.getId();
            var state = BodyStateCapability.get(patient).orElseThrow();
            var wound = state.applyDamage(WoundType.SHARP, 12, h.getLevel().getGameTime()).wound();
            state.forceCardiacRhythmForDebug(BodyLifeState.CARDIAC_ARREST, h.getLevel().getGameTime());
            for (var operator : List.of(airway, cpr, medic)) {
                operator.getInventory().add(new ItemStack(ModItems.MANUAL_RESUSCITATOR.get()));
                operator.getInventory().add(new ItemStack(ModItems.SALINE_SOLUTION.get()));
                h.assertTrue(InspectionService.open(operator, id), "Each operator can inspect the same patient");
            }
            h.assertTrue(AirwayService.start(airway, id), "Airway can start");
            h.assertTrue(CprService.start(cpr, id), "CPR can cooperate with another player's airway");
            h.assertTrue(AirwayService.start(airway, id) && CprService.start(cpr, id), "Duplicate starts are accepted idempotently");
            h.assertTrue(f.sounds(patient, airway, PLAY_ONCE) == 1 && f.sounds(airway, airway, PLAY_ONCE) == 1,
                    "Exactly one first breath on actor and patient");
            h.assertTrue(f.sounds(patient, cpr, START) == 1 && f.sounds(cpr, cpr, START) == 1,
                    "Duplicate starts do not replay the compression sound");
            h.assertTrue(f.sounds(medic, cpr, START) == 0 && f.sounds(cpr, airway, PLAY_ONCE) == 0,
                    "Other rescuers do not receive someone else's action audio");
            h.assertTrue(InspectionService.open(dresser, id) && InspectionService.open(injector, id),
                    "New inspectors can join ongoing resuscitation");
            h.assertTrue(f.access.get(dresser).airwayBusy() && f.access.get(dresser).cprBusy()
                    && !f.access.get(cpr).cprBusy() && f.access.get(cpr).airwayBusy()
                    && f.access.get(airway).cprBusy() && !f.access.get(airway).airwayBusy(),
                    "Rescuers see only the other operator's slot as busy; new viewers see both");
            dresser.getInventory().add(new ItemStack(ModItems.SELF_ADHESIVE_BANDAGE.get()));
            injector.getInventory().add(new ItemStack(ModItems.SYRINGE.get()));
            injector.getInventory().add(new ItemStack(ModItems.MORPHINE_VIAL.get()));
            MedicationService.setInjectionPreparation(injector, id, true);
            h.assertTrue(!TreatmentService.select(cpr, id, wound.id()) && TreatmentService.select(dresser, id, wound.id())
                    && dress(dresser, id, wound.id()) && MedicationService.start(injector, id, MedicationType.MORPHINE)
                    && AirwayService.isVentilating(airway.getUUID()) && CprService.isCompressing(cpr.getUUID()),
                    "Four operators can ventilate, compress, dress and inject the same patient simultaneously");
            h.assertTrue(!AirwayService.start(medic, id) && !CprService.start(medic, id),
                    "A second operator cannot take over the same operation");
            CprService.stop(medic, id);
            AirwayService.stop(medic, id);
            h.assertTrue(cpr.getUUID().equals(CprService.operatorFor(patient.getUUID()))
                    && airway.getUUID().equals(AirwayService.operatorFor(patient.getUUID())), "A non-owner cannot stop either action");
            h.assertTrue(!InfusionService.start(cpr, id, InfusionType.SALINE)
                    && !InfusionService.start(airway, id, InfusionType.SALINE), "Both operators have their hands occupied");
            h.assertTrue(InfusionService.start(medic, id, InfusionType.SALINE)
                    && !InfusionService.start(medic, id, InfusionType.SALINE), "One independent infusion is allowed");
            h.assertTrue(cpr.getInventory().countItem(ModItems.SALINE_SOLUTION.get()) == 1
                    && medic.getInventory().countItem(ModItems.SALINE_SOLUTION.get()) == 0, "Only the successful infusion consumes its bag");
            // Interrupt the compressor; a different person's ongoing breath must finish normally.
            CprService.cancelInvolving(cpr);
            h.assertTrue(!f.access.get(medic).cprBusy() && f.access.get(medic).airwayBusy(),
                    "Stopping CPR immediately frees its button for observers");
            h.assertTrue(f.sounds(patient, cpr, STOP) == 1 && f.sounds(cpr, cpr, STOP) == 1,
                    "CPR immediately stops current audio for both recipients");
            h.assertTrue(!CprService.start(airway, id), "The ventilator cannot also compress a free CPR slot");
            h.assertTrue(CprService.start(medic, id), "Another available operator may take over CPR");
            AirwayService.cancelInvolving(airway);
            h.assertTrue(CprService.isCompressing(medic.getUUID()) && !AirwayService.isVentilating(airway.getUUID()),
                    "Stopping one operator releases only their role");
            h.assertTrue(f.sounds(patient, airway, STOP) == 0, "Stopping ventilation lets the current sound finish");
            h.assertTrue(!AirwayService.start(medic, id), "Compressor cannot also ventilate");
            h.assertTrue(AirwayService.start(cpr, id), "The freed ventilator slot may be taken");
            AirwayService.cancelInvolving(patient);
            CprService.cancelInvolving(patient);
            h.assertTrue(!MedicalActionGuard.isRescuing(medic.getUUID()) && !MedicalActionGuard.isRescuing(cpr.getUUID()),
                    "Patient disconnect or interruption frees both independent roles");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty", batch = "cooperative_rescue")
    public static void chargingIsExclusiveToThisOperatorAndPatient(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            var patient = f.player("Patient");
            var defib = f.player("Defib");
            var airway = f.player("Airway");
            int id = patient.getId();
            BodyStateCapability.get(patient).orElseThrow().forceCardiacRhythmForDebug(
                    BodyLifeState.VENTRICULAR_FIBRILLATION, h.getLevel().getGameTime());
            for (var operator : List.of(defib, airway)) {
                h.assertTrue(InspectionService.open(operator, id), "Both operators have an open inspection");
                operator.getInventory().setItem(6, new ItemStack(ModItems.MANUAL_RESUSCITATOR.get()));
                operator.getInventory().setItem(0, new ItemStack(Items.STICK));
                var paddles = new ItemStack(ModItems.DEFIBRILLATOR.get(), 2);
                DefibrillatorItem.setEnergy(paddles, 900);
                operator.getInventory().setItem(4, paddles);
            }
            h.assertTrue(!DefibrillationService.start(defib, id, DefibrillationEnergy.J150), "Skill remains necessary");
            BodyStateCapability.get(defib).orElseThrow().unlockFirstAidSkill();
            BodyStateCapability.get(airway).orElseThrow().unlockFirstAidSkill();
            h.assertTrue(DefibrillationService.start(defib, id, DefibrillationEnergy.J150), "First charge is valid");
            h.assertTrue(DefibrillationService.start(defib, id, DefibrillationEnergy.J150)
                    && !DefibrillationService.start(defib, id, DefibrillationEnergy.J250), "Charge cannot be restarted or switched by a duplicate");
            h.assertTrue(!AirwayService.start(defib, id), "Charging occupies the operator's hands");
            h.assertTrue(!DefibrillationService.start(airway, id, DefibrillationEnergy.J150)
                    && AirwayService.start(airway, id), "A different operator can ventilate but cannot start another charge");
            DefibrillationService.release(defib, airway.getId());
            h.assertTrue(DefibrillationService.isCharging(defib.getUUID()), "A stale release for another patient is harmless");
            DefibrillationService.cancelInvolving(patient);
            h.assertTrue(!DefibrillationService.isCharging(defib.getUUID()) && AirwayService.isVentilating(airway.getUUID()),
                    "Cancel restores just the defibrillator session");
            h.assertTrue(defib.getInventory().getItem(0).is(Items.STICK)
                    && DefibrillatorItem.getEnergy(defib.getInventory().getItem(4)) == 900,
                    "Cancelling restores hand slots without discharging");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty", batch = "cooperative_rescue")
    public static void woundClaimsArePerWoundAndIndependentOfMedication(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            var patient = f.player("Patient");
            var a = f.player("DresserA");
            var b = f.player("DresserB");
            var medic = f.player("Injection");
            var helper = f.player("NextDresser");
            int id = patient.getId();
            var body = BodyStateCapability.get(patient).orElseThrow();
            long now = h.getLevel().getGameTime();
            var first = body.applyDamage(WoundType.SHARP, 12, now).wound();
            var second = body.applyDamage(WoundType.PUNCTURE, 12, now).wound();
            var third = body.applyDamage(WoundType.EXPLOSION, 12, now).wound();
            for (var actor : List.of(a, b, medic, helper)) {
                h.assertTrue(InspectionService.open(actor, id), "Every operator can inspect the same patient");
                actor.getInventory().add(new ItemStack(ModItems.SELF_ADHESIVE_BANDAGE.get()));
                actor.getInventory().add(new ItemStack(ModItems.SYRINGE.get()));
                actor.getInventory().add(new ItemStack(ModItems.MORPHINE_VIAL.get()));
            }
            h.assertTrue(!dress(a, id, first.id()), "A start packet without a prior selection cannot begin treatment");
            h.assertTrue(TreatmentService.select(a, id, first.id()) && TreatmentService.select(a, id, first.id())
                    && !TreatmentService.select(b, id, first.id()) && !dress(b, id, first.id()),
                    "The first selection alone reserves a wound, even when no treatment is active");
            MedicationService.setInjectionPreparation(a, id, true);
            h.assertTrue(!MedicationService.start(a, id, MedicationType.MORPHINE), "An idle wound holder cannot bypass the page lock");
            h.assertTrue(TreatmentService.select(b, id, second.id()) && dress(a, id, first.id()) && dress(b, id, second.id()),
                    "Two distinct wounds may be treated simultaneously");
            h.assertTrue(first.id().equals(f.access.get(a).selected())
                            && f.access.get(a).occupied().equals(Map.of(second.id(), "DresserB"))
                            && f.access.get(patient).occupied().equals(Map.of(first.id(), "DresserA", second.id(), "DresserB"))
                            && f.access.get(patient).equals(f.access.get(helper)),
                    "Each client receives the correct wound masks and owner names");
            MedicationService.setInjectionPreparation(medic, id, true);
            h.assertTrue(MedicationService.start(medic, id, MedicationType.MORPHINE)
                    && !TreatmentService.select(medic, id, third.id()), "A third operator may inject but cannot also claim a wound");
            h.assertTrue(TreatmentService.select(a, id, third.id()) && !TreatmentService.isActorTreating(a.getUUID())
                    && TreatmentService.isActorTreating(b.getUUID()) && MedicationService.isActorAdministering(medic.getUUID()),
                    "Switching wound interrupts only the switching operator's procedure");
            h.assertTrue(!first.covering().isApplied() && a.getInventory().countItem(ModItems.SELF_ADHESIVE_BANDAGE.get()) == 1
                    && !dress(a, id, first.id()) && !dress(a, id, second.id()), "No dressing lost, no ownership via delayed starts");
            h.assertTrue(TreatmentService.select(helper, id, first.id()), "The previous wound is immediately available");
            h.assertTrue("NextDresser".equals(f.access.get(b).occupied().get(first.id())),
                    "Observers see ownership switch without reopening the screen");
            InspectionService.close(a, id);
            h.assertTrue(!TreatmentService.hasSelection(a.getUUID()) && !dress(a, id, third.id())
                    && !TreatmentService.select(a, id, third.id()), "Closing inspection releases an idle claim and invalidates old packets");
            TreatmentEvents.cancelForDamage(b);
            h.assertTrue(!TreatmentService.hasSelection(b.getUUID()) && !TreatmentService.isActorTreating(b.getUUID())
                    && MedicationService.isActorAdministering(medic.getUUID()) && TreatmentService.hasSelection(helper.getUUID()),
                    "An injured operator releases only their own active wound");
            h.assertTrue(TreatmentService.select(b, id, second.id()) && dress(b, id, second.id()), "Released wound can be reclaimed");
            TreatmentEvents.onLogout(new PlayerEvent.PlayerLoggedOutEvent(helper));
            h.assertTrue(!TreatmentService.hasSelection(helper.getUUID()) && TreatmentService.isActorTreating(b.getUUID()),
                    "An idle operator disconnecting does not interrupt another operator's work");
            TreatmentEvents.onLogout(new PlayerEvent.PlayerLoggedOutEvent(patient));
            h.assertTrue(!TreatmentService.hasSelection(b.getUUID()) && !TreatmentService.isActorTreating(b.getUUID())
                    && !MedicationService.isActorAdministering(medic.getUUID()), "Patient disconnect releases every operator and pending dose");
            h.assertTrue(b.getInventory().countItem(ModItems.SELF_ADHESIVE_BANDAGE.get()) == 1
                    && medic.getInventory().countItem(ModItems.MORPHINE_VIAL.get()) == 1, "No interrupted item is consumed");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty", batch = "cooperative_rescue")
    public static void selfCareAndInspectorsShareWoundsAndReleaseOnMovement(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            var patient = f.player("Patient");
            var medic = f.player("Medic");
            var body = BodyStateCapability.get(patient).orElseThrow();
            var wound = body.applyDamage(WoundType.SHARP, 8, h.getLevel().getGameTime()).wound().id();
            int id = patient.getId();
            medic.getInventory().add(new ItemStack(ModItems.SELF_ADHESIVE_BANDAGE.get()));
            h.assertTrue(TreatmentService.select(patient, id, wound) && InspectionService.open(medic, id)
                            && f.access.get(medic).occupied().equals(Map.of(wound, "Patient"))
                            && !TreatmentService.select(medic, id, wound),
                    "A new inspector sees an existing self-treatment claim");
            h.assertTrue(TreatmentService.select(patient, id, null) && f.access.get(medic).occupied().isEmpty()
                            && TreatmentService.select(medic, id, wound),
                    "Switching tabs makes the wound available immediately");
            medic.setPos(medic.position().add(0.1, 0, 0));
            h.assertTrue(!dress(medic, id, wound) && !TreatmentService.hasSelection(medic.getUUID())
                            && f.access.get(patient).occupied().isEmpty(),
                    "Movement before start cannot be hidden by resetting the movement baseline");
            h.assertTrue(TreatmentService.select(medic, id, wound), "Reselecting is possible");
            patient.setPos(patient.position().add(0.1, 0, 0));
            InspectionService.tick(medic);
            h.assertTrue(!TreatmentService.hasSelection(medic.getUUID()) && f.access.get(patient).occupied().isEmpty(),
                    "Patient movement closes idle inspections and releases their wounds");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty", batch = "cooperative_rescue", timeoutTicks = 240)
    public static void dressingCommitsAlongsideInjectionAndKeepsItsSelection(GameTestHelper h) throws Exception {
        var f = new Fixture(h);
        try {
            var patient = f.player("Patient");
            var dresser = f.player("Dresser");
            var medic = f.player("Injection");
            int id = patient.getId();
            var body = BodyStateCapability.get(patient).orElseThrow();
            var wound = body.applyDamage(WoundType.SHARP, 12, h.getLevel().getGameTime()).wound();
            h.assertTrue(InspectionService.open(dresser, id) && InspectionService.open(medic, id), "Both inspections open");
            dresser.getInventory().add(new ItemStack(ModItems.SELF_ADHESIVE_BANDAGE.get(), 2));
            medic.getInventory().add(new ItemStack(ModItems.SYRINGE.get()));
            medic.getInventory().add(new ItemStack(ModItems.MORPHINE_VIAL.get()));
            h.assertTrue(TreatmentService.select(dresser, id, wound.id()) && dress(dresser, id, wound.id()), "Dressing starts");
            MedicationService.setInjectionPreparation(medic, id, true);
            h.assertTrue(MedicationService.start(medic, id, MedicationType.MORPHINE), "Injection starts alongside dressing");
            h.runAfterDelay(Math.max(TreatmentProcedure.SELF_ADHESIVE_BANDAGE.durationTicks(), MedicationType.MORPHINE.actionDurationTicks()) + 2, () -> {
                try (f) {
                    TreatmentService.tick(dresser);
                    MedicationService.tick(medic);
                    h.assertTrue(wound.covering() == TreatmentProcedure.SELF_ADHESIVE_BANDAGE.covering()
                            && body.activeDoseCount(MedicationType.MORPHINE) == 1, "The two simultaneous results both commit");
                    h.assertTrue(dresser.getInventory().countItem(ModItems.SELF_ADHESIVE_BANDAGE.get()) == 1
                            && medic.getInventory().countItem(ModItems.MORPHINE_VIAL.get()) == 0
                            && medic.getInventory().countItem(ModItems.SYRINGE.get()) == 0, "Each successful procedure consumes exactly its own materials");
                    h.assertTrue(!TreatmentService.isActorTreating(dresser.getUUID())
                            && TreatmentService.ownsSelection(dresser.getUUID(), patient.getUUID(), wound.id())
                            && !TreatmentService.select(medic, id, wound.id()), "Success leaves the wound reserved but no procedure running");
                    h.assertTrue(TreatmentService.select(dresser, id, null) && TreatmentService.select(medic, id, wound.id())
                            && !dress(dresser, id, wound.id()), "Explicit deselection hands the wound over and rejects a delayed start");
                }
                h.succeed();
            });
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    @GameTest(template = "migration_empty", batch = "cooperative_rescue", timeoutTicks = 230)
    public static void graftQteFailureRetryAndCancellationUseSurgeryGameTime(GameTestHelper h) throws Exception {
        var f = new Fixture(h);
        try {
            var patient = f.player("Patient");
            var surgeon = f.player("Surgeon");
            int id = patient.getId();
            var body = BodyStateCapability.get(patient).orElseThrow();
            var wound = body.applyDamage(WoundType.FROSTBITE, 20, h.getLevel().getGameTime()).wound();
            h.assertTrue(wound != null && wound.canSkinGraft(), "Severe frostbite supplies an untreated necrosis");
            BodyStateCapability.get(surgeon).orElseThrow().unlockSurgerySkill();
            surgeon.getInventory().add(new ItemStack(ModItems.SURGICAL_KIT.get()));
            surgeon.getInventory().add(new ItemStack(ModItems.ARTIFICIAL_DERMIS.get()));
            h.assertTrue(InspectionService.open(surgeon, id), "Open the surgery patient's chart");
            Runnable start = () -> h.assertTrue(TreatmentService.select(surgeon, id, wound.id())
                            && TreatmentService.start(surgeon, id, wound.id(), TreatmentProcedure.SKIN_GRAFT, TreatmentAction.APPLY)
                            && TimingQteService.hasActive(surgeon), "A newly selected graft immediately begins a QTE");
            Runnable assertIdle = () -> h.assertTrue(!TimingQteService.hasActive(surgeon)
                            && !TreatmentService.isActorTreating(surgeon.getUUID()) && !TreatmentService.hasSelection(surgeon.getUUID())
                            && f.treatment.get(surgeon).status() == TreatmentSessionS2CPacket.Status.CANCELLED,
                    "Cancelled surgery clears the QTE, treatment, wound claim and client progress");
            Runnable assertUnspent = () -> h.assertTrue(wound.canSkinGraft()
                            && surgeon.getInventory().countItem(ModItems.SURGICAL_KIT.get()) == 1
                            && surgeon.getInventory().countItem(ModItems.ARTIFICIAL_DERMIS.get()) == 1,
                    "Failed or aborted surgery neither treats the wound nor consumes either item");

            start.run();
            var first = f.qte.get(surgeon);
            long initialEnd = f.treatment.get(surgeon).endsGameTime();
            h.assertTrue(first != null && initialEnd == h.getLevel().getGameTime() + TreatmentProcedure.SKIN_GRAFT.durationTicks(),
                    "The first segment and the original surgery deadline are sent at start");
            miss(surgeon, first);
            long extendedEnd = initialEnd + 300;
            h.assertTrue(f.treatment.get(surgeon).endsGameTime() == extendedEnd
                            && TreatmentService.ownsSelection(surgeon.getUUID(), patient.getUUID(), wound.id())
                            && TreatmentService.isActorTreating(surgeon.getUUID()) && !TimingQteService.hasActive(surgeon),
                    "First miss adds exactly 300 ticks without releasing the operation and pauses the QTE");
            miss(surgeon, first);
            h.assertTrue(f.treatment.get(surgeon).endsGameTime() == extendedEnd, "Replayed failure cannot apply another penalty");

            int[] lastCancelledSegment = {-1};
            h.startSequence()
                    .thenExecuteAfter(99, () -> f.check(() -> {
                        TreatmentService.tick(surgeon);
                        h.assertTrue(!TimingQteService.hasActive(surgeon) && f.qte.get(surgeon).sessionId() == first.sessionId(),
                                "The retry has not been emitted at the final tick before the 100-tick delay");
                    }))
                    .thenExecuteAfter(1, () -> f.check(() -> {
                        TreatmentService.tick(surgeon);
                        var retry = f.qte.get(surgeon);
                        h.assertTrue(TimingQteService.hasActive(surgeon) && retry.sessionId() != first.sessionId(),
                                "A fresh segment starts exactly 100 game ticks after the miss");
                        miss(surgeon, first);
                        h.assertTrue(TimingQteService.hasActive(surgeon), "A delayed first-segment response cannot fail the retry");
                        miss(surgeon, retry);
                        assertIdle.run();
                        assertUnspent.run();

                        start.run();
                        var newAttempt = f.qte.get(surgeon);
                        h.assertTrue(newAttempt.sessionId() != retry.sessionId(), "Restart sends a new segment");
                        long freshEnd = f.treatment.get(surgeon).endsGameTime();
                        miss(surgeon, newAttempt);
                        h.assertTrue(TreatmentService.isActorTreating(surgeon.getUUID()) && !TimingQteService.hasActive(surgeon)
                                        && f.treatment.get(surgeon).endsGameTime() == freshEnd + 300,
                                "A fresh surgery gets its own first-failure allowance");
                        TreatmentService.cancelSkinGraft(surgeon);
                        lastCancelledSegment[0] = newAttempt.sessionId();
                        assertIdle.run();
                        assertUnspent.run();
                    }))
                    .thenExecuteAfter(101, () -> {
                        try (f) {
                            TreatmentService.tick(surgeon);
                            assertIdle.run();
                            h.assertTrue(lastCancelledSegment[0] == f.qte.get(surgeon).sessionId(),
                                    "No orphaned retry after cancellation during cooldown");
                            start.run();
                            var cancelled = f.qte.get(surgeon);
                            TreatmentService.cancelSkinGraft(surgeon);
                            miss(surgeon, cancelled);
                            TreatmentService.tick(surgeon);
                            assertIdle.run();
                            assertUnspent.run();
                        }
                    }).thenSucceed();
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    /** A missed press is unambiguously a failure regardless of the host clock or server tick rate. */
    private static void miss(ServerPlayer actor, TimingQteSnapshot snapshot) {
        TimingQteService.ready(actor, snapshot.sessionId());
        TimingQteService.submit(actor, snapshot.sessionId(), -1f, false);
    }

    private static boolean dress(ServerPlayer actor, int patientEntityId, UUID woundId) {
        return TreatmentService.start(actor, patientEntityId, woundId, TreatmentProcedure.SELF_ADHESIVE_BANDAGE, TreatmentAction.APPLY);
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final List<ServerPlayer> participants = new ArrayList<>();
        final List<Delivered> deliveries = new ArrayList<>();
        final Map<ServerPlayer, TreatmentAccessS2CPacket> access = new java.util.HashMap<>();
        final Map<ServerPlayer, TimingQteSnapshot> qte = new java.util.HashMap<>();
        final Map<ServerPlayer, TreatmentSessionS2CPacket> treatment = new java.util.HashMap<>();
        final Map<UUID, ServerPlayer> lookup;
        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws ReflectiveOperationException {
            this.helper = helper;
            var field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            lookup = (Map<UUID, ServerPlayer>) field.get(helper.getLevel().getServer().getPlayerList());
        }

        ServerPlayer player(String name) {
            var level = helper.getLevel();
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name));
            player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) {
                    if (packet instanceof ClientboundCustomPayloadPacket outgoing
                            && outgoing.payload() instanceof MedicalActionSoundS2CPacket sound) {
                        deliveries.add(new Delivered(player, sound));
                    } else if (packet instanceof ClientboundCustomPayloadPacket update
                            && update.payload() instanceof TreatmentAccessS2CPacket accessPacket) {
                        access.put(player, accessPacket);
                    } else if (packet instanceof ClientboundCustomPayloadPacket update
                            && update.payload() instanceof TimingQteStartS2CPacket start) {
                        qte.put(player, start.snapshot());
                    } else if (packet instanceof ClientboundCustomPayloadPacket update
                            && update.payload() instanceof TreatmentSessionS2CPacket session) {
                        treatment.put(player, session);
                    }
                }
            };
            int i = participants.size();
            int[] x = {0, -1, 1, 0, 0, 1};
            int[] z = {0, 0, 0, -1, 1, 1};
            player.moveTo(helper.absoluteVec(new Vec3(2.5 + x[i], 2, 2.5 + z[i])));
            player.setNoGravity(true);
            level.addNewPlayer(player);
            lookup.put(player.getUUID(), player);
            participants.add(player);
            return player;
        }

        long sounds(ServerPlayer recipient, ServerPlayer actor, MedicalActionSoundS2CPacket.Operation operation) {
            return deliveries.stream().filter(d -> d.recipient == recipient && d.packet.actorEntityId() == actor.getId()
                    && d.packet.operation() == operation).count();
        }

        void check(Runnable assertion) {
            try { assertion.run(); }
            catch (Throwable failure) { close(); throw failure; }
        }

        @Override public void close() {
            for (var p : participants) {
                TreatmentService.cancelInvolving(p, TreatmentCancelReason.DISCONNECTED);
                MedicationService.cancelInvolving(p, MedicationCancelReason.DISCONNECTED);
                AirwayService.cancelInvolving(p);
                CprService.cancelInvolving(p);
                DefibrillationService.cancelInvolving(p);
                InspectionService.forgetPlayer(p);
                lookup.remove(p.getUUID(), p);
                p.discard();
            }
        }
    }
    private record Delivered(ServerPlayer recipient, MedicalActionSoundS2CPacket packet) {}
}
