package com.swampd.superficialtrauma.network.packet;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.common.treatment.TreatmentService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** A null wound closes the current selection for this patient only. */
public record SelectWoundC2SPacket(int patientEntityId, UUID woundId) implements CustomPacketPayload {
    public static final Type<SelectWoundC2SPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuperficialTrauma.MOD_ID, "select_wound"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectWoundC2SPacket> STREAM_CODEC =
            StreamCodec.ofMember(SelectWoundC2SPacket::write, buf ->
                    new SelectWoundC2SPacket(buf.readVarInt(), buf.readBoolean() ? buf.readUUID() : null));

    @Override public Type<SelectWoundC2SPacket> type() { return TYPE; }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(patientEntityId);
        buf.writeBoolean(woundId != null);
        if (woundId != null) buf.writeUUID(woundId);
    }

    public static void handle(SelectWoundC2SPacket packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer actor) {
            context.enqueueWork(() -> TreatmentService.select(actor, packet.patientEntityId, packet.woundId));
        }
    }
}
