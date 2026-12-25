package com.swampd.superficialtrauma;

import com.swampd.superficialtrauma.common.body.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SuperficialTrauma.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DownedLookGameTests {
    @GameTest(template = "migration_empty")
    public static void downedLookPacketsIgnoreMouseButFollowBodyRotation(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var player = SeriousTraumaGameTests.victim(helper);
        var connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(player);
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            var state = BodyStateCapability.get(player).orElseThrow();
            connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(170, 43, false));
            helper.assertTrue(player.getYRot() == 170 && player.getXRot() == 43, "Active players retain ordinary mouse look");
            state.forceCardiacRhythmForDebug(BodyLifeState.CARDIAC_ARREST, level.getGameTime());
            state.captureDownedPose(new DownedPoseSnapshot(level.getGameTime(), 170, DownedPosture.STANDING, DownedFallDirection.LEFT));
            DownedHitbox.update(player, state);
            connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(-71, -67, false));
            connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1, 13, 51));
            helper.assertTrue(aligned(player, 170), "Move and item packets must not change downed yaw, pitch or interpolated head angles");

            // The rotation tool changes the snapshot, not the patient's client-supplied look; dragging changes position independently.
            state.rotateDownedPose(20);
            var destination = player.position().add(0.12, 0, 0.05);
            player.setPos(destination);
            DownedHitbox.update(player, state);
            connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(49, 28, false));
            helper.assertTrue(aligned(player, -170) && player.position().distanceToSqr(destination) < 1e-8,
                    "External rotation across +/-180 degrees and external translation must survive later look packets");

            state.forceRecoverForDebug();
            DownedHitbox.restore(player);
            connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(124, -33, false));
            helper.assertTrue(player.getYRot() == 124 && player.getXRot() == -33, "Recovery must immediately restore voluntary look");
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    private static boolean aligned(Player player, float yaw) {
        return Mth.wrapDegrees(player.getYRot() - yaw) == 0 && Mth.wrapDegrees(player.yRotO - yaw) == 0
                && player.getXRot() == 0 && player.xRotO == 0 && player.yHeadRot == yaw && player.yHeadRotO == yaw
                && player.yBodyRot == yaw && player.yBodyRotO == yaw;
    }
}
