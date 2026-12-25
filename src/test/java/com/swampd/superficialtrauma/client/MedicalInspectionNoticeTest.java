package com.swampd.superficialtrauma.client;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MedicalInspectionNoticeTest {
    private static Component inspection(String actor) {
        return Component.translatable("screen.superficialtrauma.medical_notice.inspection", actor);
    }

    private static Component action(String actor, Component item) {
        return Component.translatable("screen.superficialtrauma.medical_notice.action", actor, item);
    }

    @Test void eachCaregiverAndTheirActionExpireIndependently() {
        var notices = new ClientMedicalInspectionNotice.ActiveNotices();
        var vial = Component.literal("Vial");
        notices.update("A", vial, 0);
        notices.update("B", null, 10);
        notices.update("A", null, 800);
        assertEquals(List.of(action("A", vial), inspection("B")), notices.page(999, 3));
        assertEquals(List.of(inspection("A"), inspection("B")), notices.page(1000, 3));
        notices.expire(1010);
        assertEquals(List.of(inspection("A")), notices.page(1010, 3));
        notices.expire(1800);
        assertTrue(notices.isEmpty());
    }

    @Test void smallHudRotatesCaregiversWithoutLosingUpdatesOrRepeatingTheFirstPage() {
        var notices = new ClientMedicalInspectionNotice.ActiveNotices();
        var seal = Component.literal("Seal");
        for (int t = 0; t <= 4000; t += 500) {
            notices.update("A", null, t);
            notices.update("B", seal, t);
            notices.update("C", null, t);
            if (t == 0) assertEquals(List.of(inspection("A")), notices.page(t, 1));
            if (t == 2000) assertEquals(List.of(action("B", seal)), notices.page(t, 1));
        }
        assertEquals(List.of(inspection("C")), notices.page(4000, 1));
        notices.clear();
        assertTrue(notices.page(4000, 3).isEmpty());
        notices.update("B", seal, 5000);
        assertEquals(List.of(inspection("B"), action("B", seal)), notices.page(5000, 3));
    }
}
