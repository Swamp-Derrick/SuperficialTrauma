package com.swampd.superficialtrauma.network.packet;

import com.swampd.superficialtrauma.SuperficialTrauma;
import com.swampd.superficialtrauma.client.HealthScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Transient and viewer-specific. Never written into the patient's saved medical state. */
public record TreatmentAccessS2CPacket(int patientEntityId, UUID selected, Map<UUID, String> occupied,
                                       boolean airwayBusy, boolean cprBusy) implements CustomPacketPayload {
    public static final Type<TreatmentAccessS2CPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuperficialTrauma.MOD_ID, "treatment_access"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TreatmentAccessS2CPacket> STREAM_CODEC =
            StreamCodec.ofMember(TreatmentAccessS2CPacket::write, TreatmentAccessS2CPacket::read);

    public TreatmentAccessS2CPacket {
        occupied = Map.copyOf(occupied);
    }

    @Override public Type<TreatmentAccessS2CPacket> type() { return TYPE; }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(patientEntityId);
        buf.writeBoolean(selected != null);
        if (selected != null) buf.writeUUID(selected);
        buf.writeVarInt(occupied.size());
        occupied.forEach((id, name) -> {
            buf.writeUUID(id);
            buf.writeUtf(name, 64);
        });
        buf.writeBoolean(airwayBusy);
        buf.writeBoolean(cprBusy);
    }

    private static TreatmentAccessS2CPacket read(RegistryFriendlyByteBuf buf) {
        int patient = buf.readVarInt();
        UUID selected = buf.readBoolean() ? buf.readUUID() : null;
        int count = buf.readVarInt();
        if (count < 0 || count > buf.readableBytes() / 17) throw new IllegalArgumentException("Invalid wound count");
        Map<UUID, String> owners = new HashMap<>();
        for (int i = 0; i < count; i++) owners.put(buf.readUUID(), buf.readUtf(64));
        return new TreatmentAccessS2CPacket(patient, selected, owners, buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(TreatmentAccessS2CPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> HealthScreen.receiveAccess(packet));
    }
}
