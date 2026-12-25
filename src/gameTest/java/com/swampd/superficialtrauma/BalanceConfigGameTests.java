package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.body.*;
import com.swampd.superficialtrauma.common.config.BalanceConfig;
import com.swampd.superficialtrauma.common.damage.*;
import com.swampd.superficialtrauma.common.qte.*;
import com.swampd.superficialtrauma.common.wound.*;
import com.swampd.superficialtrauma.network.packet.TimingQteStartS2CPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.swampd.superficialtrauma.common.config.BalanceConfig.*;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public class BalanceConfigGameTests {
    /** Synchronous test-only changes; never save them to the user's config and always restore in finally. */
    private static final class Settings implements AutoCloseable {
        private final Map<ModConfigSpec.DoubleValue, Double> previous = new LinkedHashMap<>();
        void set(ModConfigSpec.DoubleValue setting, double value) {
            previous.putIfAbsent(setting, setting.get());
            setting.set(value);
            SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
        }
        @Override public void close() {
            previous.forEach(ModConfigSpec.DoubleValue::set);
            SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
        }
    }

    @GameTest(template = "migration_empty")
    public static void actualCgmDamageIsUnchangedButTraumaAndPainAreScaled(GameTestHelper helper) throws Exception {
        helper.assertTrue(SPEC.isLoaded(), "Balance SERVER spec must be loaded by FML");
        if (!ModList.get().isLoaded("cgm")) { helper.succeed(); return; }
        var baseline = SeriousTraumaGameTests.victim(helper);
        float raw = new SeriousTraumaGameTests.CgmShots(helper, baseline, "cgm:machine_pistol").fire(1.1);
        try (var settings = new Settings()) {
            settings.set(TRAUMA, 2); settings.set(TRAUMATIC_PAIN, .5); settings.set(DAMAGE_WINDOW_SECONDS, 60);
            var patient = SeriousTraumaGameTests.victim(helper);
            float health = patient.getHealth();
            float tuned = new SeriousTraumaGameTests.CgmShots(helper, patient, "cgm:machine_pistol").fire(1.1);
            var state = BodyStateCapability.get(patient).orElseThrow();
            var wound = state.wounds().getFirst();
            helper.assertTrue(Math.abs(raw - tuned) < .001 && Math.abs(health - patient.getHealth() - raw) < .001,
                    "Trauma multiplier must never multiply vanilla/CGM HP damage");
            helper.assertTrue(Math.abs(wound.accumulatedDamage() - raw) < .001, "Forensic damage stays raw");
            helper.assertTrue(Math.abs(state.basePain() - raw * .5) < .001, "Pain scaled independently once");
            helper.assertTrue(wound.severity() == WoundInstance.gunshotSeverityFor(wound.type(), raw, false, false),
                    "Real CGM event must use configured severity exactly once");
            helper.assertTrue(wound.windowEndGameTime() - wound.createdGameTime() == 1200, "New wound uses configured window");
        }
        helper.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void realProjectilesUseEveryPowerAndKeepVanillaDamage(GameTestHelper helper) throws Exception {
        try (var settings = new Settings()) {
            settings.set(ARROW_POWER, 7); settings.set(TRIDENT_POWER, 9); settings.set(OTHER_PROJECTILE_POWER, 11);
            settings.set(TRAUMA, 2);
            var patient = SeriousTraumaGameTests.victim(helper);
            patient.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            var arrow = new Arrow(EntityType.ARROW, helper.getLevel());
            arrow.moveTo(patient.position().add(0, 1.1, .3));
            var source = patient.damageSources().arrow(arrow, null);
            helper.assertTrue(ArmorPenetration.projectilePower(source) == 7, "Arrow setting consumed");
            helper.assertTrue(ArmorPenetration.projectilePower(patient.damageSources().trident(
                    new ThrownTrident(EntityType.TRIDENT, helper.getLevel()), null)) == 9, "Trident setting consumed");
            helper.assertTrue(ArmorPenetration.projectilePower(patient.damageSources().generic()) == 11, "Fallback setting consumed");
            NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(arrow, new EntityHitResult(patient, arrow.position())));
            float health = patient.getHealth();
            patient.hurt(source, 8);
            var body = BodyStateCapability.get(patient).orElseThrow();
            helper.assertTrue(body.wounds().getFirst().type() == WoundType.PUNCTURE, "P7 arrow now penetrates iron R6");
            helper.assertTrue(Math.abs(health - patient.getHealth() - body.lastFinalDamage()) < .001,
                    "ST severity tuning must not alter HP");
        }
        helper.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void zeroDownedLossCannotLeakIntoHpAndRealTickUsesMaximumHealth(GameTestHelper helper) throws Exception {
        try (var settings = new Settings()) {
            settings.set(DOWNED_DAMAGE, 0);
            var patient = SeriousTraumaGameTests.victim(helper);
            var body = BodyStateCapability.get(patient).orElseThrow();
            long now = helper.getLevel().getGameTime();
            patient.setHealth(100);
            body.incapacitate(CollapseReason.TRAUMATIC_SHOCK, now);
            long deadline = body.downedDangerRemainingTicks(now);
            BloodLossDamage.apply(patient, 10);
            helper.assertTrue(patient.getHealth() == 100 && body.downedDangerRemainingTicks(now) == deadline,
                    "Zero countdown loss cannot leak bleeding into HP");
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(patient));
            helper.assertTrue(body.lifeState() == BodyLifeState.INCAPACITATED,
                    "Real tick must not use legacy >5 gate when max HP is 1000");
            patient.setHealth(251);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(patient));
            helper.assertTrue(body.lifeState() == BodyLifeState.AWAKENING, "Real tick uses max-health ratio gate");
        }
        helper.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void configuredQteDurationSurvivesNetworkAndLatencyValidation(GameTestHelper helper) {
        try (var settings = new Settings()) {
            settings.set(QTE_SWEEP_SECONDS, 7);
            var definition = MedicalTimingQte.definition();
            var snapshot = new TimingQteSnapshot(17, 10, definition.sweepDurationTicks(), .3F, .4F, .6F);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                var packet = new TimingQteStartS2CPacket(snapshot, definition.leadInTicks());
                TimingQteStartS2CPacket.STREAM_CODEC.encode(buffer, packet);
                var copy = TimingQteStartS2CPacket.STREAM_CODEC.decode(buffer);
                helper.assertTrue(copy.snapshot().sweepDurationTicks() == 140, "Configured sweep must reach client unchanged");
                var window = new TimingQteServerWindow(copy.snapshot(), definition.leadInTicks(), 8, 0);
                window.ready(100_000_000L);
                float elapsed = 49;
                helper.assertTrue(window.accepts(elapsed, 100_000_000L + (long) (10 + elapsed) * 50_000_000L),
                        "Long configured QTE must not expire at old 1.3 second deadline");
                helper.assertTrue(copy.snapshot().classifyPress(elapsed) == TimingQteResult.PERFECT,
                        "Client/server scoring uses same configured sweep");
            } finally { buffer.release(); }
        }
        helper.succeed();
    }
}
