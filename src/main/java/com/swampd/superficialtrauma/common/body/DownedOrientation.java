package com.swampd.superficialtrauma.common.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The ground transform supplies the tilt; vanilla's head remains neutral relative to that body. */
public final class DownedOrientation {
    private DownedOrientation() {}

    public static void apply(Player player, DownedPoseSnapshot pose) {
        float yaw = pose.bodyYaw();
        player.setYRot(yaw);
        player.yRotO = yaw;
        player.setYBodyRot(yaw);
        player.yBodyRotO = yaw;
        player.setYHeadRot(yaw);
        player.yHeadRotO = yaw;
        player.setXRot(0);
        player.xRotO = 0;
    }

    public static float packetYaw(ServerPlayer player, float proposed) {
        if (!player.hasData(BodyStateCapability.INSTANCE)) return proposed;
        BodyState state = player.getData(BodyStateCapability.INSTANCE);
        if (state.canAct()) return proposed;
        return state.downedPoseSnapshot().map(DownedPoseSnapshot::bodyYaw).orElse(player.getYRot());
    }

    public static float packetPitch(ServerPlayer player, float proposed) {
        return player.hasData(BodyStateCapability.INSTANCE) && !player.getData(BodyStateCapability.INSTANCE).canAct()
                ? 0 : proposed;
    }
}
