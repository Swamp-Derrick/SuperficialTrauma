package com.swampd.superficialtrauma.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.swampd.superficialtrauma.common.body.DownedOrientation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class DownedPlayerPacketLookMixin {
    @Shadow public ServerPlayer player;

    // Both packets carry client view angles. Change only their effective yaw/pitch after native validation;
    // position, on-ground flags, riding, teleports, item handling and acknowledgments still run normally.
    @ModifyExpressionValue(method = {"handleMovePlayer", "handleUseItem"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;wrapDegrees(F)F", ordinal = 0))
    private float superficialTrauma$lockPacketYaw(float proposed) {
        return DownedOrientation.packetYaw(player, proposed);
    }

    @ModifyExpressionValue(method = {"handleMovePlayer", "handleUseItem"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;wrapDegrees(F)F", ordinal = 1))
    private float superficialTrauma$lockPacketPitch(float proposed) {
        return DownedOrientation.packetPitch(player, proposed);
    }
}
