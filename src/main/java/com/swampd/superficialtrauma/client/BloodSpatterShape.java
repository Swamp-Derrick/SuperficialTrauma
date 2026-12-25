package com.swampd.superficialtrauma.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Small, immutable mesh: generated once per splash, never randomized during rendering. */
final class BloodSpatterShape {
    record Vertex(float x, float y, int rgb, float alpha) { }
    private final List<Vertex> vertices;

    BloodSpatterShape(long seed) {
        Random random = new Random(seed);
        List<Vertex> mesh = new ArrayList<>();
        double direction = random.nextDouble() * Math.PI * 2;
        double phase = random.nextDouble() * Math.PI * 2;
        drop(mesh, 0, 0, .83F, .73F + random.nextFloat() * .18F, direction, phase, 1, 48);
        // A few detached droplets follow the same impact direction. They stay inside
        // the old spot's soft outer margin rather than adding new screen-wide spots.
        int satellites = 3 + random.nextInt(3);
        for (int i = 0; i < satellites; i++) {
            double angle = direction + (random.nextDouble() - .5) * 3.4;
            float distance = .91F + random.nextFloat() * .24F;
            float size = .045F + random.nextFloat() * .10F;
            drop(mesh, (float) Math.cos(angle) * distance, (float) Math.sin(angle) * distance,
                    size, size * (1.1F + random.nextFloat() * .5F), angle, phase + i, .75F, 16);
        }
        vertices = List.copyOf(mesh);
    }

    List<Vertex> vertices() { return vertices; }

    private static void drop(List<Vertex> mesh, float x, float y, float rx, float ry,
                             double rotation, double phase, float opacity, int segments) {
        // Smooth per-vertex transitions replace the old visible concentric circle edges.
        float[] radii = {0, .58F, .90F, 1.06F};
        float[] alphas = {.56F, .58F, .38F, 0};
        for (int ring = 0; ring < radii.length - 1; ring++) {
            for (int i = 0; i < segments; i++) {
                double a = i * Math.PI * 2 / segments;
                double b = (i + 1) * Math.PI * 2 / segments;
                mesh.add(vertex(x, y, rx, ry, rotation, phase, a, radii[ring], alphas[ring] * opacity));
                mesh.add(vertex(x, y, rx, ry, rotation, phase, b, radii[ring], alphas[ring] * opacity));
                mesh.add(vertex(x, y, rx, ry, rotation, phase, b, radii[ring + 1], alphas[ring + 1] * opacity));
                mesh.add(vertex(x, y, rx, ry, rotation, phase, a, radii[ring + 1], alphas[ring + 1] * opacity));
            }
        }
    }

    private static Vertex vertex(float x, float y, float rx, float ry, double rotation,
                                 double phase, double angle, float radius, float alpha) {
        double outline = 1 + .13 * Math.sin(3 * angle + phase) + .07 * Math.sin(5 * angle - phase)
                + .04 * Math.sin(7 * angle + phase);
        // Off-centre pooled blood with a short tapered smear, not a regular red disc.
        double localX = Math.cos(angle) * rx * radius * outline;
        double localY = Math.sin(angle) * ry * radius * outline
                + .13 * radius * radius * Math.pow(Math.max(0, Math.sin(angle)), 4);
        float px = x + (float) (localX * Math.cos(rotation) - localY * Math.sin(rotation));
        float py = y + (float) (localX * Math.sin(rotation) + localY * Math.cos(rotation));
        int red = (int) (87 + 36 * radius + 5 * radius * Math.sin(angle + phase));
        int green = (int) (5 + 4 * radius);
        int blue = (int) (9 + 4 * radius);
        float density = 1 - .13F * radius * (float) Math.cos(angle + phase);
        return new Vertex(px, py, red << 16 | green << 8 | blue, alpha * density);
    }
}
