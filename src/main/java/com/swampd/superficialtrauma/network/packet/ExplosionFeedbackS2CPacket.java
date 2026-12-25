package com.swampd.superficialtrauma.network.packet;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.client.ClientExplosionEffects;
import com.swampd.superficialtrauma.common.damage.ExplosionFeedback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ExplosionFeedbackS2CPacket(float blurSeconds, boolean hearing) implements CustomPacketPayload {
    public static final Type<ExplosionFeedbackS2CPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuperficialTrauma.MOD_ID, "explosion_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExplosionFeedbackS2CPacket> STREAM_CODEC =
            StreamCodec.ofMember(ExplosionFeedbackS2CPacket::write, ExplosionFeedbackS2CPacket::read);
    public ExplosionFeedbackS2CPacket {
        blurSeconds = Float.isFinite(blurSeconds) ? Math.clamp(blurSeconds, 0, ExplosionFeedback.MAX_BLUR_SECONDS) : 0;
    }
    private void write(RegistryFriendlyByteBuf buf) { buf.writeFloat(blurSeconds); buf.writeBoolean(hearing); }
    private static ExplosionFeedbackS2CPacket read(RegistryFriendlyByteBuf buf) { return new ExplosionFeedbackS2CPacket(buf.readFloat(), buf.readBoolean()); }
    @Override public Type<ExplosionFeedbackS2CPacket> type() { return TYPE; }
    public static void handle(ExplosionFeedbackS2CPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientExplosionEffects.trigger(packet.blurSeconds, packet.hearing));
    }
}
