package com.swampd.superficialtrauma.common.treatment;

import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-thread only. A selection can outlive a completed procedure, but never the treatment panel. */
final class WoundSelections {
    record Selection(UUID actorId, String actorName, UUID patientId, int patientEntityId,
                     UUID woundId, Vec3 actorStart, Vec3 patientStart) {
        boolean matches(UUID patient, UUID wound) {
            return patientId.equals(patient) && woundId.equals(wound);
        }
    }

    private final Map<UUID, Selection> byActor = new HashMap<>();

    Selection get(UUID actorId) {
        return byActor.get(actorId);
    }

    boolean owns(UUID actor, UUID patient, UUID wound) {
        Selection selection = byActor.get(actor);
        return selection != null && selection.matches(patient, wound);
    }

    boolean claim(Selection next) {
        if (byActor.containsKey(next.actorId())) return false;
        for (Selection other : byActor.values()) {
            if (other.matches(next.patientId(), next.woundId())) return false;
        }
        byActor.put(next.actorId(), next);
        return true;
    }

    Selection release(UUID actor) {
        return byActor.remove(actor);
    }

    List<UUID> involving(UUID player) {
        return byActor.values().stream()
                .filter(s -> s.actorId().equals(player) || s.patientId().equals(player))
                .map(Selection::actorId).toList();
    }

    Map<UUID, String> otherOwners(UUID patient, UUID viewer) {
        Map<UUID, String> owners = new HashMap<>();
        for (Selection selection : byActor.values()) {
            if (selection.patientId().equals(patient) && !selection.actorId().equals(viewer)) {
                owners.put(selection.woundId(), selection.actorName());
            }
        }
        return owners;
    }

    void clear() {
        byActor.clear();
    }
}
