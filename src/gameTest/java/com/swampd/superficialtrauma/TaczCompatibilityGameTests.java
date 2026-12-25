package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.body.*;
import com.swampd.superficialtrauma.common.compat.*;
import com.swampd.superficialtrauma.common.config.TaczConfig;
import com.swampd.superficialtrauma.common.damage.*;
import com.swampd.superficialtrauma.common.forensics.WeaponNameSnapshot;
import com.swampd.superficialtrauma.common.wound.WoundType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public class TaczCompatibilityGameTests {
    private static boolean skip(GameTestHelper h) {
        if (ModList.get().isLoaded("tacz")) return false;
        h.succeed(); return true;
    }
    @GameTest(template = "migration_empty")
    public static void actualSplitDamageAndRegions(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var p = SeriousTraumaGameTests.victim(h);
        var state = BodyStateCapability.get(p).orElseThrow();
        var gun = new Shots(h, p, "tacz:glock_17");
        float head = gun.fire(1.65, .5F), chest = gun.fire(1.1, .5F), foot = gun.fire(.1, .5F);
        h.assertTrue(head > 0 && chest > 0 && foot > 0, "Real TACZ impacts must damage health");
        h.assertTrue(Math.abs(state.seriousTrauma().damage(GunshotRegion.HEAD) - head) < .002F, "Both head damage portions must merge exactly once");
        h.assertTrue(Math.abs(state.seriousTrauma().damage(GunshotRegion.CHEST) - chest) < .002F, "Feet must not inflate chest pool");
        h.assertTrue(state.wounds().size() == 1 && state.wounds().getFirst().type() == WoundType.GUNSHOT_LOW_VELOCITY, "9mm creates one low-velocity wound");
        h.assertTrue(Math.abs(state.wounds().getFirst().accumulatedDamage() - head - chest - foot) < .002F, "Wound damage must equal total actual HP loss");
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void actualArmorAbsorptionAndNonfatalLowHealth(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        for (float ap : new float[]{0, .5F, 1}) {
            var p = SeriousTraumaGameTests.victim(h);
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            p.getAttribute(Attributes.ARMOR).setBaseValue(8);
            p.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(3);
            p.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(100);
            p.setAbsorptionAmount(2);
            float damage = new Shots(h, p, "tacz:glock_17").fire(1.1, ap);
            var state = BodyStateCapability.get(p).orElseThrow();
            h.assertTrue(Math.abs(damage - state.lastFinalDamage()) < .002F, "Merged final damage must respect armor+absorption for AP=" + ap);
            h.assertTrue(state.seriousTrauma().damage(GunshotRegion.CHEST) == 0, "ST blocked chest hits cannot cause chest serious trauma");
        }
        var protectedPlayer = SeriousTraumaGameTests.victim(h);
        protectedPlayer.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(100);
        protectedPlayer.setAbsorptionAmount(100);
        new Shots(h, protectedPlayer, "tacz:glock_17").fire(1.1, .5F);
        h.assertTrue(BodyStateCapability.get(protectedPlayer).orElseThrow().wounds().isEmpty(), "Fully absorbed hit creates no wound");
        var low = SeriousTraumaGameTests.victim(h);
        low.setHealth(2);
        var lowGun = new Shots(h, low, "tacz:glock_17");
        lowGun.damageScale = .2F;
        float lowDamage = lowGun.fire(.1, .5F);
        h.assertTrue(lowDamage > 0 && lowDamage < 2 && BodyStateCapability.get(low).orElseThrow().canAct(), "Nonfatal split hit must not test lethality against already reduced HP");
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void actualLethalHitIsNotTwoDownedHits(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        for (float ap : new float[]{0, .5F, 1}) {
            var p = SeriousTraumaGameTests.victim(h);
            p.setHealth(2);
            var gun = new Shots(h, p, "tacz:glock_17");
            gun.weapon.set(DataComponents.CUSTOM_NAME, Component.literal("Renamed TACZ gun"));
            gun.fire(1.1, ap);
            var state = BodyStateCapability.get(p).orElseThrow();
            var hit = state.downingHitRecord().orElseThrow();
            h.assertTrue(!p.isDeadOrDying() && p.getHealth() > 0 && !state.canAct(), "Native lethal split must enter ST downed state");
            h.assertTrue(hit.bulletLocation() == BulletHitLocation.CHEST && hit.isBullet(), "Capture upright location before transition");
            h.assertTrue(!state.wounds().isEmpty(), "Lethal split still creates wound");
            var reference = new BodyState();
            reference.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, h.getLevel().getGameTime());
            h.assertTrue(state.downedDangerRemainingTicks(h.getLevel().getGameTime()) == reference.downedDangerRemainingTicks(h.getLevel().getGameTime()),
                    "The second portion of one lethal bullet must not shorten the new downed countdown");
            h.assertTrue(WeaponNameSnapshot.restore(hit.weaponDisplayNameJson(), p.registryAccess()).orElseThrow().getString().equals("Renamed TACZ gun"), "Forensics must retain projectile's display name");
        }
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void downingShotgunAndDischargeIsolation(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var p = SeriousTraumaGameTests.victim(h); p.setHealth(2);
        var gun = new Shots(h, p, "tacz:m870"); gun.pellets = 9;
        gun.beginDischarge();
        gun.fire(1.1, .25F); gun.fire(1.65, .25F); gun.fire(.1, .25F);
        // Same shooter, same tick, but a DIFFERENT trigger pull: not part of original evidence.
        gun.beginDischarge(); gun.fire(1.65, .25F);
        ShotgunVolleyAggregator.finishDowningVolley(p);
        var hit = BodyStateCapability.get(p).orElseThrow().downingHitRecord().orElseThrow();
        h.assertTrue(hit.bulletLocation() == BulletHitLocation.HEAD && Math.abs(hit.headFinalDamage() - 4) < .002,
                "Head priority must include original volley only, not another discharge in the same tick");
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void downingHeadAndHorizontalPose(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        for (boolean head : new boolean[]{true, false}) {
            var p = SeriousTraumaGameTests.victim(h); p.setHealth(2);
            if (!head) p.setPose(Pose.SWIMMING);
            new Shots(h, p, "tacz:glock_17").fire(head ? 1.65 : .3, .5F);
            var state = BodyStateCapability.get(p).orElseThrow();
            var hit = state.downingHitRecord().orElseThrow();
            h.assertTrue(hit.bulletLocation() == (head ? BulletHitLocation.HEAD : BulletHitLocation.UNKNOWN), "Unsupported pose cannot invent head evidence");
            h.assertTrue(state.seriousTrauma().conditions().contains(SeriousTraumaState.Condition.CONCUSSION) == head,
                    "Penetrating downing head hit >5 must retain concussion; horizontal poses must not");
            h.assertTrue(hit.equals(DowningHitRecord.deserializeNBT(hit.serializeNBT())), "TACZ evidence must persist");
        }
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void canceledImpactAndScopeCleanup(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var p = SeriousTraumaGameTests.victim(h);
        @SuppressWarnings("unchecked")
        Class<Event> type = (Class<Event>) (Class<?>) Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre").asSubclass(Event.class);
        var victim = type.getMethod("getHurtEntity");
        java.util.function.Consumer<Event> cancel = e -> {
            try { if (victim.invoke(e) == p) ((ICancellableEvent) e).setCanceled(true); }
            catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, type, cancel);
        try {
            h.assertTrue(new Shots(h, p, "tacz:glock_17").fire(1.65, .5F) == 0, "Canceled TACZ pre-hit must not damage player");
            h.assertTrue(BodyStateCapability.get(p).orElseThrow().wounds().isEmpty(), "Canceled impact must leave no wound");
        } finally { NeoForge.EVENT_BUS.unregister(cancel); }
        new Shots(h, p, "tacz:glock_17").fire(.1, .5F);
        h.assertTrue(BodyStateCapability.get(p).orElseThrow().seriousTrauma().damage(GunshotRegion.HEAD) == 0,
                "Canceled head scope must not leak into the next foot hit");
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void actualShotgunMixedLocations(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var p = SeriousTraumaGameTests.victim(h);
        var gun = new Shots(h, p, "tacz:m870");
        gun.pellets = 9;
        gun.beginDischarge();
        float head = gun.fire(1.65, .25F), chest = gun.fire(1.1, .25F);
        for (int i = 0; i < 7; i++) gun.fire(.1, .25F);
        var state = BodyStateCapability.get(p).orElseThrow();
        ShotgunVolleyAggregator.resolveReady(p, state, h.getLevel().getGameTime() + 2);
        h.assertTrue(state.wounds().size() == 1 && state.wounds().getFirst().type() == WoundType.GUNSHOT_SHOTGUN, "Nine real split pellets create one shotgun wound");
        h.assertTrue(Math.abs(state.seriousTrauma().damage(GunshotRegion.HEAD) - head) < .002F
                && Math.abs(state.seriousTrauma().damage(GunshotRegion.CHEST) - chest) < .002F, "Shotgun region pools include only corresponding pellets");
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void actualMappingOverridesAndUnknownFallback(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var old = TaczConfig.GUN_OVERRIDES.get();
        try {
            for (String category : List.of("LOW_VELOCITY", "HIGH_VELOCITY", "NONE")) {
                TaczConfig.GUN_OVERRIDES.set(List.of("tacz:glock_17=" + category));
                TaczConfig.SPEC.resetCaches(net.neoforged.neoforge.common.ModConfigSpec.RestartType.WORLD);
                var p = SeriousTraumaGameTests.victim(h);
                float d = new Shots(h, p, "tacz:glock_17").fire(1.1, .5F);
                var state = BodyStateCapability.get(p).orElseThrow();
                h.assertTrue(d > 0, "NONE cannot cancel vanilla HP damage");
                if (category.equals("NONE")) h.assertTrue(state.wounds().isEmpty(), "NONE suppresses ST impact wounds");
                else h.assertTrue(state.wounds().getFirst().type() == (category.equals("LOW_VELOCITY") ? WoundType.GUNSHOT_LOW_VELOCITY : WoundType.GUNSHOT_HIGH_VELOCITY), "Gun override takes priority");
            }
        } finally {
            TaczConfig.GUN_OVERRIDES.set(old);
            TaczConfig.SPEC.resetCaches(net.neoforged.neoforge.common.ModConfigSpec.RestartType.WORLD);
        }
        var p = SeriousTraumaGameTests.victim(h);
        var unknown = new Shots(h, p, "tacz:glock_17");
        unknown.ammoOverride = ResourceLocation.parse("st_test:third_party_ammo");
        unknown.fire(1.1, .5F);
        h.assertTrue(BodyStateCapability.get(p).orElseThrow().wounds().getFirst().type() == WoundType.GUNSHOT_LOW_VELOCITY, "Unknown cartridge defaults to low velocity");
        h.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void serverCancelsDownedGunActions(GameTestHelper h) throws Exception {
        if (skip(h)) return;
        var p = SeriousTraumaGameTests.victim(h);
        var gun = new Shots(h, p, "tacz:glock_17");
        var body = BodyStateCapability.get(p).orElseThrow();
        for (String name : List.of("GunShootEvent", "GunFireEvent", "GunReloadEvent", "GunMeleeEvent")) {
            h.assertTrue(!gun.post(name, p).isCanceled(), "Conscious gun action must be allowed: " + name);
        }
        body.incapacitateFromLastDamage(CollapseReason.HEMORRHAGIC_SHOCK, h.getLevel().getGameTime());
        for (String name : List.of("GunShootEvent", "GunFireEvent", "GunReloadEvent", "GunMeleeEvent"))
            h.assertTrue(gun.post(name, p).isCanceled(), "Server must reject downed gun action: " + name);
        h.assertTrue(CgmGunDetector.isGun(gun.weapon), "TACZ gun use must not accidentally open corpse looting");
        var info = TaczItemInfo.inspect(gun.weapon).orElseThrow();
        h.assertTrue(info.ammoId().equals("tacz:9mm") && info.gunId().equals("tacz:glock_17"), "Admin inspection reports pack IDs, not base item IDs");
        h.succeed();
    }

    static final class Shots {
        final Level level;
        final ServerPlayer patient;
        final LivingEntity shooter;
        final ItemStack weapon;
        final Object gunData, bulletData;
        final ResourceLocation gunId, ammoId;
        final Class<?> bulletClass;
        final java.lang.reflect.Constructor<?> constructor, resultConstructor, hitConstructor;
        final java.lang.reflect.Method onHit;
        ResourceLocation ammoOverride;
        float damageScale = 1;
        int pellets = 1;
        Shots(GameTestHelper helper, ServerPlayer patient, String id) throws Exception {
            this(helper.getLevel(), patient, id);
        }
        Shots(Level level, ServerPlayer patient, String id) throws Exception {
            this.level = level; this.patient = patient; gunId = ResourceLocation.parse(id);
            shooter = EntityType.ZOMBIE.create(level);
            shooter.moveTo(patient.position().add(0, 0, 2));
            weapon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tacz:modern_kinetic_gun")));
            var iGun = Class.forName("com.tacz.guns.api.item.IGun");
            iGun.getMethod("setGunId", ItemStack.class, ResourceLocation.class).invoke(weapon.getItem(), weapon, gunId);
            Object index = ((Optional<?>) Class.forName("com.tacz.guns.api.TimelessAPI")
                    .getMethod("getCommonGunIndex", ResourceLocation.class).invoke(null, gunId)).orElseThrow();
            gunData = index.getClass().getMethod("getGunData").invoke(index);
            bulletData = index.getClass().getMethod("getBulletData").invoke(index);
            ammoId = (ResourceLocation) gunData.getClass().getMethod("getAmmoId").invoke(gunData);
            var operatorType = Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Object operator = operatorType.getMethod("fromLivingEntity", LivingEntity.class).invoke(null, shooter);
            operatorType.getMethod("initialData").invoke(operator);
            var cacheType = Class.forName("com.tacz.guns.resource.modifier.AttachmentCacheProperty");
            Object cache = cacheType.getConstructor().newInstance();
            cacheType.getMethod("eval", ItemStack.class, gunData.getClass()).invoke(cache, weapon, gunData);
            operatorType.getMethod("updateCacheProperty", cacheType).invoke(operator, cache);
            bulletClass = Class.forName("com.tacz.guns.entity.EntityKineticBullet");
            constructor = bulletClass.getConstructor(Level.class, LivingEntity.class, ItemStack.class,
                    ResourceLocation.class, ResourceLocation.class, boolean.class, gunData.getClass(), bulletData.getClass());
            var resultType = Class.forName("com.tacz.guns.entity.EntityKineticBullet$EntityResult");
            resultConstructor = resultType.getConstructor(Entity.class, Vec3.class, boolean.class);
            var hitType = Class.forName("com.tacz.guns.util.TacHitResult");
            hitConstructor = hitType.getConstructor(resultType);
            onHit = bulletClass.getDeclaredMethod("onHitEntity", hitType, Vec3.class, Vec3.class);
            onHit.setAccessible(true);
        }
        ICancellableEvent post(String name, LivingEntity actor) throws Exception {
            var type = Class.forName("com.tacz.guns.api.event.common." + name);
            var event = (Event) type.getConstructor(LivingEntity.class, ItemStack.class, LogicalSide.class)
                    .newInstance(actor, weapon, LogicalSide.SERVER);
            NeoForge.EVENT_BUS.post(event);
            return (ICancellableEvent) event;
        }
        void beginDischarge() throws Exception { post("GunFireEvent", shooter); }
        float fire(double height, float ap) throws Exception {
            return impact(projectile(ap), height);
        }
        Entity projectile(float ap) throws Exception {
            Object bullet = constructor.newInstance(level, shooter, weapon, ammoId, gunId, false, gunData, bulletData);
            if (!(bullet instanceof TaczBulletMetadata)) throw new AssertionError("Optional TACZ mixin must apply to real projectile");
            var armorIgnore = bulletClass.getDeclaredField("armorIgnore"); armorIgnore.setAccessible(true); armorIgnore.setFloat(bullet, ap);
            if (ammoOverride != null) {
                var field = bulletClass.getDeclaredField("ammoId"); field.setAccessible(true); field.set(bullet, ammoOverride);
            }
            bulletClass.getMethod("setShotDamageMultiplier", float.class).invoke(bullet, damageScale);
            if (pellets > 1) bulletClass.getMethod("applyShotgunDamageSpread", int.class).invoke(bullet, pellets);
            // Leave native blast damage/cover intact, but don't destroy neighboring GameTest structures.
            var destruction = bulletClass.getDeclaredField("explosionDestroyBlock");
            destruction.setAccessible(true); destruction.setBoolean(bullet, false);
            return (Entity) bullet;
        }
        float impact(Entity bullet, double height) throws Exception {
            Vec3 point = patient.position().add(0, height, .25);
            Object result = resultConstructor.newInstance(patient, point, false);
            Object hit = hitConstructor.newInstance(result);
            patient.invulnerableTime = 0;
            float before = patient.getHealth();
            onHit.invoke(bullet, hit, shooter.position().add(0, height, 0), point.add(0, 0, -1));
            return before - patient.getHealth();
        }
    }
}
