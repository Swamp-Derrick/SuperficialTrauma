package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.SuperficialTrauma;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.List;

/** Stop local predicted gun animations/sounds too; server validation remains authoritative. */
@EventBusSubscriber(modid = SuperficialTrauma.MOD_ID, value = Dist.CLIENT)
public final class ClientTaczRestrictions {
    private ClientTaczRestrictions() { }
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent setup) {
        setup.enqueueWork(() -> {
            for (String name : List.of("GunShootEvent", "GunFireEvent", "GunReloadEvent", "GunMeleeEvent")) {
                try {
                    Class<? extends Event> type = Class.forName("com.tacz.guns.api.event.common." + name).asSubclass(Event.class);
                    var actor = type.getMethod(name.equals("GunReloadEvent") ? "getEntity" : "getShooter");
                    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, type, event -> {
                        try {
                            if (actor.invoke(event) == Minecraft.getInstance().player
                                    && ClientBodyState.hasReceivedSnapshot() && !ClientBodyState.snapshot().canAct())
                                ((ICancellableEvent) event).setCanceled(true);
                        } catch (ReflectiveOperationException e) { throw new IllegalStateException("Cannot inspect TACZ client action", e); }
                    });
                } catch (ClassNotFoundException absent) { return; }
                catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported TACZ client API", e); }
            }
        });
    }
}
