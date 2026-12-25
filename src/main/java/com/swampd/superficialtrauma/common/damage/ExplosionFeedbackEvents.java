package com.swampd.superficialtrauma.common.damage;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

@EventBusSubscriber(modid = SuperficialTrauma.MOD_ID)
public final class ExplosionFeedbackEvents {
    private ExplosionFeedbackEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void detonate(ExplosionEvent.Detonate event) {
        // Detonate occurs only after an uncanceled Start. Do not depend on damage or
        // the affected-entity list: proximity blur also applies without actual HP loss.
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            float seconds = ExplosionFeedback.blurSeconds(player.position().distanceTo(event.getExplosion().center()));
            if (seconds > 0) ModNetworking.sendExplosionFeedback(player, seconds, false);
        }
    }

    public static void finalDamage(ServerPlayer player, DamageSource source, float amount) {
        if (!player.isSpectator() && source.is(DamageTypeTags.IS_EXPLOSION)
                && ExplosionFeedback.triggersHearing(amount)) {
            ModNetworking.sendExplosionFeedback(player, 0, true);
        }
    }
}
