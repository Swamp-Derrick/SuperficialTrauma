package com.swampd.superficialtrauma.mixin.client;

import com.swampd.superficialtrauma.client.ClientDownedPoses;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class DownedMouseLookMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void superficialTrauma$ignoreVoluntaryLook(double yaw, double pitch, CallbackInfo callback) {
        // Block the local player's world look, not mouse motion/clicks delivered to an open screen.
        if ((Object) this instanceof LocalPlayer player && ClientDownedPoses.get(player.getId()).isPresent()) callback.cancel();
    }
}
