package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.body.BodyLifeState;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DownedHostileTargetingGameTests {
    @GameTest(template = "migration_empty")
    public static void hostileRetargetsPastDownedPlayer(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var patient = SeriousTraumaGameTests.victim(helper);
        var rescuer = SeriousTraumaGameTests.victim(helper);
        patient.setGameMode(GameType.SURVIVAL);
        rescuer.setGameMode(GameType.SURVIVAL);
        var zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(patient.position().add(1, 0, 0));
        rescuer.moveTo(patient.position().add(3, 0, 0));
        var candidates = List.of(patient, rescuer);
        var combat = TargetingConditions.forCombat().ignoreLineOfSight();
        var state = BodyStateCapability.get(patient).orElseThrow();

        helper.assertTrue(level.getNearestEntity(candidates, combat, zombie, zombie.getX(), zombie.getY(), zombie.getZ()) == patient,
                "The closer awake patient must initially be attackable");
        zombie.setTarget(patient);
        zombie.setLastHurtByMob(patient);
        state.forceCardiacRhythmForDebug(BodyLifeState.CARDIAC_ARREST, level.getGameTime());
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(zombie));
        helper.assertTrue(zombie.getTarget() == null && zombie.getLastHurtByMob() == null, "An existing pursuit must end before the next AI tick");
        helper.assertTrue(level.getNearestEntity(candidates, combat, zombie, zombie.getX(), zombie.getY(), zombie.getZ()) == rescuer,
                "A closer downed patient must not shield an eligible bystander");
        zombie.setTarget(rescuer);
        zombie.setTarget(patient);
        helper.assertTrue(zombie.getTarget() == rescuer, "A rejected direct assignment must preserve the awake target");
        helper.assertTrue(TargetingConditions.forNonCombat().ignoreLineOfSight().test(zombie, patient), "Noncombat visibility must not change");
        var wolf = EntityType.WOLF.create(level);
        wolf.setTarget(patient);
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(wolf));
        helper.assertTrue(wolf.getTarget() == patient, "Pet AI must not be rewritten");

        state.forceRecoverForDebug();
        zombie.setTarget(patient);
        helper.assertTrue(combat.test(zombie, patient) && zombie.getTarget() == patient, "Recovery must immediately restore eligibility");
        helper.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void brainAiReleasesDownedPlayer(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var hoglin = EntityType.HOGLIN.create(level);
        var patient = SeriousTraumaGameTests.victim(helper);
        patient.setGameMode(GameType.SURVIVAL);
        var brain = hoglin.getBrain();
        var state = BodyStateCapability.get(patient).orElseThrow();
        var behavior = StartAttacking.<Hoglin>create(mob -> Optional.of(patient));

        helper.assertTrue(behavior.tryStart(level, hoglin, 0) && hoglin.getTarget() == patient, "Brain behavior must initially acquire the patient");
        brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(patient, 1, 1));
        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(patient, true));
        state.forceCardiacRhythmForDebug(BodyLifeState.VENTRICULAR_FIBRILLATION, level.getGameTime());
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(hoglin));
        helper.assertTrue(hoglin.getTarget() == null && !brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)
                && !brain.hasMemoryValue(MemoryModuleType.LOOK_TARGET), "Brain attack, pursuit and look references must release the patient");
        helper.assertTrue(!behavior.tryStart(level, hoglin, 1) && hoglin.getTarget() == null, "Brain must not reacquire a downed victim");
        state.forceRecoverForDebug();
        helper.assertTrue(behavior.tryStart(level, hoglin, 2) && hoglin.getTarget() == patient, "Recovered player must be available to Brain AI again");
        helper.succeed();
    }

    @GameTest(template = "migration_empty")
    public static void specialTargetCachesDoNotKeepDownedPlayers(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var patient = SeriousTraumaGameTests.victim(helper);
        patient.setGameMode(GameType.SURVIVAL);
        var warden = EntityType.WARDEN.create(level);
        var dragon = EntityType.ENDER_DRAGON.create(level);
        var creeper = EntityType.CREEPER.create(level);
        var litCreeper = EntityType.CREEPER.create(level);
        warden.getBrain().setMemory(MemoryModuleType.ROAR_TARGET, patient);
        dragon.moveTo(patient.position().add(0, 5, 0));
        dragon.getPhaseManager().setPhase(EnderDragonPhase.STRAFE_PLAYER);
        dragon.getPhaseManager().getPhase(EnderDragonPhase.STRAFE_PLAYER).setTarget(patient);
        creeper.setTarget(patient);
        creeper.setSwellDir(1);
        litCreeper.setTarget(patient);
        litCreeper.setSwellDir(1);
        litCreeper.ignite();
        patient.getData(BodyStateCapability.INSTANCE).forceCardiacRhythmForDebug(BodyLifeState.CARDIAC_ARREST, level.getGameTime());
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(warden));
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(creeper));
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(litCreeper));
        dragon.getPhaseManager().getCurrentPhase().doServerTick();
        helper.assertTrue(!warden.getBrain().hasMemoryValue(MemoryModuleType.ROAR_TARGET), "Warden may not turn a pending roar into a fresh attack");
        helper.assertTrue(creeper.getSwellDir() == -1 && litCreeper.getSwellDir() == 1 && litCreeper.isIgnited(),
                "Cancel a target-driven fuse, but not a creeper explicitly ignited by another player");
        helper.assertTrue(dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.HOLDING_PATTERN,
                "Dragon must release its cached strafe target before firing");
        helper.succeed();
    }
}
