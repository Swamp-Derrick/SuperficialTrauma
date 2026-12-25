package com.swampd.superficialtrauma.common.body;

import com.swampd.superficialtrauma.SuperficialTrauma;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

/** Attack selection only. A player on the ground can still be hurt by an arrow, explosion or other collateral damage. */
@EventBusSubscriber(modid = SuperficialTrauma.MOD_ID)
public final class DownedHostileTargeting {
    private DownedHostileTargeting() {}

    public static boolean isDownedPlayer(@Nullable Entity target) {
        return target instanceof ServerPlayer player && player.hasData(BodyStateCapability.INSTANCE)
                && !player.getData(BodyStateCapability.INSTANCE).canAct();
    }

    public static boolean isHostile(@Nullable LivingEntity observer) {
        return observer instanceof Mob mob && (mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (isDownedPlayer(event.getNewAboutToBeSetTarget()) && isHostile(event.getEntity())) {
            // A rejected assignment should not clear an unrelated, still valid target.
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void beforeMobTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || !isHostile(mob)) return;

        // No search around players or mobs. Inspect only the references the mob already holds, before its AI runs.
        LivingEntity target = mob.getTarget();
        Brain<?> brain = mob.getBrain();
        LivingEntity remembered = brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                ? brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) : null;
        if (isDownedPlayer(target)) {
            // Retaliation goals may cache the victim independently and keep competing for the TARGET flag.
            for (var goal : mob.targetSelector.getAvailableGoals()) {
                if (goal.isRunning() && goal.getGoal() instanceof TargetGoal) goal.stop();
            }
            mob.setTarget(null);
            if (mob.getLastHurtByMob() == target) mob.setLastHurtByMob(null);
            mob.getNavigation().stop();
            clearPursuit(brain, target);

            // SwellGoal caches its victim instead of consulting getTarget(); leave externally ignited fuses alone.
            if (mob instanceof Creeper creeper && !creeper.isIgnited()) {
                for (var goal : creeper.goalSelector.getAvailableGoals()) {
                    if (goal.isRunning() && goal.getGoal() instanceof SwellGoal) goal.stop();
                }
                creeper.setSwellDir(-1);
            }
        }
        if (isDownedPlayer(remembered)) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            if (remembered != target) {
                clearPursuit(brain, remembered);
                if (target == null) mob.getNavigation().stop();
            }
        }
        if (mob instanceof Warden warden) {
            // Roaring promotes its private target directly into ATTACK_TARGET, bypassing StartAttacking.
            LivingEntity roarTarget = brain.getMemory(MemoryModuleType.ROAR_TARGET).orElse(null);
            if (isDownedPlayer(roarTarget)) {
                brain.eraseMemory(MemoryModuleType.ROAR_TARGET);
                clearPursuit(brain, roarTarget);
            }
            // Only inspect already-angry suspects; do not alter incidental vibration or darkness effects.
            LivingEntity suspect;
            while (isDownedPlayer(suspect = warden.getEntityAngryAt().orElse(null))) warden.clearAnger(suspect);
        } else if (mob instanceof WitherBoss wither) {
            for (int head = 0; head < 3; head++) {
                int targetId = wither.getAlternativeTarget(head);
                if (targetId > 0 && isDownedPlayer(mob.level().getEntity(targetId))) wither.setAlternativeTarget(head, 0);
            }
        }
    }

    private static void clearPursuit(Brain<?> brain, LivingEntity target) {
        if (brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) && brain.getMemory(MemoryModuleType.WALK_TARGET)
                .filter(walk -> walk.getTarget() instanceof EntityTracker tracker && tracker.getEntity() == target).isPresent()) {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        if (brain.hasMemoryValue(MemoryModuleType.LOOK_TARGET) && brain.getMemory(MemoryModuleType.LOOK_TARGET)
                .filter(look -> look instanceof EntityTracker tracker && tracker.getEntity() == target).isPresent()) {
            brain.eraseMemory(MemoryModuleType.LOOK_TARGET);
        }
    }
}
