package com.swampd.superficialtrauma;

import com.mojang.authlib.GameProfile;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.init.ModItems;
import com.swampd.superficialtrauma.common.medication.MedicationCancelReason;
import com.swampd.superficialtrauma.common.medication.MedicationService;
import com.swampd.superficialtrauma.common.medication.MedicationType;
import com.swampd.superficialtrauma.common.treatment.InspectionService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CooperativeMedicationGameTests {
    @GameTest(template = "migration_empty", batch = "cooperative_medication")
    public static void operatorCancellationIsPrivateButPatientDepartureCancelsEveryInjection(GameTestHelper h) throws Exception {
        try (var f = new Fixture(h)) {
            var patient = f.player("Patient", 2, 2);
            var a = f.player("DoctorA", 1, 2);
            var b = f.player("DoctorB", 3, 2);
            var c = f.player("DoctorC", 2, 3);
            int id = patient.getId();
            for (var doctor : List.of(a, b, c)) {
                giveInjection(doctor, ModItems.CEFTRIAXONE.get());
                h.assertTrue(InspectionService.open(doctor, id), "Each doctor must inspect this patient");
                MedicationService.setInjectionPreparation(doctor, id, true);
            }
            MedicationService.setInjectionPreparation(b, a.getId(), false);
            h.assertTrue(MedicationService.start(a, id, MedicationType.CEFTRIAXONE)
                    && MedicationService.start(b, id, MedicationType.CEFTRIAXONE), "Two doctors can inject simultaneously; a stale close for a different patient is harmless");
            a.getInventory().add(new ItemStack(ModItems.PARACETAMOL.get()));
            h.assertTrue(!MedicationService.start(a, a.getId(), MedicationType.PARACETAMOL),
                    "Injecting doctor cannot also take an oral drug");
            MedicationService.cancelActorOnly(a, MedicationCancelReason.ACTION);
            h.assertTrue(!MedicationService.isActorAdministering(a.getUUID()) && MedicationService.isActorAdministering(b.getUUID()),
                    "Closing A's panel must not interrupt B");
            h.assertTrue(!MedicationService.start(a, id, MedicationType.PARACETAMOL), "Oral medication is still self-only");
            MedicationService.setInjectionPreparation(a, id, true);
            h.assertTrue(MedicationService.start(a, id, MedicationType.CEFTRIAXONE), "A can rejoin after preparing again");
            MedicationService.cancelInvolving(patient, MedicationCancelReason.DISCONNECTED);
            h.assertTrue(!MedicationService.isActorAdministering(a.getUUID()) && !MedicationService.isActorAdministering(b.getUUID())
                    && !MedicationService.start(c, id, MedicationType.CEFTRIAXONE), "Patient leaving cancels every dose and preparation");
            for (var doctor : List.of(a, b, c)) {
                h.assertTrue(doctor.getInventory().countItem(ModItems.CEFTRIAXONE.get()) == 1
                        && doctor.getInventory().countItem(ModItems.SYRINGE.get()) == 1, "Cancelled actions consume no materials");
            }
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty", batch = "cooperative_medication", timeoutTicks = 240)
    public static void simultaneousInjectionsCommitOncePerDoctorAndRecheckEligibility(GameTestHelper h) throws Exception {
        var f = new Fixture(h);
        try {
            var patient = f.player("Patient", 2, 2);
            var a = f.player("DoctorA", 1, 2);
            var b = f.player("DoctorB", 3, 2);
            var c = f.player("DoctorC", 2, 3);
            var body = BodyStateCapability.get(patient).orElseThrow();
            h.assertTrue(body.applyMedication(MedicationType.MORPHINE, h.getLevel().getGameTime()), "Set up opioid exposure");
            for (var doctor : List.of(a, b, c)) {
                boolean antidote = doctor != c;
                giveInjection(doctor, antidote ? ModItems.NALOXONE.get() : ModItems.CEFTRIAXONE.get());
                h.assertTrue(InspectionService.open(doctor, patient.getId()), "Doctor can inspect");
                MedicationService.setInjectionPreparation(doctor, patient.getId(), true);
                h.assertTrue(MedicationService.start(doctor, patient.getId(), antidote ? MedicationType.NALOXONE : MedicationType.CEFTRIAXONE),
                        "Two antidote injections and an independent antibiotic may all begin");
            }
            h.runAfterDelay(MedicationType.NALOXONE.actionDurationTicks() + 2, () -> {
                try (f) {
                    for (var doctor : List.of(a, b, c)) MedicationService.tick(doctor);
                    h.assertTrue(!body.hasActiveOpioidDose() && body.activeDoseCount(MedicationType.CEFTRIAXONE) == 1,
                            "Both applicable drug outcomes commit");
                    h.assertTrue(a.getInventory().countItem(ModItems.NALOXONE.get()) + b.getInventory().countItem(ModItems.NALOXONE.get()) == 1
                            && a.getInventory().countItem(ModItems.SYRINGE.get()) + b.getInventory().countItem(ModItems.SYRINGE.get()) == 1,
                            "Whichever finishes second finds no active opioid: preserve its vial and syringe");
                    h.assertTrue(c.getInventory().countItem(ModItems.CEFTRIAXONE.get()) == 0 && c.getInventory().countItem(ModItems.SYRINGE.get()) == 0,
                            "The independent antibiotic costs one vial and one syringe");
                }
                h.succeed();
            });
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    private static void giveInjection(ServerPlayer actor, Item vial) {
        actor.getInventory().add(new ItemStack(ModItems.SYRINGE.get()));
        actor.getInventory().add(new ItemStack(vial));
    }

    private static final class Fixture implements AutoCloseable {
        private final GameTestHelper helper;
        private final List<ServerPlayer> actors = new ArrayList<>();
        private final Map<UUID, ServerPlayer> online;

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws ReflectiveOperationException {
            this.helper = helper;
            var field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            online = (Map<UUID, ServerPlayer>) field.get(helper.getLevel().getServer().getPlayerList());
        }

        ServerPlayer player(String name, int x, int z) {
            var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
            player.moveTo(helper.absoluteVec(new Vec3(x + .5, 2, z + .5)));
            player.setNoGravity(true);
            helper.getLevel().addNewPlayer(player);
            online.put(player.getUUID(), player);
            actors.add(player);
            return player;
        }

        @Override public void close() {
            for (var player : actors) {
                MedicationService.cancelInvolving(player, MedicationCancelReason.DISCONNECTED);
                InspectionService.forgetPlayer(player);
                online.remove(player.getUUID(), player);
                player.discard();
            }
        }
    }
}
