package com.swampd.superficialtrauma.mixin;

import com.swampd.superficialtrauma.common.body.DownedHostileTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonPhaseInstance;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonStrafePlayerPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

@Mixin(DragonStrafePlayerPhase.class)
abstract class DragonStrafePlayerPhaseMixin extends AbstractDragonPhaseInstance {
    @Shadow @Nullable private LivingEntity attackTarget;

    protected DragonStrafePlayerPhaseMixin(EnderDragon dragon) { super(dragon); }

    @Inject(method = "doServerTick", at = @At("HEAD"), cancellable = true)
    private void superficialTrauma$abandonDownedStrafeTarget(CallbackInfo callback) {
        if (DownedHostileTargeting.isDownedPlayer(attackTarget)) {
            dragon.getPhaseManager().setPhase(EnderDragonPhase.HOLDING_PATTERN);
            callback.cancel();
        }
    }
}
