package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.body.*;
import com.swampd.superficialtrauma.common.config.TaczConfig;
import com.swampd.superficialtrauma.common.damage.*;
import com.swampd.superficialtrauma.common.forensics.WeaponNameSnapshot;
import com.swampd.superficialtrauma.common.wound.WoundType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.*;

import java.util.*;
import java.util.function.Consumer;

/** Exercises the installed TACZ projectile AND its real blast search/cover/damage, not synthetic hurt(). */
@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public class TaczExplosiveGameTests {
    private static boolean skip(GameTestHelper h) {
        if (ModList.get().isLoaded("tacz")) return false;
        h.succeed(); return true;
    }
    private static BodyState body(ServerPlayer player) { return BodyStateCapability.get(player).orElseThrow(); }
    private static void closeEnough(GameTestHelper h, float actual, float expected, String message) {
        h.assertTrue(Math.abs(actual - expected) < .003F, message + ": " + actual + " vs " + expected);
    }
    private static void oneExplosion(GameTestHelper h, ServerPlayer player) {
        var state = body(player);
        h.assertTrue(state.wounds().size() == 1 && state.wounds().getFirst().type() == WoundType.EXPLOSION,
                "Exactly one explosion wound, no gunshot/blunt wound");
        closeEnough(h, state.wounds().getFirst().accumulatedDamage(), state.lastFinalDamage(), "Wound must contain entire final impact");
        h.assertTrue(state.seriousTrauma().damage(GunshotRegion.HEAD) == 0
                && state.seriousTrauma().damage(GunshotRegion.CHEST) == 0, "Blast cannot inflate bullet region pools");
    }
    private static void freshDowning(GameTestHelper h, ServerPlayer player) {
        var state = body(player);
        var reference = new BodyState();
        long time = h.getLevel().getGameTime();
        reference.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, time);
        h.assertTrue(state.lifeState() == reference.lifeState() && !player.isDeadOrDying() && player.getHealth() > 0,
                "One explosive impact must down player, not immediately cause arrest/brain death");
        h.assertTrue(state.downedDangerRemainingTicks(time) == reference.downedDangerRemainingTicks(time),
                "Same rocket blast must not shorten the new downed timer");
    }

    @GameTest(template = "migration_empty")
    public static void lethalRpgAnd40mmAreOneImpact(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        for (String id : List.of("tacz:rpg7", "tacz:m320")) {
            for (float health : new float[]{20, 2}) try (var f = new Fixture(h)) {
                var p = f.player(); p.setHealth(health);
                var gun = new TaczCompatibilityGameTests.Shots(h, p, id);
                gun.weapon.set(DataComponents.CUSTOM_NAME, Component.literal("Launcher name snapshot"));
                int[] nativeBlast = {0};
                Consumer<LivingIncomingDamageEvent> observer = e -> {
                    if (e.getEntity() == p && e.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                        nativeBlast[0]++;
                        h.assertTrue(body(p).canAct(), "Direct hit must not transition ST before native blast");
                    }
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, observer);
                try { gun.fire(1.1, 0); }
                finally { NeoForge.EVENT_BUS.unregister(observer); }
                h.assertTrue(nativeBlast[0] == 1, "Real TACZ blast must find the registered direct victim");
                h.assertTrue(body(p).lastFinalDamage() > 30, "Total must contain direct plus real blast damage, even overkill");
                oneExplosion(h, p); freshDowning(h, p);
                var evidence = body(p).downingHitRecord().orElseThrow();
                h.assertTrue(evidence.damageKind() == DamageKind.EXPLOSION && evidence.weaponId().equals(id), "Explosion forensics retains launcher identity");
                closeEnough(h, evidence.finalDamage(), body(p).lastFinalDamage(), "Forensics includes all final damage");
                h.assertTrue(WeaponNameSnapshot.restore(evidence.weaponDisplayNameJson(), p.registryAccess()).orElseThrow()
                        .getString().equals("Launcher name snapshot"), "Explosion retains renamed launcher");
            }
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void nativeArmorAbsorptionAndHpAreNotReapplied(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        for (String id : List.of("tacz:rpg7", "tacz:m320")) {
            for (float ap : new float[]{0, .5F, 1}) try (var f = new Fixture(h)) {
                var p = f.player();
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                p.getItemBySlot(EquipmentSlot.CHEST).enchant(h.getLevel().registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BLAST_PROTECTION), 4);
                p.getAttribute(Attributes.ARMOR).setBaseValue(8);
                p.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(3);
                p.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(500);
                p.setAbsorptionAmount(5);
                float lost = new TaczCompatibilityGameTests.Shots(h, p, id).fire(1.1, ap);
                h.assertTrue(lost > 10 && body(p).canAct(), "Healthy control survives actual mitigated blast");
                closeEnough(h, body(p).lastFinalDamage(), lost, "ST sum equals actual HP lost after native armor/absorption");
                oneExplosion(h, p);
            }
        }
        try (var f = new Fixture(h)) {
            var p = f.player();
            p.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(500); p.setAbsorptionAmount(500);
            closeEnough(h, new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7").fire(1.1, 0), 0, "Fully absorbed rocket cannot damage HP");
            h.assertTrue(body(p).wounds().isEmpty() && body(p).canAct(), "Fully absorbed rocket creates no trauma/downing");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void headImpactDoesNotBecomeFatalHeadBullet(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        try (var f = new Fixture(h)) {
            var p = f.player(); p.setHealth(20);
            new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7").fire(1.65, 0);
            oneExplosion(h, p); freshDowning(h, p);
            var record = body(p).downingHitRecord().orElseThrow();
            h.assertTrue(!record.isBullet() && !record.fatalBrainInjury()
                    && body(p).seriousTrauma().conditions().isEmpty(), "Launcher blast cannot apply bullet-only serious trauma");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void collateralAndSeparateBlastKeepTheirOwnDamage(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        try (var f = new Fixture(h)) {
            var direct = f.player(); var nearby = f.player();
            nearby.moveTo(nearby.position().add(1, 0, 0));
            float initial = nearby.getHealth();
            new TaczCompatibilityGameTests.Shots(h, direct, "tacz:rpg7").fire(1.1, 0);
            oneExplosion(h, direct); oneExplosion(h, nearby);
            closeEnough(h, body(nearby).lastFinalDamage(), initial - nearby.getHealth(), "Collateral must contain only its own blast damage");
            h.assertTrue(body(direct).lastFinalDamage() > body(nearby).lastFinalDamage(), "Direct and collateral cannot share a batch");
        }
        try (var f = new Fixture(h)) {
            var p = f.player(); p.setHealth(20);
            var gun = new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7");
            // Detonate without onHitEntity (e.g. a wall/timed blast): no direct impact batch exists.
            f.blast(gun.projectile(0), gun.shooter, p.position().add(0, 1.1, .25));
            oneExplosion(h, p); freshDowning(h, p);
            h.assertTrue(body(p).downingHitRecord().orElseThrow().weaponId().equals("tacz:rpg7"), "Blast-only hit retains metadata");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void alreadyDownedAndSecondRocketRemainRealFollowupHits(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        float total;
        try (var f = new Fixture(h)) {
            var p = f.player();
            total = new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7").fire(1.1, 0);
        }
        try (var f = new Fixture(h)) {
            var p = f.player(); var state = body(p); long now = h.getLevel().getGameTime();
            state.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, now); p.setHealth(1);
            var reference = new BodyState(); reference.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, now);
            reference.applyDownedDamage(total, now);
            new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7").fire(1.1, 0);
            h.assertTrue(state.lifeState() == reference.lifeState() && state.downedDangerRemainingTicks(now) == reference.downedDangerRemainingTicks(now),
                    "Already-downed rocket is one genuine full followup hit, not two phase transitions");
            h.assertTrue(state.wounds().isEmpty(), "Already downed targets keep existing no-new-wound rule");
        }
        try (var f = new Fixture(h)) {
            var p = f.player(); p.setHealth(20);
            var gun = new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7");
            gun.fire(1.1, 0); freshDowning(h, p);
            var frozen = body(p).downingHitRecord().orElseThrow();
            gun.fire(1.1, 0); // Different projectile, same shooter/tick.
            h.assertTrue(body(p).lifeState() == BodyLifeState.CARDIAC_ARREST, "A second rocket is not swallowed by the first impact");
            h.assertTrue(body(p).downingHitRecord().orElseThrow().equals(frozen), "Second rocket does not rewrite downing evidence");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void canceledBlastFlushesDirectAndDoesNotLeakScope(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var old = TaczConfig.GUN_OVERRIDES.get();
        try {
            for (String category : List.of("NONE", "EXPLOSIVE")) {
                TaczConfig.GUN_OVERRIDES.set(List.of("tacz:rpg7=" + category));
                TaczConfig.SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
                try (var f = new Fixture(h)) {
                    var p = f.player(); p.setHealth(20);
                    var gun = new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7");
                    Entity rocket = gun.projectile(0);
                    Consumer<ExplosionEvent.Start> cancel = e -> {
                        if (e.getExplosion().getDirectSourceEntity() == rocket) e.setCanceled(true);
                    };
                    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ExplosionEvent.Start.class, cancel);
                    try { gun.impact(rocket, 1.1); }
                    finally { NeoForge.EVENT_BUS.unregister(cancel); }
                    closeEnough(h, body(p).lastFinalDamage(), 20, "Canceled blast leaves only native direct damage");
                    freshDowning(h, p);
                    if (category.equals("EXPLOSIVE")) oneExplosion(h, p);
                    else h.assertTrue(body(p).wounds().isEmpty(), "NONE still suppresses direct-only wound when blast was canceled");
                }
            }
        } finally {
            TaczConfig.GUN_OVERRIDES.set(old);
            TaczConfig.SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
        }
        try (var f = new Fixture(h)) {
            var p = f.player();
            new TaczCompatibilityGameTests.Shots(h, p, "tacz:glock_17").fire(.1, .5F);
            h.assertTrue(body(p).wounds().getFirst().type() == WoundType.GUNSHOT_LOW_VELOCITY,
                    "Canceled explosion batch must not capture the next ordinary bullet");
        }
        h.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void legacyNoneAndUnknownExplosiveStillMergeRealBlast(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var old = TaczConfig.GUN_OVERRIDES.get();
        try {
            for (String category : List.of("NONE", "LOW_VELOCITY", "EXPLOSIVE")) {
                TaczConfig.GUN_OVERRIDES.set(List.of("tacz:rpg7=" + category));
                TaczConfig.SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
                try (var f = new Fixture(h)) {
                    var p = f.player(); p.setHealth(20);
                    new TaczCompatibilityGameTests.Shots(h, p, "tacz:rpg7").fire(1.1, 0);
                    oneExplosion(h, p); freshDowning(h, p);
                }
            }
        } finally {
            TaczConfig.GUN_OVERRIDES.set(old);
            TaczConfig.SPEC.resetCaches(ModConfigSpec.RestartType.WORLD);
        }
        h.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final List<ServerPlayer> players = new ArrayList<>();
        Fixture(GameTestHelper helper) { this.helper = helper; }
        ServerPlayer player() throws Exception {
            var player = SeriousTraumaGameTests.victim(helper);
            // Without registration, native explosion queries silently miss FakePlayers.
            helper.getLevel().addNewPlayer(player);
            players.add(player);
            return player;
        }
        void blast(Entity projectile, Entity owner, Vec3 point) throws Exception {
            Class.forName("com.tacz.guns.util.ExplodeUtil").getMethod("createExplosion", Entity.class, Entity.class,
                    float.class, float.class, boolean.class, boolean.class, Vec3.class)
                    .invoke(null, owner, projectile, 120F, 3F, true, false, point);
        }
        @Override public void close() { players.forEach(Entity::discard); }
    }
}
