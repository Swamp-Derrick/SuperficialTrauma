package com.swampd.superficialtrauma.mixin;

import com.swampd.superficialtrauma.common.body.DownedHostileTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(TargetingConditions.class)
abstract class TargetingConditionsMixin {
    @Shadow @Final private boolean isCombat;

    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void superficialTrauma$skipDownedCombatCandidate(@Nullable LivingEntity observer, LivingEntity candidate,
                                                             CallbackInfoReturnable<Boolean> callback) {
        // Filter before the nearest target is chosen, so a closer downed player cannot shield an awake rescuer.
        if (isCombat && DownedHostileTargeting.isDownedPlayer(candidate) && DownedHostileTargeting.isHostile(observer)) {
            callback.setReturnValue(false);
        }
    }
}
