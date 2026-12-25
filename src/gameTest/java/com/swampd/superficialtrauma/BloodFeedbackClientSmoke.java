package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.client.ClientBloodLossOverlay;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.damage.BloodLossDamage;
import com.swampd.superficialtrauma.common.damage.ShotgunVolleyAggregator;
import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Real server damage -> owner packet -> client overlay -> GPU draw. Opt-in development fixture only. */
@EventBusSubscriber(modid = SuperficialTrauma.MOD_ID, value = Dist.CLIENT)
public final class BloodFeedbackClientSmoke {
    private static final String[] CASES = {"small_cut", "cut_2x", "arrow_3x", "stalagmite", "blunt",
            "burn", "magic", "drowning", "crush", "explosion", "freeze", "armored_cut", "armored_arrow",
            "absorbed_arrow", "existing_blood_loss", "cgm_pistol", "armored_cgm_pistol", "cgm_shotgun", "cut_4x"};
    private static final int[] COUNTS = {2, 3, 3, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 3, 0, 3, 3};
    private static int ticks, index, age = -1;
    private static volatile int shotgunSpots;
    private static CompletableFuture<Void> pending;
    private static String screenshot;

    public static void tick() throws Exception {
        var mc = Minecraft.getInstance();
        if (++ticks > 1800) throw new AssertionError("Blood feedback smoke timeout");
        if (ticks < 80) return;
        if (pending != null) {
            if (!pending.isDone()) return;
            pending.join(); pending = null;
        }
        if (index == CASES.length) {
            SuperficialTrauma.LOGGER.info("BLOOD FEEDBACK CLIENT SMOKE PASSED: {} cases; actual server damage, armor, absorption, CGM pistol/shotgun, existing blood loss, 2/3/4x rendering and expiry", index);
            mc.stop(); return;
        }
        if (age == -1) {
            ClientBloodLossOverlay.clear();
            var field = ClientBloodLossOverlay.class.getDeclaredField("RANDOM");
            field.setAccessible(true); ((RandomSource) field.get(null)).setSeed(20261008L + index);
            mc.setScreen(null);
            mc.options.guiScale().set(index == 2 ? 3 : index == 18 ? 4 : 2);
            mc.resizeDisplay();
            mc.player.setXRot(8); mc.player.setYRot(0);
            pending = injure(index); age = 0; return;
        }
        age++;
        if (age == 8) {
            int expected = index == 17 ? shotgunSpots : COUNTS[index];
            check(spots() == expected, CASES[index] + " expected " + expected + " spots, got " + spots());
            SuperficialTrauma.LOGGER.info("Blood feedback verified {}: {} spots", CASES[index], spots());
            if (index == 1 || index == 2 || index == 18) screenshot = "blood-feedback-" + CASES[index] + ".png";
        }
        if (age >= 46) {
            check(spots() == 0, CASES[index] + " must expire without further injury");
            index++; age = -1;
        }
    }

    private static CompletableFuture<Void> injure(int test) {
        var future = new CompletableFuture<Void>();
        var mc = Minecraft.getInstance(); var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> {
            try {
                var player = mc.getSingleplayerServer().getPlayerList().getPlayer(id);
                mc.getSingleplayerServer().setDifficulty(Difficulty.NORMAL, true);
                player.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, player.server);
                player.setGameMode(GameType.SURVIVAL);
                player.teleportTo(.5, -60, .5);
                player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                player.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20);
                player.setHealth(200); player.setAbsorptionAmount(0); player.invulnerableTime = 0;
                var spawnProtection = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                spawnProtection.setAccessible(true); spawnProtection.setInt(player, 0);
                for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
                    player.setItemSlot(slot, ItemStack.EMPTY);
                var state = BodyStateCapability.get(player).orElseThrow(); state.resetAllForDebug();
                if (test == 11 || test == 12 || test == 16) {
                    player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                    player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                    player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
                }
                var source = player.damageSources();
                var attacker = EntityType.ZOMBIE.create(player.serverLevel());
                attacker.moveTo(player.position().add(0, 0, 2));
                attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                float before = player.getHealth();
                switch (test) {
                    case 0, 1, 11, 18 -> player.hurt(source.mobAttack(attacker), test == 0 ? .5F : 2);
                    case 2, 12, 13 -> {
                        if (test == 13) player.setAbsorptionAmount(10);
                        player.hurt(source.arrow(EntityType.ARROW.create(player.serverLevel()), attacker), 2);
                    }
                    case 3 -> player.hurt(source.stalagmite(), 2);
                    case 4 -> player.hurt(source.fall(), 2);
                    case 5 -> player.hurt(source.onFire(), 2);
                    case 6 -> player.hurt(source.magic(), 2);
                    case 7 -> player.hurt(source.drown(), 2);
                    case 8 -> player.hurt(source.cramming(), 2);
                    case 9 -> player.hurt(source.explosion(null, null), 2);
                    case 10 -> player.hurt(source.freeze(), 2);
                    case 14 -> BloodLossDamage.apply(player, .5F);
                    case 15, 16, 17 -> fireCgm(player, attacker, test == 17 ? "cgm:shotgun" : "cgm:pistol");
                    default -> throw new AssertionError("Unknown fixture");
                }
                check(test == 13 ? player.getHealth() == before : player.getHealth() < before,
                        CASES[test] + " fixture must actually resolve damage (or absorption)");
                if (test == 17) shotgunSpots = state.lastFinalDamage() >= 1 ? 3 : 2;
                // Test immediate impact separately from later wound bleeding and pain effects.
                ShotgunVolleyAggregator.clearPlayer(player.getUUID());
                state.resetAllForDebug(); player.setRemainingFireTicks(0); player.setAbsorptionAmount(0);
                ModNetworking.syncBodyState(player);
                future.complete(null);
            } catch (Throwable failure) { future.completeExceptionally(failure); }
        });
        return future;
    }

    private static void fireCgm(ServerPlayer patient, LivingEntity shooter, String weaponId) throws Exception {
        ItemStack weapon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(weaponId)));
        Class<?> gun = Class.forName("com.mrcrayfish.guns.item.GunItem");
        Class<?> data = Class.forName("com.mrcrayfish.guns.common.Gun");
        Class<?> bulletType = Class.forName("com.mrcrayfish.guns.entity.ProjectileEntity");
        Class<?> resultType = Class.forName("com.mrcrayfish.guns.entity.ProjectileEntity$EntityResult");
        Object gunData = gun.getMethod("getModifiedGun", ItemStack.class).invoke(weapon.getItem(), weapon);
        Object bullet = bulletType.getConstructor(EntityType.class, Level.class, LivingEntity.class, ItemStack.class, gun, data)
                .newInstance(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("cgm:projectile")),
                        patient.level(), shooter, weapon, weapon.getItem(), gunData);
        bulletType.getMethod("setWeapon", ItemStack.class).invoke(bullet, weapon);
        Vec3 point = patient.position().add(0, 1.1, .3);
        Object result = resultType.getConstructor(Entity.class, Vec3.class, boolean.class).newInstance(patient, point, false);
        Object hit = Class.forName("com.mrcrayfish.guns.util.math.ExtendedEntityRayTraceResult")
                .getConstructor(resultType).newInstance(result);
        var onHit = bulletType.getDeclaredMethod("onHit", HitResult.class, Vec3.class, Vec3.class); onHit.setAccessible(true);
        onHit.invoke(bullet, hit, shooter.position().add(0, 1.1, 0), point.add(0, 0, -1));
    }

    private static int spots() throws Exception {
        var field = ClientBloodLossOverlay.class.getDeclaredField("SPOTS");
        field.setAccessible(true); return ((List<?>) field.get(null)).size();
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (!Boolean.getBoolean("superficialtrauma.bloodFeedbackSmoke") || screenshot == null) return;
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, screenshot, mc.getMainRenderTarget(), message -> { }); screenshot = null;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
