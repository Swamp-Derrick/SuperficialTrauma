package com.swampd.superficialtrauma.common.compat;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.common.body.BodyStateCapability;
import com.swampd.superficialtrauma.common.config.TaczConfig;
import com.swampd.superficialtrauma.common.treatment.TreatmentEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.lang.reflect.Method;
import java.util.*;

public final class TaczGunEvents {
    private static final Map<UUID, Discharge> DISCHARGES = new HashMap<>();
    private static long nextId;
    private record Discharge(long tick, ItemStack weapon, long id) { }
    private TaczGunEvents() { }
    public static void register() {
        for (String name : List.of("GunShootEvent", "GunFireEvent", "GunReloadEvent", "GunMeleeEvent")) {
            try {
                Class<? extends Event> type = Class.forName("com.tacz.guns.api.event.common." + name).asSubclass(Event.class);
                Method actor = type.getMethod(name.equals("GunReloadEvent") ? "getEntity" : "getShooter");
                Method weapon = type.getMethod("getGunItemStack");
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, type, event -> {
                    Object entity = invoke(actor, event);
                    if (entity instanceof ServerPlayer player && !BodyStateCapability.get(player).map(b -> b.canAct()).orElse(true))
                        ((ICancellableEvent) event).setCanceled(true);
                });
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, type, event -> {
                    Object entity = invoke(actor, event);
                    if (entity instanceof ServerPlayer player) {
                        TreatmentEvents.cancelAction(player);
                        if (name.equals("GunFireEvent")) recordDischarge(player, (ItemStack) invoke(weapon, event));
                    } else if (entity instanceof LivingEntity living && !living.level().isClientSide && name.equals("GunFireEvent")) {
                        recordDischarge(living, (ItemStack) invoke(weapon, event));
                    }
                });
            } catch (ClassNotFoundException absent) { return; }
            catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported TACZ gun events", e); }
        }
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> DISCHARGES.clear());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { DISCHARGES.clear(); TaczConfig.clearWarnings(); });
        SuperficialTrauma.LOGGER.info("TACZ compatibility active: merged damage, hit locations, ammo mapping and incapacitation restrictions");
    }
    private static Object invoke(Method method, Object event) {
        try { return method.invoke(event); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("TACZ event access failed", e); }
    }
    public static void recordDischarge(LivingEntity shooter, ItemStack weapon) {
        DISCHARGES.put(shooter.getUUID(), new Discharge(shooter.level().getGameTime(), weapon.copy(), --nextId));
    }
    public static long dischargeId(LivingEntity shooter, ItemStack weapon) {
        Discharge shot = DISCHARGES.get(shooter.getUUID());
        return shot != null && shot.tick == shooter.level().getGameTime()
                && weapon.getItem() == shot.weapon.getItem() ? shot.id : 0;
    }
}
