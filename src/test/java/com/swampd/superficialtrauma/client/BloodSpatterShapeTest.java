package com.swampd.superficialtrauma.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BloodSpatterShapeTest {
    @AfterEach void cleanup() { ClientBloodLossOverlay.clear(); }

    @Test void stableOrganicBoundedMeshes() {
        assertEquals(new BloodSpatterShape(42).vertices(), new BloodSpatterShape(42).vertices());
        assertNotEquals(new BloodSpatterShape(42).vertices(), new BloodSpatterShape(43).vertices());
        for (int seed = 0; seed < 300; seed++) {
            var vertices = new BloodSpatterShape(seed).vertices();
            assertEquals(0, vertices.size() % 4);
            assertTrue(vertices.size() <= 1600, "Bounded mesh budget per spot");
            for (int i = 0; i < vertices.size(); i += 4) {
                double area = 0;
                for (int j = 0; j < 4; j++) {
                    var a = vertices.get(i + j); var b = vertices.get(i + (j + 1) % 4);
                    area += a.x() * b.y() - b.x() * a.y();
                }
                assertTrue(area <= .000001, "GUI front faces must survive back-face culling");
            }
            float minRadius = Float.MAX_VALUE, maxRadius = 0;
            for (var v : vertices) {
                assertTrue(Float.isFinite(v.x()) && Float.isFinite(v.y()));
                assertTrue(Math.hypot(v.x(), v.y()) <= 1.45, "Satellites stay close to their parent spot");
                assertTrue(v.alpha() >= 0 && v.alpha() <= .65);
                assertTrue(((v.rgb() >> 16) & 255) > (v.rgb() & 255) * 4, "Dark red, not white highlights");
            }
            // Last ring of the main droplet has 48 irregular, fully transparent boundary vertices.
            for (int i = 2 * 48 * 4 + 3; i < 3 * 48 * 4; i += 4) {
                var v = vertices.get(i);
                assertEquals(0, v.alpha());
                float radius = (float) Math.hypot(v.x(), v.y());
                minRadius = Math.min(minRadius, radius); maxRadius = Math.max(maxRadius, radius);
            }
            assertTrue(maxRadius - minRadius > .1, "Not concentric perfect circles");
        }
    }

    @Test void originalCountLifetimeAndInvalidInputBehavior() throws Exception {
        ClientBloodLossOverlay.trigger(.5F); assertEquals(2, spots().size());
        ClientBloodLossOverlay.trigger(1); assertEquals(3, spots().size());
        Object first = spots().getFirst();
        ClientBloodLossOverlay.trigger(0); ClientBloodLossOverlay.trigger(Float.NaN);
        assertSame(first, spots().getFirst(), "Invalid packets do not flash or replace a valid splash");
        for (int i = 0; i < 35; i++) ClientBloodLossOverlay.tick();
        assertEquals(3, spots().size());
        ClientBloodLossOverlay.tick(); assertTrue(spots().isEmpty());
        for (int i = 0; i < 100; i++) ClientBloodLossOverlay.trigger(2);
        assertEquals(3, spots().size(), "Burst hits replace spots instead of accumulating opaque clutter");
        ClientBloodLossOverlay.clear(); assertTrue(spots().isEmpty());
    }

    @Test void originalPlacementSizeAndOpacityRanges() throws Exception {
        for (int i = 0; i < 500; i++) {
            ClientBloodLossOverlay.trigger(2);
            for (Object spot : spots()) {
                float x = value(spot, "x"), y = value(spot, "y");
                assertTrue(x >= .08F && x <= .92F && y >= .10F && y <= .90F);
                assertFalse(Math.abs(x - .5F) < .16F && Math.abs(y - .5F) < .16F);
                assertTrue(value(spot, "radius") >= .025F && value(spot, "radius") <= .045F);
                assertTrue(value(spot, "opacity") >= .62F && value(spot, "opacity") <= .80F);
            }
        }
    }

    private static List<?> spots() throws Exception {
        var field = ClientBloodLossOverlay.class.getDeclaredField("SPOTS");
        field.setAccessible(true); return (List<?>) field.get(null);
    }
    private static float value(Object spot, String name) throws Exception {
        var method = spot.getClass().getDeclaredMethod(name);
        method.setAccessible(true); return (float) method.invoke(spot);
    }
}
