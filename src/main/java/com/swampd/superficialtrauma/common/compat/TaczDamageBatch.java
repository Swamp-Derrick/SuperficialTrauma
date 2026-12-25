package com.swampd.superficialtrauma.common.compat;

import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.damage.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.apache.commons.lang3.tuple.Pair;

/** Preserve native hurt calls; resolve ST once after a bullet's complete synchronous impact. */
public final class TaczDamageBatch {
    private static final ThreadLocal<Impact> IMPACT = new ThreadLocal<>();
    private static final ThreadLocal<Batch> ACTIVE = new ThreadLocal<>();
    private static final ClassValue<java.lang.reflect.Method> CORE = new ClassValue<>() {
        @Override protected java.lang.reflect.Method computeValue(Class<?> type) {
            try { return type.getMethod("core"); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported TACZ multipart API", e); }
        }
    };
    private TaczDamageBatch() { }
    public interface Scope extends AutoCloseable { @Override void close(); }
    private static final class Impact {
        final Entity bullet, target;
        final BulletHitLocation location;
        Batch explosiveBatch;
        Impact(Entity bullet, Entity target, BulletHitLocation location) {
            this.bullet = bullet; this.target = target; this.location = location;
        }
    }
    public static Scope impact(Entity bullet, EntityHitResult result) {
        Impact previous = IMPACT.get();
        Entity target = result.getEntity();
        float yaw = target instanceof net.minecraft.world.entity.LivingEntity living ? living.yBodyRot : target.getYRot();
        Impact impact = new Impact(bullet, target, GunshotHitLocations.classifyImpact(
                target.getBoundingBox(), yaw, target.getPose(), result.getLocation()));
        IMPACT.set(impact);
        return () -> {
            restore(IMPACT, previous);
            if (impact.explosiveBatch != null) impact.explosiveBatch.finish();
        };
    }
    public static Scope begin(Entity bullet, Object parts, Pair<DamageSource, DamageSource> sources) {
        Entity target;
        try { target = (Entity) CORE.get(parts.getClass()).invoke(parts); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Cannot resolve TACZ hit target", e); }
        if (!(target instanceof ServerPlayer player) || BodyStateCapability.get(player).isEmpty()) return () -> { };
        Impact hit = IMPACT.get();
        BulletHitLocation location = hit != null && hit.bullet == bullet && hit.target == player
                ? hit.location : BulletHitLocation.UNKNOWN;
        Batch previous = ACTIVE.get();
        Batch batch = new Batch(player, sources, location);
        // TACZ detonates immediately after tacAttackEntity, inside onHitEntity. Keep the
        // original target upright/alive until that blast has also passed native mitigation.
        boolean deferred = hit != null && hit.bullet == bullet && hit.explosiveBatch == null
                && bullet instanceof TaczBulletMetadata metadata && metadata.st$explosive();
        if (deferred) hit.explosiveBatch = batch;
        ACTIVE.set(batch);
        return () -> {
            restore(ACTIVE, previous);
            if (!deferred) batch.finish();
        };
    }
    private static <T> void restore(ThreadLocal<T> local, T previous) {
        if (previous == null) local.remove(); else local.set(previous);
    }
    /** Called after armor, enchantments and absorption, before ST's one-health downed clamp. */
    public static boolean capture(ServerPlayer player, DamageContainer resolved) {
        Batch batch = ACTIVE.get();
        DamageSource source = resolved.getSource();
        if (batch == null || batch.player != player || (source != batch.sources.getLeft()
                && source != batch.sources.getRight())) {
            Impact impact = IMPACT.get();
            // Do not merge by tick, shooter or weapon: two rockets, collateral victims,
            // canceled blasts and unrelated nested damage must remain separate impacts.
            if (impact == null || impact.explosiveBatch == null
                    || impact.explosiveBatch.player != player
                    || source.getDirectEntity() != impact.bullet || !source.is(DamageTypeTags.IS_EXPLOSION)) return false;
            batch = impact.explosiveBatch;
        }
        float damage = resolved.getNewDamage();
        if (!Float.isFinite(damage) || damage <= 0) return true;
        batch.damage += damage;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) batch.explosionSource = source;
        // Delay ONLY the ST state transition; vanilla performs all damage/absorption calls normally.
        // This stops the first portion killing the entity or making the second a downed follow-up hit.
        if (batch.damage >= batch.healthBefore || !BodyStateCapability.get(player).map(b -> b.canAct()).orElse(true))
            resolved.setNewDamage(DamageDowning.clampToPreserveLife(player.getHealth(), damage));
        return true;
    }
    private static final class Batch {
        final ServerPlayer player;
        final Pair<DamageSource, DamageSource> sources;
        final float healthBefore;
        final ArmorPenetration.Profile armor;
        final BulletHitLocation location;
        DamageSource explosionSource;
        float damage;
        Batch(ServerPlayer player, Pair<DamageSource, DamageSource> sources, BulletHitLocation location) {
            this.player = player; this.sources = sources; this.location = location;
            healthBefore = player.getHealth(); armor = ArmorPenetration.snapshot(player);
        }
        void finish() {
            if (damage > 0) DamageEvents.applyMergedGunHit(player,
                    explosionSource != null ? explosionSource : sources.getLeft(), damage,
                    healthBefore, armor, explosionSource != null ? BulletHitLocation.UNKNOWN : location);
        }
    }
}
